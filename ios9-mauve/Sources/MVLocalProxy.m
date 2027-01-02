#import "MVLocalProxy.h"
#import <UIKit/UIKit.h>
#import "MVLog.h"
#import "MVNetwork.h"
#import "MVHLSRewriter.h"
#import "GCDWebServer.h"
#import "GCDWebServerRequest.h"
#import "GCDWebServerResponse.h"
#import "GCDWebServerDataResponse.h"

static const NSUInteger kMVMaxHlsMetaEntries = 2000;
static const NSUInteger kMVLookaheadMaxBytes = 12U * 1024U * 1024U;

@interface MVLocalProxy ()
@property (nonatomic, strong) GCDWebServer *server;
@property (nonatomic, assign, readwrite) BOOL running;
@property (nonatomic, assign, readwrite) NSUInteger port;
@property (nonatomic, copy, readwrite) NSString *startErrorMessage;
@property (nonatomic, strong) NSMutableDictionary<NSString *, NSArray<NSString *> *> *audioMeta;
@property (nonatomic, strong) NSMutableArray<NSString *> *audioMetaOrder;
// 1-step HLS segment lookahead with request coalescing (#72)
@property (nonatomic, strong) NSMutableDictionary<NSString *, NSString *> *nextSegByUrl;
@property (nonatomic, copy) NSString *prefetchedSegUrl;
@property (nonatomic, strong) NSData *prefetchedSegData;
@property (nonatomic, copy) NSString *prefetchedSegContentType;
@property (nonatomic, copy) NSString *inflightPrefetchUrl;
@property (nonatomic, strong) NSURLSessionDataTask *inflightPrefetchTask;
@property (nonatomic, strong) NSMutableArray<GCDWebServerCompletionBlock> *inflightWaiters;
@end

@implementation MVLocalProxy

+ (instancetype)shared {
    static MVLocalProxy *instance = nil;
    static dispatch_once_t onceToken;
    dispatch_once(&onceToken, ^{
        instance = [[MVLocalProxy alloc] init];
    });
    return instance;
}

- (instancetype)init {
    self = [super init];
    if (self) {
        _audioMeta = [NSMutableDictionary dictionary];
        _audioMetaOrder = [NSMutableArray array];
        _nextSegByUrl = [NSMutableDictionary dictionary];
        _inflightWaiters = [NSMutableArray array];
        [[NSNotificationCenter defaultCenter] addObserver:self
                                                 selector:@selector(clearLookaheadCache)
                                                     name:UIApplicationDidReceiveMemoryWarningNotification
                                                   object:nil];
    }
    return self;
}

- (void)dealloc {
    [[NSNotificationCenter defaultCenter] removeObserver:self];
}

- (void)clearLookaheadCache {
    @synchronized(self.nextSegByUrl) {
        self.prefetchedSegUrl = nil;
        self.prefetchedSegData = nil;
        self.prefetchedSegContentType = nil;
        [self.inflightPrefetchTask cancel];
        self.inflightPrefetchTask = nil;
        self.inflightPrefetchUrl = nil;
        NSArray<GCDWebServerCompletionBlock> *waiters = [self.inflightWaiters copy];
        [self.inflightWaiters removeAllObjects];
        for (GCDWebServerCompletionBlock cb in waiters) {
            cb([GCDWebServerResponse responseWithStatusCode:502]);
        }
    }
}

- (void)indexVariantSegmentsFromText:(NSString *)text baseURL:(NSURL *)baseURL {
    if (text.length == 0 || !baseURL) return;
    NSArray<NSString *> *lines = [text componentsSeparatedByCharactersInSet:[NSCharacterSet newlineCharacterSet]];
    NSMutableArray<NSString *> *segUrls = [NSMutableArray array];
    for (NSString *raw in lines) {
        NSString *line = [raw stringByTrimmingCharactersInSet:[NSCharacterSet whitespaceAndNewlineCharacterSet]];
        if (line.length == 0 || [line hasPrefix:@"#"]) continue;
        NSURL *abs = [NSURL URLWithString:line relativeToURL:baseURL];
        NSString *absStr = abs.absoluteString;
        if (absStr.length > 0 && [self isAllowedUpstreamURL:absStr] && ![[abs.path lowercaseString] hasSuffix:@".m3u8"]) {
            [segUrls addObject:absStr];
        }
    }
    if (segUrls.count < 2) return;
    @synchronized(self.nextSegByUrl) {
        if (self.nextSegByUrl.count > 1200) {
            [self.nextSegByUrl removeAllObjects];
        }
        for (NSUInteger i = 0; i + 1 < segUrls.count; i++) {
            self.nextSegByUrl[segUrls[i]] = segUrls[i + 1];
        }
    }
}

- (void)prefetchNextSegmentAfter:(NSString *)currentSegUrl headers:(NSDictionary<NSString *, NSString *> *)headers {
    NSString *nextUrl = nil;
    @synchronized(self.nextSegByUrl) {
        nextUrl = self.nextSegByUrl[currentSegUrl];
        if (nextUrl.length == 0) return;
        if ([nextUrl isEqualToString:self.prefetchedSegUrl] && self.prefetchedSegData.length > 0) return;
        if ([nextUrl isEqualToString:self.inflightPrefetchUrl]) return;

        // Cancel stale lookahead on seek
        [self.inflightPrefetchTask cancel];
        self.inflightPrefetchTask = nil;
        self.inflightPrefetchUrl = nextUrl;
    }

    __weak typeof(self) weakSelf = self;
    NSURLSessionDataTask *task = [[MVNetwork shared] GET:nextUrl headers:headers timeout:20.0 completion:^(NSData *data, NSHTTPURLResponse *resp, NSError *error) {
        __strong typeof(weakSelf) strongSelf = weakSelf;
        if (!strongSelf) return;

        NSString *ct = @"video/mp2t";
        if (resp) {
            for (NSString *k in resp.allHeaderFields) {
                if ([k caseInsensitiveCompare:@"Content-Type"] == NSOrderedSame) {
                    NSString *val = [resp.allHeaderFields[k] description];
                    if (val.length > 0) ct = val;
                    break;
                }
            }
        }
        BOOL ok = (!error && resp && resp.statusCode >= 200 && resp.statusCode < 300 && data.length > 0 && data.length <= kMVLookaheadMaxBytes);

        NSArray<GCDWebServerCompletionBlock> *waiters = nil;
        @synchronized(strongSelf.nextSegByUrl) {
            if (![strongSelf.inflightPrefetchUrl isEqualToString:nextUrl]) {
                return;
            }
            strongSelf.inflightPrefetchTask = nil;
            strongSelf.inflightPrefetchUrl = nil;
            waiters = [strongSelf.inflightWaiters copy];
            [strongSelf.inflightWaiters removeAllObjects];
            if (ok && waiters.count == 0) {
                strongSelf.prefetchedSegUrl = nextUrl;
                strongSelf.prefetchedSegData = data;
                strongSelf.prefetchedSegContentType = ct;
            }
        }

        for (GCDWebServerCompletionBlock cb in waiters) {
            if (ok) {
                GCDWebServerDataResponse *r = [GCDWebServerDataResponse responseWithData:data contentType:ct];
                r.cacheControlMaxAge = 0;
                cb(r);
            } else {
                cb([GCDWebServerResponse responseWithStatusCode:502]);
            }
        }
    }];

    @synchronized(self.nextSegByUrl) {
        if ([self.inflightPrefetchUrl isEqualToString:nextUrl]) {
            self.inflightPrefetchTask = task;
        } else {
            [task cancel];
        }
    }
}

- (void)registerAudioNames:(NSArray<NSString *> *)names forRawHls:(NSString *)rawHls {
    if (rawHls.length == 0 || names.count == 0) return;
    @synchronized(self.audioMeta) {
        if (!self.audioMeta[rawHls]) {
            [self.audioMetaOrder addObject:rawHls];
            while (self.audioMetaOrder.count > kMVMaxHlsMetaEntries) {
                NSString *oldest = self.audioMetaOrder.firstObject;
                [self.audioMetaOrder removeObjectAtIndex:0];
                if (oldest) [self.audioMeta removeObjectForKey:oldest];
            }
        }
        self.audioMeta[rawHls] = [names copy];
    }
}

- (NSArray<NSString *> *)audioNamesForRawHls:(NSString *)rawHls {
    if (rawHls.length == 0) return nil;
    @synchronized(self.audioMeta) {
        return self.audioMeta[rawHls];
    }
}

- (NSURL *)playURLForRawHls:(NSString *)rawHls audio:(NSInteger)audioIndex maxHeight:(NSInteger)maxHeight {
    if (!self.running || self.port == 0 || rawHls.length == 0) return nil;
    NSString *token = [MVHLSRewriter b64urlEncode:rawHls];
    NSString *urlStr = [NSString stringWithFormat:@"http://127.0.0.1:%lu/hls/master/%@.m3u8?a=%ld&h=%ld",
                        (unsigned long)self.port,
                        token,
                        (long)MAX(0, audioIndex),
                        (long)(maxHeight > 0 ? maxHeight : 720)];
    return [NSURL URLWithString:urlStr];
}

- (NSURL *)playURLForRawMp4:(NSString *)rawMp4 {
    if (!self.running || self.port == 0 || rawMp4.length == 0) return nil;
    NSString *token = [MVHLSRewriter b64urlEncode:rawMp4];
    NSString *urlStr = [NSString stringWithFormat:@"http://127.0.0.1:%lu/mp4/%@.mp4",
                        (unsigned long)self.port,
                        token];
    return [NSURL URLWithString:urlStr];
}

- (BOOL)isAllowedUpstreamURL:(NSString *)urlStr {
    if (urlStr.length == 0) return NO;
    NSURL *u = [NSURL URLWithString:urlStr];
    NSString *scheme = [u.scheme lowercaseString];
    if (!([scheme isEqualToString:@"http"] || [scheme isEqualToString:@"https"])) return NO;
    NSString *host = [u.host lowercaseString];
    if (host.length == 0) return NO;
    if ([host isEqualToString:@"localhost"] ||
        [host hasPrefix:@"127."] ||
        [host hasPrefix:@"10."] ||
        [host hasPrefix:@"192.168."] ||
        [host hasPrefix:@"169.254."] ||
        [host isEqualToString:@"::1"]) {
        return NO;
    }
    return YES;
}

- (BOOL)start {
    if (self.running && self.server.isRunning) return YES;

    [GCDWebServer setLogLevel:3];
    self.server = [[GCDWebServer alloc] init];

    __weak typeof(self) weakSelf = self;
    [self.server addHandlerWithMatchBlock:^GCDWebServerRequest *(NSString *requestMethod,
                                                                 NSURL *requestURL,
                                                                 NSDictionary *requestHeaders,
                                                                 NSString *urlPath,
                                                                 NSDictionary *urlQuery) {
        if (!([requestMethod isEqualToString:@"GET"] || [requestMethod isEqualToString:@"HEAD"])) {
            return nil;
        }
        if (![urlPath hasPrefix:@"/hls/"] && ![urlPath hasPrefix:@"/mp4/"]) {
            return nil;
        }
        return [[GCDWebServerRequest alloc] initWithMethod:requestMethod
                                                       url:requestURL
                                                   headers:requestHeaders
                                                      path:urlPath
                                                     query:urlQuery];
    } asyncProcessBlock:^(GCDWebServerRequest *request, GCDWebServerCompletionBlock completionBlock) {
        __strong typeof(weakSelf) strongSelf = weakSelf;
        if (!strongSelf) {
            completionBlock([GCDWebServerResponse responseWithStatusCode:500]);
            return;
        }
        [strongSelf handleProxyRequest:request completion:completionBlock];
    }];

    NSError *err = nil;
    NSDictionary *options = @{
        GCDWebServerOption_Port: @0,
        GCDWebServerOption_BindToLocalhost: @YES,
        GCDWebServerOption_AutomaticallySuspendInBackground: @NO
    };

    BOOL ok = [self.server startWithOptions:options error:&err];
    if (ok) {
        self.running = YES;
        self.port = self.server.port;
        self.startErrorMessage = nil;
        MVLog(@"LocalProxy started at http://127.0.0.1:%lu", (unsigned long)self.port);
    } else {
        self.running = NO;
        self.port = 0;
        self.startErrorMessage = err.localizedDescription ?: @"Не удалось запустить локальный HLS-прокси";
        MVLog(@"LocalProxy START FAILED: %@", self.startErrorMessage);
    }
    return ok;
}

- (NSDictionary<NSString *, NSString *> *)upstreamHeadersForURL:(NSString *)urlStr {
    NSURL *u = [NSURL URLWithString:urlStr ?: @""];
    NSString *host = [u.host lowercaseString];
    if ([host rangeOfString:@"obrut.show"].location != NSNotFound ||
        [host rangeOfString:@"superdupercdn"].location != NSNotFound) {
        return @{ @"Referer": @"https://obrut.show/" };
    }
    return @{ @"Referer": @"https://api.datavex.ws/" };
}

- (void)handleProxyRequest:(GCDWebServerRequest *)request completion:(GCDWebServerCompletionBlock)completion {
    NSString *path = request.path ?: @"";

    // 0. Direct MP4 Range-206 streaming proxy: /mp4/<b64>.mp4 (bounded 2 MB chunks for 512 MB iPad RAM safety)
    if ([path hasPrefix:@"/mp4/"] && [path hasSuffix:@".mp4"]) {
        NSString *token = [path substringWithRange:NSMakeRange(5, path.length - 5 - 4)];
        NSString *upstreamStr = [MVHLSRewriter b64urlDecode:token];
        if (![self isAllowedUpstreamURL:upstreamStr]) {
            completion([GCDWebServerResponse responseWithStatusCode:400]);
            return;
        }

        long long reqStart = 0;
        long long reqEnd = -1;
        NSString *rangeHdr = request.headers[@"Range"] ?: request.headers[@"range"];
        if (rangeHdr.length > 0) {
            NSRegularExpression *re = [NSRegularExpression regularExpressionWithPattern:@"bytes=(\\d+)-(\\d*)" options:NSRegularExpressionCaseInsensitive error:nil];
            NSTextCheckingResult *m = [re firstMatchInString:rangeHdr options:0 range:NSMakeRange(0, rangeHdr.length)];
            if (m && m.numberOfRanges >= 3) {
                reqStart = [[rangeHdr substringWithRange:[m rangeAtIndex:1]] longLongValue];
                NSString *endStr = [rangeHdr substringWithRange:[m rangeAtIndex:2]];
                if (endStr.length > 0) reqEnd = [endStr longLongValue];
            }
        }

        const long long kMaxChunk = 2LL * 1024LL * 1024LL; // 2 MB chunk
        long long clampedEnd = (reqEnd >= reqStart) ? MIN(reqEnd, reqStart + kMaxChunk - 1) : (reqStart + kMaxChunk - 1);
        if ([request.method isEqualToString:@"HEAD"]) {
            clampedEnd = reqStart + 1;
        }

        NSMutableDictionary<NSString *, NSString *> *hdrs = [[self upstreamHeadersForURL:upstreamStr] mutableCopy];
        hdrs[@"Range"] = [NSString stringWithFormat:@"bytes=%lld-%lld", reqStart, clampedEnd];

        [[MVNetwork shared] GET:upstreamStr headers:hdrs timeout:25.0 completion:^(NSData *data, NSHTTPURLResponse *resp, NSError *error) {
            if (error || !resp || resp.statusCode >= 400 || (data.length == 0 && ![request.method isEqualToString:@"HEAD"])) {
                MVLog(@"Proxy MP4 502 status=%ld err=%@", (long)(resp ? resp.statusCode : 0), error.localizedDescription ?: @"-");
                completion([GCDWebServerResponse responseWithStatusCode:502]);
                return;
            }
            NSString *ct = @"video/mp4";
            NSString *contentRange = nil;
            for (NSString *k in resp.allHeaderFields) {
                if ([k caseInsensitiveCompare:@"Content-Type"] == NSOrderedSame) {
                    NSString *v = [resp.allHeaderFields[k] description];
                    if (v.length > 0) ct = v;
                } else if ([k caseInsensitiveCompare:@"Content-Range"] == NSOrderedSame) {
                    contentRange = [resp.allHeaderFields[k] description];
                }
            }

            if ([request.method isEqualToString:@"HEAD"]) {
                GCDWebServerResponse *headResp = [GCDWebServerResponse responseWithStatusCode:200];
                headResp.contentType = ct;
                [headResp setValue:@"bytes" forAdditionalHeader:@"Accept-Ranges"];
                if (contentRange.length > 0) {
                    NSRange slash = [contentRange rangeOfString:@"/"];
                    if (slash.location != NSNotFound) {
                        long long total = [[contentRange substringFromIndex:slash.location + 1] longLongValue];
                        if (total > 0) headResp.contentLength = (NSUInteger)total;
                    }
                }
                completion(headResp);
                return;
            }

            GCDWebServerDataResponse *outResp = [GCDWebServerDataResponse responseWithData:data contentType:ct];
            outResp.statusCode = (resp.statusCode == 206 && contentRange.length > 0) ? 206 : 200;
            if (contentRange.length > 0 && outResp.statusCode == 206) {
                [outResp setValue:contentRange forAdditionalHeader:@"Content-Range"];
            }
            [outResp setValue:@"bytes" forAdditionalHeader:@"Accept-Ranges"];
            outResp.cacheControlMaxAge = 0;
            completion(outResp);
        }];
        return;
    }

    // 1. Master playlist: /hls/master/<b64>.m3u8
    if ([path hasPrefix:@"/hls/master/"] && [path hasSuffix:@".m3u8"]) {
        NSString *token = [path substringWithRange:NSMakeRange(12, path.length - 12 - 5)];
        NSString *upstreamStr = [MVHLSRewriter b64urlDecode:token];
        if (![self isAllowedUpstreamURL:upstreamStr]) {
            MVLog(@"Proxy 400 invalid master token");
            completion([GCDWebServerResponse responseWithStatusCode:400]);
            return;
        }
        NSDictionary *upstreamHeaders = [self upstreamHeadersForURL:upstreamStr];

        NSInteger audioIdx = [request.query[@"a"] integerValue];
        if (audioIdx < 0) audioIdx = 0;
        NSInteger maxH = request.query[@"h"] ? [request.query[@"h"] integerValue] : 720;
        if (maxH <= 0) maxH = 720;

        NSArray<NSString *> *audioNames = [self audioNamesForRawHls:upstreamStr];
        [[MVNetwork shared] GET:upstreamStr headers:upstreamHeaders timeout:15.0 completion:^(NSData *data, NSHTTPURLResponse *resp, NSError *error) {
            if (error || !resp || resp.statusCode >= 400 || data.length == 0) {
                MVLog(@"Proxy MASTER 502 status=%ld err=%@ url=%@",
                      (long)(resp ? resp.statusCode : 0), error.localizedDescription ?: @"-", upstreamStr);
                completion([GCDWebServerResponse responseWithStatusCode:502]);
                return;
            }
            NSString *text = [[NSString alloc] initWithData:data encoding:NSUTF8StringEncoding];
            if (!text) text = [[NSString alloc] initWithData:data encoding:NSISOLatin1StringEncoding];
            NSURL *baseURL = resp.URL ?: [NSURL URLWithString:upstreamStr];
            NSString *rewritten = [MVHLSRewriter rewriteMaster:text ?: @""
                                                      upstream:baseURL
                                                    audioNames:audioNames
                                                    audioIndex:audioIdx
                                                     maxHeight:maxH];
            NSData *outData = [rewritten dataUsingEncoding:NSUTF8StringEncoding] ?: [NSData data];
            GCDWebServerDataResponse *outResp = [GCDWebServerDataResponse responseWithData:outData
                                                                               contentType:@"application/vnd.apple.mpegurl"];
            outResp.cacheControlMaxAge = 0;
            [outResp setValue:@"no-store" forAdditionalHeader:@"Cache-Control"];
            completion(outResp);
        }];
        return;
    }

    // 2. Variant playlist: /hls/pl/<b64>.m3u8
    if ([path hasPrefix:@"/hls/pl/"] && [path hasSuffix:@".m3u8"]) {
        NSString *token = [path substringWithRange:NSMakeRange(8, path.length - 8 - 5)];
        NSString *upstreamStr = [MVHLSRewriter b64urlDecode:token];
        if (![self isAllowedUpstreamURL:upstreamStr]) {
            MVLog(@"Proxy 400 invalid variant token");
            completion([GCDWebServerResponse responseWithStatusCode:400]);
            return;
        }
        NSDictionary *upstreamHeaders = [self upstreamHeadersForURL:upstreamStr];

        [[MVNetwork shared] GET:upstreamStr headers:upstreamHeaders timeout:15.0 completion:^(NSData *data, NSHTTPURLResponse *resp, NSError *error) {
            if (error || !resp || resp.statusCode >= 400 || data.length == 0) {
                MVLog(@"Proxy VARIANT 502 status=%ld err=%@", (long)(resp ? resp.statusCode : 0), error.localizedDescription ?: @"-");
                completion([GCDWebServerResponse responseWithStatusCode:502]);
                return;
            }
            NSString *text = [[NSString alloc] initWithData:data encoding:NSUTF8StringEncoding];
            if (!text) text = [[NSString alloc] initWithData:data encoding:NSISOLatin1StringEncoding];
            NSURL *baseURL = resp.URL ?: [NSURL URLWithString:upstreamStr];
            [self indexVariantSegmentsFromText:text ?: @"" baseURL:baseURL];
            NSString *rewritten = [MVHLSRewriter rewriteVariant:text ?: @"" base:baseURL];
            NSData *outData = [rewritten dataUsingEncoding:NSUTF8StringEncoding] ?: [NSData data];
            GCDWebServerDataResponse *outResp = [GCDWebServerDataResponse responseWithData:outData
                                                                               contentType:@"application/vnd.apple.mpegurl"];
            outResp.cacheControlMaxAge = 0;
            [outResp setValue:@"no-store" forAdditionalHeader:@"Cache-Control"];
            completion(outResp);
        }];
        return;
    }

    // 3. Media segment: /hls/seg/<b64>.<ext>
    if ([path hasPrefix:@"/hls/seg/"]) {
        NSString *rest = [path substringFromIndex:9];
        NSRange dotRange = [rest rangeOfString:@"." options:NSBackwardsSearch];
        NSString *token = (dotRange.location != NSNotFound) ? [rest substringToIndex:dotRange.location] : rest;
        NSString *upstreamStr = [MVHLSRewriter b64urlDecode:token];
        if (![self isAllowedUpstreamURL:upstreamStr]) {
            MVLog(@"Proxy 400 invalid seg token");
            completion([GCDWebServerResponse responseWithStatusCode:400]);
            return;
        }
        NSDictionary *upstreamHeaders = [self upstreamHeadersForURL:upstreamStr];

        NSMutableDictionary<NSString *, NSString *> *segHeaders = [upstreamHeaders mutableCopy];
        NSString *rangeHdr = request.headers[@"Range"] ?: request.headers[@"range"];
        if (rangeHdr.length > 0) {
            segHeaders[@"Range"] = rangeHdr;
        } else {
            // Fast path: serve from 1-step lookahead cache or coalesce onto in-flight prefetch (#72)
            NSData *hitData = nil;
            NSString *hitCt = nil;
            BOOL coalesced = NO;
            @synchronized(self.nextSegByUrl) {
                if ([upstreamStr isEqualToString:self.prefetchedSegUrl] && self.prefetchedSegData.length > 0) {
                    hitData = self.prefetchedSegData;
                    hitCt = self.prefetchedSegContentType ?: @"video/mp2t";
                    self.prefetchedSegUrl = nil;
                    self.prefetchedSegData = nil;
                    self.prefetchedSegContentType = nil;
                } else if ([upstreamStr isEqualToString:self.inflightPrefetchUrl]) {
                    [self.inflightWaiters addObject:[completion copy]];
                    coalesced = YES;
                }
            }
            if (hitData.length > 0) {
                GCDWebServerDataResponse *cachedResp = [GCDWebServerDataResponse responseWithData:hitData contentType:hitCt];
                cachedResp.cacheControlMaxAge = 0;
                completion(cachedResp);
                [self prefetchNextSegmentAfter:upstreamStr headers:upstreamHeaders];
                return;
            }
            if (coalesced) {
                return;
            }
        }

        [[MVNetwork shared] GET:upstreamStr headers:segHeaders timeout:25.0 completion:^(NSData *data, NSHTTPURLResponse *resp, NSError *error) {
            if (error || !resp || resp.statusCode >= 400 || data.length == 0) {
                MVLog(@"Proxy SEG 502 status=%ld err=%@", (long)(resp ? resp.statusCode : 0), error.localizedDescription ?: @"-");
                completion([GCDWebServerResponse responseWithStatusCode:502]);
                return;
            }
            NSString *ct = nil;
            NSString *contentRange = nil;
            NSString *acceptRanges = nil;
            for (NSString *k in resp.allHeaderFields) {
                if ([k caseInsensitiveCompare:@"Content-Type"] == NSOrderedSame) {
                    ct = [resp.allHeaderFields[k] description];
                } else if ([k caseInsensitiveCompare:@"Content-Range"] == NSOrderedSame) {
                    contentRange = [resp.allHeaderFields[k] description];
                } else if ([k caseInsensitiveCompare:@"Accept-Ranges"] == NSOrderedSame) {
                    acceptRanges = [resp.allHeaderFields[k] description];
                }
            }
            if (ct.length == 0) ct = @"video/mp2t";
            GCDWebServerDataResponse *outResp = [GCDWebServerDataResponse responseWithData:data contentType:ct];
            outResp.statusCode = (resp.statusCode == 206 && contentRange.length > 0) ? 206 : 200;
            if (contentRange.length > 0 && outResp.statusCode == 206) {
                [outResp setValue:contentRange forAdditionalHeader:@"Content-Range"];
            }
            if (acceptRanges.length > 0) {
                [outResp setValue:acceptRanges forAdditionalHeader:@"Accept-Ranges"];
            }
            outResp.cacheControlMaxAge = 0;
            completion(outResp);
            if (rangeHdr.length == 0 && outResp.statusCode == 200) {
                [self prefetchNextSegmentAfter:upstreamStr headers:upstreamHeaders];
            }
        }];
        return;
    }

    completion([GCDWebServerResponse responseWithStatusCode:404]);
}

@end
