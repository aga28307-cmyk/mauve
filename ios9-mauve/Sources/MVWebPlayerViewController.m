#import "MVWebPlayerViewController.h"
#import <AVFoundation/AVFoundation.h>
#import "MVTurboParser.h"
#import "MVLog.h"

// Allows UIWebView on iOS 9 to load HTTPS embed players signed by Let's Encrypt (ISRG Root X1)
// AND blocks VAST/preroll/midroll/popunder ads at 3 layers:
//   1. Network request blocker (http + https) returning instant empty <VAST/> or 204
//   2. HTML embed config sanitizer (strips Turbo vast/preroll/midroll, Alloha ads/rmp-vast, Collaps distribrey)
//   3. UIWebView navigation blocker + ES5 JS/CSS overlay shield
static NSString *const kMVWebHandledKey = @"MVWebTrustProtocolHandled";
static const NSUInteger kMVMaxSanitizeHtmlBytes = 2500U * 1024U;

@interface MVWebTrustURLProtocol : NSURLProtocol <NSURLSessionDataDelegate>
@property (nonatomic, strong) NSURLSession *trustSession;
@property (nonatomic, strong) NSURLSessionDataTask *dataTask;
@property (nonatomic, assign) BOOL bufferingHtml;
@property (nonatomic, strong) NSURLResponse *bufferedResponse;
@property (nonatomic, strong) NSMutableData *bufferedData;
+ (BOOL)isAdURL:(NSURL *)url;
@end

@implementation MVWebTrustURLProtocol

+ (BOOL)isAdURL:(NSURL *)url {
    if (!url) return NO;
    NSString *host = [url.host lowercaseString] ?: @"";
    NSString *abs = [url.absoluteString lowercaseString] ?: @"";

    // Block rotating .bid ad networks (e.g. aj2635.bid used by Turbo VAST prerolls/midrolls)
    if ([host hasSuffix:@".bid"]) return YES;

    static NSArray<NSString *> *sBlockedHosts = nil;
    static NSArray<NSString *> *sBlockedUrlTokens = nil;
    static dispatch_once_t onceToken;
    dispatch_once(&onceToken, ^{
        sBlockedHosts = @[
            // Live embed ad/VAST/tracker domains observed on Turbo, Alloha, Collaps
            @"distribrey.com",
            @"ipchanger.live",
            @"getsdk.online",
            @"myangular.life",
            @"liftapp.ink",
            @"stiven-king.com",
            @"aj2635.bid",
            // Ad networks, VAST/VPAID, analytics, popunders
            @"doubleclick.net",
            @"googlesyndication.com",
            @"googleadservices.com",
            @"imasdk.googleapis.com",
            @"2mdn.net",
            @"mc.yandex.ru",
            @"an.yandex.ru",
            @"adfox.ru",
            @"adriver.ru",
            @"mgid.com",
            @"marketgid.com",
            @"directadvert.ru",
            @"trafmag.com",
            @"exoclick.com",
            @"popads.net",
            @"propellerads.com",
            @"clickadu.com",
            @"hilltopads.net",
            @"adsterra.com",
            @"juicyads.com",
            @"tsyndicate.com",
            @"trafficjunky.net",
            @"adspyglass.com",
            @"adtelligent.com",
            @"betweendigital.com",
            @"adnxs.com",
            @"taboola.com",
            @"outbrain.com",
            @"pushwoosh.com",
            // Betting / casino promos commonly injected in CIS video embeds
            @"1xbet",
            @"fonbet",
            @"melbet",
            @"mostbet",
            @"winline",
            @"parimatch",
            @"betboom",
            @"betcity",
            @"ligastavok",
            @"marathonbet",
            @"zenitbet",
            @"vavada",
            @"pin-up",
            @"pinup",
            @"vulkan",
            @"azino",
            @"joycasino",
            @"dragonmoney"
        ];
        sBlockedUrlTokens = @[
            @"/load-xml",
            @"rmp-vast",
            @"vast.xml",
            @"vpaid",
            @"vmap",
            @"preroll",
            @"midroll",
            @"postroll",
            @"roll=pre",
            @"roll=mid",
            @"roll=post",
            @"maximp=",
            @"popunder",
            @"clickunder",
            @"/vast?",
            @"/vast/",
            @"adtag",
            @"yandex.ru/metrika"
        ];
    });

    for (NSString *badHost in sBlockedHosts) {
        if ([host isEqualToString:badHost] ||
            [host hasSuffix:[@"." stringByAppendingString:badHost]] ||
            [host rangeOfString:badHost].location != NSNotFound) {
            return YES;
        }
    }
    for (NSString *tok in sBlockedUrlTokens) {
        if ([abs rangeOfString:tok].location != NSNotFound) {
            return YES;
        }
    }
    return NO;
}

+ (BOOL)canInitWithRequest:(NSURLRequest *)request {
    if ([NSURLProtocol propertyForKey:kMVWebHandledKey inRequest:request]) {
        return NO;
    }
    NSString *scheme = [request.URL.scheme lowercaseString];
    if (![scheme isEqualToString:@"https"] && ![scheme isEqualToString:@"http"]) {
        return NO;
    }
    NSString *host = [request.URL.host lowercaseString];
    if (host.length == 0 || [host isEqualToString:@"127.0.0.1"] || [host isEqualToString:@"localhost"]) {
        return NO;
    }
    return YES;
}

+ (NSURLRequest *)canonicalRequestForRequest:(NSURLRequest *)request {
    return request;
}

- (void)serveBlockedResponseForURL:(NSURL *)url {
    NSString *abs = [url.absoluteString lowercaseString] ?: @"";
    NSString *path = [url.path lowercaseString] ?: @"";

    if ([abs rangeOfString:@"xml"].location != NSNotFound ||
        [abs rangeOfString:@"vast"].location != NSNotFound ||
        [abs rangeOfString:@"roll="].location != NSNotFound ||
        [abs rangeOfString:@"maximp="].location != NSNotFound ||
        [url.host.lowercaseString hasSuffix:@".bid"]) {
        NSData *emptyVast = [@"<?xml version=\"1.0\" encoding=\"UTF-8\"?><VAST version=\"3.0\"></VAST>" dataUsingEncoding:NSUTF8StringEncoding];
        NSHTTPURLResponse *resp = [[NSHTTPURLResponse alloc] initWithURL:url
                                                              statusCode:200
                                                             HTTPVersion:@"HTTP/1.1"
                                                            headerFields:@{
                                                                @"Content-Type": @"text/xml; charset=utf-8",
                                                                @"Access-Control-Allow-Origin": @"*",
                                                                @"Content-Length": [NSString stringWithFormat:@"%lu", (unsigned long)emptyVast.length]
                                                            }];
        [self.client URLProtocol:self didReceiveResponse:resp cacheStoragePolicy:NSURLCacheStorageNotAllowed];
        [self.client URLProtocol:self didLoadData:emptyVast];
        [self.client URLProtocolDidFinishLoading:self];
        return;
    }

    if ([path hasSuffix:@".js"] || [abs rangeOfString:@".js?"].location != NSNotFound) {
        NSData *emptyJs = [@"/* blocked */" dataUsingEncoding:NSUTF8StringEncoding];
        NSHTTPURLResponse *resp = [[NSHTTPURLResponse alloc] initWithURL:url
                                                              statusCode:200
                                                             HTTPVersion:@"HTTP/1.1"
                                                            headerFields:@{
                                                                @"Content-Type": @"application/javascript; charset=utf-8",
                                                                @"Access-Control-Allow-Origin": @"*",
                                                                @"Content-Length": [NSString stringWithFormat:@"%lu", (unsigned long)emptyJs.length]
                                                            }];
        [self.client URLProtocol:self didReceiveResponse:resp cacheStoragePolicy:NSURLCacheStorageNotAllowed];
        [self.client URLProtocol:self didLoadData:emptyJs];
        [self.client URLProtocolDidFinishLoading:self];
        return;
    }

    NSHTTPURLResponse *resp = [[NSHTTPURLResponse alloc] initWithURL:url
                                                          statusCode:204
                                                         HTTPVersion:@"HTTP/1.1"
                                                        headerFields:@{ @"Access-Control-Allow-Origin": @"*" }];
    [self.client URLProtocol:self didReceiveResponse:resp cacheStoragePolicy:NSURLCacheStorageNotAllowed];
    [self.client URLProtocolDidFinishLoading:self];
}

- (NSString *)sanitizeEmbedHTML:(NSString *)html forURL:(NSURL *)url {
    if (html.length == 0) return html;
    NSString *out = html;
    NSString *host = [url.host lowercaseString] ?: @"";

    // 1. Turbo (obrut.show): disable vast/prerolls/midrolls inside PlayerJS base64 config
    if ([host rangeOfString:@"obrut.show"].location != NSNotFound ||
        [out rangeOfString:@"new Player("].location != NSNotFound) {
        out = [MVTurboParser sanitizeTurboHTML:out];
    }

    // 2. Alloha: disable ads JSON config & strip rmp-vast.min.js script tag
    if ([out rangeOfString:@"rmp-vast"].location != NSNotFound ||
        [out rangeOfString:@"\"ads\":{\"enabled\":true"].location != NSNotFound) {
        out = [out stringByReplacingOccurrencesOfString:@"\"ads\":{\"enabled\":true"
                                             withString:@"\"ads\":{\"enabled\":false"];
        NSRegularExpression *rmpRe = [NSRegularExpression regularExpressionWithPattern:@"<script[^>]*rmp-vast[^>]*>\\s*</script>"
                                                                               options:NSRegularExpressionCaseInsensitive
                                                                                 error:nil];
        out = [rmpRe stringByReplacingMatchesInString:out options:0 range:NSMakeRange(0, out.length) withTemplate:@""];
    }

    // 3. Collaps: neutralize distribrey.com VAST feeds in embed HTML
    if ([out rangeOfString:@"distribrey.com"].location != NSNotFound) {
        NSRegularExpression *disRe = [NSRegularExpression regularExpressionWithPattern:@"https?://[^\"'\\s<>]*distribrey\\.com[^\"'\\s<>]*"
                                                                               options:NSRegularExpressionCaseInsensitive
                                                                                 error:nil];
        out = [disRe stringByReplacingMatchesInString:out options:0 range:NSMakeRange(0, out.length) withTemplate:@""];
    }

    return out;
}

- (void)startLoading {
    if ([MVWebTrustURLProtocol isAdURL:self.request.URL]) {
        MVLog(@"WebAdBlock blocked -> %@", self.request.URL.absoluteString);
        [self serveBlockedResponseForURL:self.request.URL];
        return;
    }

    NSMutableURLRequest *mutableReq = [self.request mutableCopy];
    [NSURLProtocol setProperty:@YES forKey:kMVWebHandledKey inRequest:mutableReq];

    NSURLSessionConfiguration *cfg = [NSURLSessionConfiguration defaultSessionConfiguration];
    cfg.requestCachePolicy = NSURLRequestReloadIgnoringLocalCacheData;
    self.trustSession = [NSURLSession sessionWithConfiguration:cfg delegate:self delegateQueue:nil];
    self.dataTask = [self.trustSession dataTaskWithRequest:mutableReq];
    [self.dataTask resume];
}

- (void)stopLoading {
    [self.dataTask cancel];
    self.dataTask = nil;
    [self.trustSession invalidateAndCancel];
    self.trustSession = nil;
    self.bufferedData = nil;
    self.bufferedResponse = nil;
}

- (void)URLSession:(NSURLSession *)session
didReceiveChallenge:(NSURLAuthenticationChallenge *)challenge
 completionHandler:(void (^)(NSURLSessionAuthChallengeDisposition, NSURLCredential *))completionHandler {
    (void)session;
    if ([challenge.protectionSpace.authenticationMethod isEqualToString:NSURLAuthenticationMethodServerTrust] &&
        challenge.protectionSpace.serverTrust != NULL) {
        NSURLCredential *cred = [NSURLCredential credentialForTrust:challenge.protectionSpace.serverTrust];
        completionHandler(NSURLSessionAuthChallengeUseCredential, cred);
        return;
    }
    completionHandler(NSURLSessionAuthChallengePerformDefaultHandling, nil);
}

- (void)URLSession:(NSURLSession *)session
              task:(NSURLSessionTask *)task
didReceiveChallenge:(NSURLAuthenticationChallenge *)challenge
 completionHandler:(void (^)(NSURLSessionAuthChallengeDisposition, NSURLCredential *))completionHandler {
    (void)session;
    (void)task;
    if ([challenge.protectionSpace.authenticationMethod isEqualToString:NSURLAuthenticationMethodServerTrust] &&
        challenge.protectionSpace.serverTrust != NULL) {
        NSURLCredential *cred = [NSURLCredential credentialForTrust:challenge.protectionSpace.serverTrust];
        completionHandler(NSURLSessionAuthChallengeUseCredential, cred);
        return;
    }
    completionHandler(NSURLSessionAuthChallengePerformDefaultHandling, nil);
}

- (void)URLSession:(NSURLSession *)session
          dataTask:(NSURLSessionDataTask *)dataTask
didReceiveResponse:(NSURLResponse *)response
 completionHandler:(void (^)(NSURLSessionResponseDisposition))completionHandler {
    (void)session;
    (void)dataTask;
    NSString *mime = [response.MIMEType lowercaseString] ?: @"";
    if ([mime isEqualToString:@"text/html"]) {
        self.bufferingHtml = YES;
        self.bufferedResponse = response;
        self.bufferedData = [NSMutableData data];
        completionHandler(NSURLSessionResponseAllow);
        return;
    }
    self.bufferingHtml = NO;
    [self.client URLProtocol:self didReceiveResponse:response cacheStoragePolicy:NSURLCacheStorageNotAllowed];
    completionHandler(NSURLSessionResponseAllow);
}

- (void)URLSession:(NSURLSession *)session
          dataTask:(NSURLSessionDataTask *)dataTask
    didReceiveData:(NSData *)data {
    (void)session;
    (void)dataTask;
    if (self.bufferingHtml) {
        if (self.bufferedData.length + data.length <= kMVMaxSanitizeHtmlBytes) {
            [self.bufferedData appendData:data];
            return;
        }
        // Too large to buffer: flush as-is and switch to streaming
        self.bufferingHtml = NO;
        [self.client URLProtocol:self didReceiveResponse:self.bufferedResponse cacheStoragePolicy:NSURLCacheStorageNotAllowed];
        if (self.bufferedData.length > 0) {
            [self.client URLProtocol:self didLoadData:self.bufferedData];
        }
        self.bufferedData = nil;
        self.bufferedResponse = nil;
    }
    [self.client URLProtocol:self didLoadData:data];
}

- (void)URLSession:(NSURLSession *)session
              task:(NSURLSessionTask *)task
didCompleteWithError:(NSError *)error {
    (void)session;
    (void)task;
    if (self.bufferingHtml && !error) {
        NSString *html = [[NSString alloc] initWithData:self.bufferedData encoding:NSUTF8StringEncoding];
        NSData *outData = self.bufferedData;
        if (html.length > 0) {
            NSString *clean = [self sanitizeEmbedHTML:html forURL:self.bufferedResponse.URL ?: self.request.URL];
            NSData *reenc = [clean dataUsingEncoding:NSUTF8StringEncoding];
            if (reenc.length > 0) outData = reenc;
        }
        NSURLResponse *outResp = self.bufferedResponse;
        if ([outResp isKindOfClass:[NSHTTPURLResponse class]]) {
            NSHTTPURLResponse *http = (NSHTTPURLResponse *)outResp;
            NSMutableDictionary *hdrs = [NSMutableDictionary dictionary];
            for (id k in http.allHeaderFields) {
                NSString *ks = [k description];
                if ([ks caseInsensitiveCompare:@"Content-Length"] == NSOrderedSame ||
                    [ks caseInsensitiveCompare:@"Content-Encoding"] == NSOrderedSame) {
                    continue;
                }
                hdrs[ks] = [http.allHeaderFields[k] description];
            }
            hdrs[@"Content-Length"] = [NSString stringWithFormat:@"%lu", (unsigned long)outData.length];
            outResp = [[NSHTTPURLResponse alloc] initWithURL:http.URL ?: self.request.URL
                                                  statusCode:http.statusCode
                                                 HTTPVersion:@"HTTP/1.1"
                                                headerFields:hdrs];
        }
        [self.client URLProtocol:self didReceiveResponse:outResp cacheStoragePolicy:NSURLCacheStorageNotAllowed];
        if (outData.length > 0) {
            [self.client URLProtocol:self didLoadData:outData];
        }
        [self.client URLProtocolDidFinishLoading:self];
    } else if (error) {
        [self.client URLProtocol:self didFailWithError:error];
    } else {
        [self.client URLProtocolDidFinishLoading:self];
    }
    self.bufferedData = nil;
    self.bufferedResponse = nil;
    [self.trustSession finishTasksAndInvalidate];
}

@end

@interface MVWebPlayerViewController () <UIWebViewDelegate>
@property (nonatomic, strong) MVMovie *movie;
@property (nonatomic, copy) NSArray<MVFallbackLink *> *fallbacks;
@property (nonatomic, assign) NSInteger currentIndex;
@property (nonatomic, strong) UIWebView *webView;
@property (nonatomic, strong) UIView *topBar;
@property (nonatomic, strong) UILabel *titleLabel;
@property (nonatomic, strong) UIButton *sourceButton;
@property (nonatomic, strong) UIActivityIndicatorView *spinner;
@property (nonatomic, assign) BOOL protocolRegistered;
@end

@implementation MVWebPlayerViewController

- (instancetype)initWithMovie:(MVMovie *)movie
                    fallbacks:(NSArray<MVFallbackLink *> *)fallbacks
                 initialIndex:(NSInteger)initialIndex {
    self = [super init];
    if (self) {
        _movie = movie;
        _fallbacks = [fallbacks copy] ?: @[];
        if (initialIndex >= 0 && (NSUInteger)initialIndex < _fallbacks.count) {
            _currentIndex = initialIndex;
        } else {
            _currentIndex = 0;
        }
    }
    return self;
}

- (void)dealloc {
    [self unregisterTrustProtocol];
    _webView.delegate = nil;
    [_webView stopLoading];
}

- (void)registerTrustProtocol {
    if (!self.protocolRegistered) {
        [NSURLProtocol registerClass:[MVWebTrustURLProtocol class]];
        self.protocolRegistered = YES;
    }
}

- (void)unregisterTrustProtocol {
    if (self.protocolRegistered) {
        [NSURLProtocol unregisterClass:[MVWebTrustURLProtocol class]];
        self.protocolRegistered = NO;
    }
}

- (void)viewDidLoad {
    [super viewDidLoad];
    self.view.backgroundColor = [UIColor blackColor];
    [self registerTrustProtocol];

    NSError *audioErr = nil;
    AVAudioSession *session = [AVAudioSession sharedInstance];
    [session setCategory:AVAudioSessionCategoryPlayback error:&audioErr];
    if (!audioErr) {
        [session setActive:YES error:&audioErr];
    }

    // Top control bar
    self.topBar = [[UIView alloc] initWithFrame:CGRectZero];
    self.topBar.backgroundColor = [UIColor colorWithRed:0x14/255.0 green:0x0E/255.0 blue:0x12/255.0 alpha:0.96];
    [self.view addSubview:self.topBar];

    UIButton *closeBtn = [UIButton buttonWithType:UIButtonTypeSystem];
    [closeBtn setTitle:@"Готово" forState:UIControlStateNormal];
    [closeBtn setTitleColor:[UIColor colorWithRed:0xC9/255.0 green:0xA6/255.0 blue:0xB6/255.0 alpha:1.0] forState:UIControlStateNormal];
    closeBtn.titleLabel.font = [UIFont boldSystemFontOfSize:16.0];
    closeBtn.tag = 101;
    [closeBtn addTarget:self action:@selector(closeTapped) forControlEvents:UIControlEventTouchUpInside];
    [self.topBar addSubview:closeBtn];

    self.titleLabel = [[UILabel alloc] initWithFrame:CGRectZero];
    self.titleLabel.text = self.movie.title.length > 0 ? self.movie.title : @"Плеер";
    self.titleLabel.textColor = [UIColor colorWithRed:0xF2/255.0 green:0xEA/255.0 blue:0xEE/255.0 alpha:1.0];
    self.titleLabel.font = [UIFont boldSystemFontOfSize:16.0];
    self.titleLabel.lineBreakMode = NSLineBreakByTruncatingTail;
    [self.topBar addSubview:self.titleLabel];

    self.sourceButton = [UIButton buttonWithType:UIButtonTypeSystem];
    self.sourceButton.backgroundColor = [UIColor colorWithRed:0x2B/255.0 green:0x22/255.0 blue:0x28/255.0 alpha:1.0];
    [self.sourceButton setTitleColor:[UIColor colorWithRed:0xF2/255.0 green:0xEA/255.0 blue:0xEE/255.0 alpha:1.0] forState:UIControlStateNormal];
    self.sourceButton.titleLabel.font = [UIFont boldSystemFontOfSize:14.0];
    self.sourceButton.layer.cornerRadius = 8.0;
    self.sourceButton.contentEdgeInsets = UIEdgeInsetsMake(6.0, 12.0, 6.0, 12.0);
    [self.sourceButton addTarget:self action:@selector(pickSourceTapped:) forControlEvents:UIControlEventTouchUpInside];
    [self.topBar addSubview:self.sourceButton];

    UIButton *reloadBtn = [UIButton buttonWithType:UIButtonTypeSystem];
    [reloadBtn setTitle:@"↻" forState:UIControlStateNormal];
    [reloadBtn setTitleColor:[UIColor colorWithRed:0xC9/255.0 green:0xA6/255.0 blue:0xB6/255.0 alpha:1.0] forState:UIControlStateNormal];
    reloadBtn.titleLabel.font = [UIFont boldSystemFontOfSize:20.0];
    reloadBtn.tag = 102;
    [reloadBtn addTarget:self action:@selector(reloadTapped) forControlEvents:UIControlEventTouchUpInside];
    [self.topBar addSubview:reloadBtn];

    self.webView = [[UIWebView alloc] initWithFrame:CGRectZero];
    self.webView.backgroundColor = [UIColor blackColor];
    self.webView.opaque = YES;
    self.webView.scrollView.bounces = NO;
    self.webView.allowsInlineMediaPlayback = YES;
    self.webView.mediaPlaybackRequiresUserAction = NO;
    if ([self.webView respondsToSelector:@selector(setAllowsPictureInPictureMediaPlayback:)]) {
        self.webView.allowsPictureInPictureMediaPlayback = YES;
    }
    self.webView.delegate = self;
    [self.view addSubview:self.webView];

    self.spinner = [[UIActivityIndicatorView alloc] initWithActivityIndicatorStyle:UIActivityIndicatorViewStyleWhiteLarge];
    self.spinner.hidesWhenStopped = YES;
    [self.view addSubview:self.spinner];

    [self loadCurrentSource];
}

- (void)viewDidLayoutSubviews {
    [super viewDidLayoutSubviews];
    CGFloat w = self.view.bounds.size.width;
    CGFloat h = self.view.bounds.size.height;
    CGFloat statusH = 20.0;
    CGFloat barH = statusH + 46.0;
    self.topBar.frame = CGRectMake(0, 0, w, barH);

    UIButton *closeBtn = (UIButton *)[self.topBar viewWithTag:101];
    UIButton *reloadBtn = (UIButton *)[self.topBar viewWithTag:102];
    closeBtn.frame = CGRectMake(12.0, statusH + 6.0, 74.0, 34.0);
    reloadBtn.frame = CGRectMake(w - 48.0, statusH + 6.0, 38.0, 34.0);

    [self.sourceButton sizeToFit];
    CGFloat srcW = MIN(MAX(self.sourceButton.bounds.size.width, 110.0), 240.0);
    self.sourceButton.frame = CGRectMake(CGRectGetMinX(reloadBtn.frame) - srcW - 8.0, statusH + 7.0, srcW, 32.0);

    CGFloat titleX = CGRectGetMaxX(closeBtn.frame) + 8.0;
    CGFloat titleW = MAX(40.0, CGRectGetMinX(self.sourceButton.frame) - titleX - 10.0);
    self.titleLabel.frame = CGRectMake(titleX, statusH + 6.0, titleW, 34.0);

    self.webView.frame = CGRectMake(0, barH, w, MAX(0.0, h - barH));
    self.spinner.center = self.webView.center;
}

- (void)loadCurrentSource {
    if (self.fallbacks.count == 0) return;
    if (self.currentIndex < 0 || (NSUInteger)self.currentIndex >= self.fallbacks.count) {
        self.currentIndex = 0;
    }
    MVFallbackLink *fb = self.fallbacks[(NSUInteger)self.currentIndex];
    NSString *lbl = fb.label.length > 0 ? fb.label : (fb.type.length > 0 ? fb.type : @"Веб-плеер");
    [self.sourceButton setTitle:[NSString stringWithFormat:@"%@ ▾", lbl] forState:UIControlStateNormal];
    [self.view setNeedsLayout];

    NSURL *url = [NSURL URLWithString:fb.url ?: @""];
    if (!url) return;

    NSMutableURLRequest *req = [NSMutableURLRequest requestWithURL:url
                                                       cachePolicy:NSURLRequestReloadIgnoringLocalCacheData
                                                   timeoutInterval:20.0];
    if (fb.referer.length > 0) {
        [req setValue:fb.referer forHTTPHeaderField:@"Referer"];
    }
    MVLog(@"WebPlayer loading [%@] (AdBlock ON): %@", lbl, fb.url);
    [self.spinner startAnimating];
    [self.webView loadRequest:req];
}

#pragma mark - Actions

- (void)closeTapped {
    [self.webView stopLoading];
    [self.webView loadHTMLString:@"<html><body style='background:#000'></body></html>" baseURL:nil];
    [self unregisterTrustProtocol];
    [self dismissViewControllerAnimated:YES completion:nil];
}

- (void)reloadTapped {
    [self loadCurrentSource];
}

- (void)pickSourceTapped:(UIButton *)sender {
    if (self.fallbacks.count <= 1) return;
    UIAlertController *ac = [UIAlertController alertControllerWithTitle:@"Выберите веб-источник"
                                                                message:@"Встроенный блокировщик рекламы активен для всех источников"
                                                         preferredStyle:UIAlertControllerStyleActionSheet];
    __weak typeof(self) weakSelf = self;
    for (NSUInteger i = 0; i < self.fallbacks.count; i++) {
        MVFallbackLink *fb = self.fallbacks[i];
        NSString *name = fb.label.length > 0 ? fb.label : (fb.type.length > 0 ? fb.type : @"Источник");
        NSString *title = ((NSInteger)i == self.currentIndex) ? [@"✓ " stringByAppendingString:name] : name;
        [ac addAction:[UIAlertAction actionWithTitle:title style:UIAlertActionStyleDefault handler:^(UIAlertAction *a) {
            (void)a;
            weakSelf.currentIndex = (NSInteger)i;
            [weakSelf loadCurrentSource];
        }]];
    }
    [ac addAction:[UIAlertAction actionWithTitle:@"Отмена" style:UIAlertActionStyleCancel handler:nil]];
    ac.popoverPresentationController.sourceView = sender;
    ac.popoverPresentationController.sourceRect = sender.bounds;
    [self presentViewController:ac animated:YES completion:nil];
}

#pragma mark - UIWebViewDelegate

- (BOOL)webView:(UIWebView *)webView
shouldStartLoadWithRequest:(NSURLRequest *)request
 navigationType:(UIWebViewNavigationType)navigationType {
    (void)webView;
    NSURL *reqUrl = request.URL;
    if ([MVWebTrustURLProtocol isAdURL:reqUrl]) {
        MVLog(@"WebPlayer blocked ad navigation -> %@", reqUrl.absoluteString);
        return NO;
    }

    NSString *host = [reqUrl.host lowercaseString] ?: @"";
    MVFallbackLink *cur = (self.currentIndex >= 0 && (NSUInteger)self.currentIndex < self.fallbacks.count)
        ? self.fallbacks[(NSUInteger)self.currentIndex]
        : nil;
    NSString *curHost = [[NSURL URLWithString:cur.url ?: @""].host lowercaseString] ?: @"";

    // Block ad click-through popups and off-domain top-level redirects
    if (navigationType == UIWebViewNavigationTypeLinkClicked) {
        if (curHost.length > 0 && host.length > 0 && ![host isEqualToString:curHost]) {
            MVLog(@"WebPlayer blocked popup click -> %@", reqUrl.absoluteString);
            return NO;
        }
    }
    if (navigationType == UIWebViewNavigationTypeOther &&
        request.mainDocumentURL &&
        [reqUrl.absoluteString isEqualToString:request.mainDocumentURL.absoluteString] &&
        curHost.length > 0 && host.length > 0 &&
        ![host isEqualToString:curHost] &&
        ![host hasSuffix:[@"." stringByAppendingString:curHost]]) {
        MVLog(@"WebPlayer blocked off-domain top redirect -> %@", reqUrl.absoluteString);
        return NO;
    }
    return YES;
}

- (void)webViewDidFinishLoad:(UIWebView *)webView {
    [self.spinner stopAnimating];
    // ES5-safe ad-shield for iOS 9 Safari WebView
    NSString *adShieldJS =
        @"(function(){"
        @"  try {"
        @"    window.open = function(){ return null; };"
        @"    var st = document.getElementById('mv-adblock-style');"
        @"    if (!st) {"
        @"      st = document.createElement('style');"
        @"      st.id = 'mv-adblock-style';"
        @"      st.innerHTML = '[class*=\"vast\"],[id*=\"vast\"],[class*=\"ad-banner\"],[class*=\"ad_banner\"],[class*=\"preroll\"],[class*=\"midroll\"],a[target=\"_blank\"][style*=\"position: fixed\"],a[target=\"_blank\"][style*=\"position: absolute\"]{display:none!important;pointer-events:none!important;opacity:0!important;}';"
        @"      (document.head || document.documentElement).appendChild(st);"
        @"    }"
        @"  } catch(e) {}"
        @"})();";
    [webView stringByEvaluatingJavaScriptFromString:adShieldJS];
}

- (void)webView:(UIWebView *)webView didFailLoadWithError:(NSError *)error {
    (void)webView;
    [self.spinner stopAnimating];
    if (error.code != NSURLErrorCancelled) {
        MVLog(@"WebPlayer load err: %@", error.localizedDescription);
    }
}

@end
