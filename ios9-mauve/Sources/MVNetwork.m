#import "MVNetwork.h"
#import "MVLog.h"

// iPad Safari UA passes Turbo (obrut.show), Kinobox, Collaps, Alloha & CDN checks (Chrome/126 without Sec-CH-UA returns 403 on Turbo)
NSString *const kMVChromeUserAgent =
    @"Mozilla/5.0 (iPad; CPU OS 9_3_5 like Mac OS X) AppleWebKit/601.1.46 (KHTML, like Gecko) Version/9.0 Mobile/13G36 Safari/601.1";

@interface MVNetwork () <NSURLSessionDelegate, NSURLSessionTaskDelegate>
@property (nonatomic, strong) NSURLSession *session;
@property (nonatomic, strong) NSMutableSet<NSNumber *> *noRedirectTaskIds;
@end

@implementation MVNetwork

+ (instancetype)shared {
    static MVNetwork *instance = nil;
    static dispatch_once_t onceToken;
    dispatch_once(&onceToken, ^{
        instance = [[MVNetwork alloc] init];
    });
    return instance;
}

- (instancetype)init {
    self = [super init];
    if (self) {
        _noRedirectTaskIds = [NSMutableSet set];

        NSURLSessionConfiguration *cfg = [NSURLSessionConfiguration defaultSessionConfiguration];
        cfg.HTTPAdditionalHeaders = @{
            @"User-Agent": kMVChromeUserAgent
        };
        cfg.requestCachePolicy = NSURLRequestReloadIgnoringLocalCacheData;
        cfg.URLCache = nil;
        cfg.timeoutIntervalForRequest = 15.0;
        cfg.timeoutIntervalForResource = 60.0;

        NSOperationQueue *delegateQueue = [[NSOperationQueue alloc] init];
        delegateQueue.name = @"com.alex.mauve.network";
        delegateQueue.maxConcurrentOperationCount = 6;

        _session = [NSURLSession sessionWithConfiguration:cfg delegate:self delegateQueue:delegateQueue];
    }
    return self;
}

- (NSURLSessionDataTask *)GET:(NSString *)urlString
                      headers:(NSDictionary<NSString *, NSString *> *)headers
                      timeout:(NSTimeInterval)timeout
                   completion:(void (^)(NSData *data, NSHTTPURLResponse *response, NSError *error))completion {
    NSURL *url = [NSURL URLWithString:urlString ?: @""];
    if (!url) {
        NSError *err = [NSError errorWithDomain:@"MVNetwork" code:-1000 userInfo:@{NSLocalizedDescriptionKey: @"Invalid URL"}];
        if (completion) completion(nil, nil, err);
        return nil;
    }

    NSMutableURLRequest *req = [NSMutableURLRequest requestWithURL:url
                                                       cachePolicy:NSURLRequestReloadIgnoringLocalCacheData
                                                   timeoutInterval:timeout > 0 ? timeout : 15.0];
    req.HTTPMethod = @"GET";
    [req setValue:kMVChromeUserAgent forHTTPHeaderField:@"User-Agent"];
    for (NSString *key in headers) {
        id val = headers[key];
        if ([val isKindOfClass:[NSString class]]) {
            [req setValue:(NSString *)val forHTTPHeaderField:key];
        }
    }

    NSURLSessionDataTask *task = [self.session dataTaskWithRequest:req completionHandler:^(NSData *data, NSURLResponse *response, NSError *error) {
        NSHTTPURLResponse *httpResp = [response isKindOfClass:[NSHTTPURLResponse class]] ? (NSHTTPURLResponse *)response : nil;
        if (error && error.code != NSURLErrorCancelled) {
            MVLog(@"NET ERR [%@] %@ -> %@", url.host ?: urlString, @(error.code), error.localizedDescription);
        }
        if (completion) {
            completion(data, httpResp, error);
        }
    }];
    [task resume];
    return task;
}

- (NSURLSessionDataTask *)fetchNoRedirect:(NSString *)urlString
                                  timeout:(NSTimeInterval)timeout
                               completion:(void (^)(NSInteger status, NSString *location, NSError *error))completion {
    NSURL *url = [NSURL URLWithString:urlString ?: @""];
    if (!url) {
        NSError *err = [NSError errorWithDomain:@"MVNetwork" code:-1000 userInfo:@{NSLocalizedDescriptionKey: @"Invalid URL"}];
        if (completion) completion(0, nil, err);
        return nil;
    }

    NSMutableURLRequest *req = [NSMutableURLRequest requestWithURL:url
                                                       cachePolicy:NSURLRequestReloadIgnoringLocalCacheData
                                                   timeoutInterval:timeout > 0 ? timeout : 6.0];
    req.HTTPMethod = @"GET";
    [req setValue:kMVChromeUserAgent forHTTPHeaderField:@"User-Agent"];
    [req setValue:@"text/html,*/*" forHTTPHeaderField:@"Accept"];

    __weak typeof(self) weakSelf = self;
    __block NSNumber *taskIdNum = nil;
    NSURLSessionDataTask *task = [self.session dataTaskWithRequest:req completionHandler:^(NSData *data, NSURLResponse *response, NSError *error) {
        (void)data;
        __strong typeof(weakSelf) strongSelf = weakSelf;
        if (strongSelf && taskIdNum) {
            @synchronized(strongSelf.noRedirectTaskIds) {
                [strongSelf.noRedirectTaskIds removeObject:taskIdNum];
            }
        }
        NSHTTPURLResponse *httpResp = [response isKindOfClass:[NSHTTPURLResponse class]] ? (NSHTTPURLResponse *)response : nil;
        NSInteger status = httpResp ? httpResp.statusCode : 0;
        NSString *location = nil;
        if (httpResp) {
            for (NSString *k in httpResp.allHeaderFields) {
                if ([k caseInsensitiveCompare:@"Location"] == NSOrderedSame) {
                    location = [httpResp.allHeaderFields[k] description];
                    break;
                }
            }
        }
        if (error && error.code != NSURLErrorCancelled) {
            MVLog(@"NET NOREDIR ERR [%@] -> %@", urlString, error.localizedDescription);
        }
        if (completion) {
            completion(status, location, error);
        }
    }];

    taskIdNum = @(task.taskIdentifier);
    @synchronized(self.noRedirectTaskIds) {
        [self.noRedirectTaskIds addObject:taskIdNum];
    }
    [task resume];
    return task;
}

#pragma mark - NSURLSessionDelegate & NSURLSessionTaskDelegate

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
              task:(NSURLSessionTask *)task
willPerformHTTPRedirection:(NSHTTPURLResponse *)response
        newRequest:(NSURLRequest *)request
 completionHandler:(void (^)(NSURLRequest *))completionHandler {
    (void)session;
    (void)response;
    BOOL blockRedirect = NO;
    @synchronized(self.noRedirectTaskIds) {
        blockRedirect = [self.noRedirectTaskIds containsObject:@(task.taskIdentifier)];
    }
    completionHandler(blockRedirect ? nil : request);
}

@end
