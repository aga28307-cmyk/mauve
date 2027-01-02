#import "MVWebPlayerViewController.h"
#import <AVFoundation/AVFoundation.h>
#import "MVLog.h"

// Allows UIWebView on iOS 9 to load HTTPS embed players signed by Let's Encrypt (ISRG Root X1)
// by handling NSURLAuthenticationMethodServerTrust inside an in-process NSURLProtocol.
static NSString *const kMVWebHandledKey = @"MVWebTrustProtocolHandled";

@interface MVWebTrustURLProtocol : NSURLProtocol <NSURLSessionDataDelegate>
@property (nonatomic, strong) NSURLSession *trustSession;
@property (nonatomic, strong) NSURLSessionDataTask *dataTask;
@end

@implementation MVWebTrustURLProtocol

+ (BOOL)canInitWithRequest:(NSURLRequest *)request {
    if ([NSURLProtocol propertyForKey:kMVWebHandledKey inRequest:request]) {
        return NO;
    }
    NSString *scheme = [request.URL.scheme lowercaseString];
    if (![scheme isEqualToString:@"https"]) {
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

- (void)startLoading {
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
    [self.client URLProtocol:self didReceiveResponse:response cacheStoragePolicy:NSURLCacheStorageNotAllowed];
    completionHandler(NSURLSessionResponseAllow);
}

- (void)URLSession:(NSURLSession *)session
          dataTask:(NSURLSessionDataTask *)dataTask
    didReceiveData:(NSData *)data {
    (void)session;
    (void)dataTask;
    [self.client URLProtocol:self didLoadData:data];
}

- (void)URLSession:(NSURLSession *)session
              task:(NSURLSessionTask *)task
didCompleteWithError:(NSError *)error {
    (void)session;
    (void)task;
    if (error) {
        [self.client URLProtocol:self didFailWithError:error];
    } else {
        [self.client URLProtocolDidFinishLoading:self];
    }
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
    MVLog(@"WebPlayer loading [%@]: %@", lbl, fb.url);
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
                                                                message:@"Turbo и Alloha воспроизводят фильм целиком без 5-минутной заглушки"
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
    // Block ad click-through popups in external domains while allowing iframe sub-navigations
    if (navigationType == UIWebViewNavigationTypeLinkClicked) {
        NSString *host = [request.URL.host lowercaseString];
        MVFallbackLink *cur = (self.currentIndex >= 0 && (NSUInteger)self.currentIndex < self.fallbacks.count)
            ? self.fallbacks[(NSUInteger)self.currentIndex]
            : nil;
        NSString *curHost = [[NSURL URLWithString:cur.url ?: @""].host lowercaseString];
        if (curHost.length > 0 && host.length > 0 && ![host isEqualToString:curHost]) {
            MVLog(@"WebPlayer blocked popup click -> %@", request.URL.absoluteString);
            return NO;
        }
    }
    return YES;
}

- (void)webViewDidFinishLoad:(UIWebView *)webView {
    (void)webView;
    [self.spinner stopAnimating];
}

- (void)webView:(UIWebView *)webView didFailLoadWithError:(NSError *)error {
    (void)webView;
    [self.spinner stopAnimating];
    if (error.code != NSURLErrorCancelled) {
        MVLog(@"WebPlayer load err: %@", error.localizedDescription);
    }
}

@end
