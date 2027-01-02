#import "MVSourcesService.h"
#import "MVNetwork.h"
#import "MVCollapsParser.h"
#import "MVTurboParser.h"
#import "MVLocalProxy.h"
#import "MVLog.h"

static const NSTimeInterval kMVSourcesCacheTTL = 10.0 * 60.0;
static const NSTimeInterval kMVMirrorCacheTTL = 30.0 * 60.0;

@interface MVSourcesService ()
@property (nonatomic, strong) NSMutableDictionary<NSString *, NSDictionary *> *sourcesCache;
@property (nonatomic, strong) NSArray<NSString *> *mirrorOrigins;
@property (nonatomic, assign) NSTimeInterval mirrorOriginsAt;
@end

@implementation MVSourcesService

+ (instancetype)shared {
    static MVSourcesService *instance = nil;
    static dispatch_once_t onceToken;
    dispatch_once(&onceToken, ^{
        instance = [[MVSourcesService alloc] init];
    });
    return instance;
}

- (instancetype)init {
    self = [super init];
    if (self) {
        _sourcesCache = [NSMutableDictionary dictionary];
    }
    return self;
}

#pragma mark - Mirror Resolution

- (NSString *)originOfURLString:(NSString *)urlStr {
    NSURL *u = [NSURL URLWithString:urlStr ?: @""];
    if (!u.scheme || !u.host) return nil;
    if (u.port) {
        return [NSString stringWithFormat:@"%@://%@:%@", u.scheme, u.host, u.port];
    }
    return [NSString stringWithFormat:@"%@://%@", u.scheme, u.host];
}

- (void)followRedirectFrom:(NSString *)urlStr hopsLeft:(NSInteger)hops completion:(void (^)(NSString *origin))completion {
    if (hops <= 0 || urlStr.length == 0) {
        completion([self originOfURLString:urlStr]);
        return;
    }
    [[MVNetwork shared] fetchNoRedirect:urlStr timeout:5.0 completion:^(NSInteger status, NSString *location, NSError *error) {
        if (error) {
            completion(nil);
            return;
        }
        if (status >= 300 && status < 400 && location.length > 0) {
            NSURL *base = [NSURL URLWithString:urlStr];
            NSURL *next = [NSURL URLWithString:location relativeToURL:base];
            if (next.absoluteString.length > 0) {
                [self followRedirectFrom:next.absoluteString hopsLeft:hops - 1 completion:completion];
                return;
            }
        }
        completion([self originOfURLString:urlStr]);
    }];
}

- (void)resolveMirrorOrigins:(void (^)(NSArray<NSString *> *origins))completion {
    NSTimeInterval now = [[NSDate date] timeIntervalSince1970];
    @synchronized(self) {
        if (self.mirrorOrigins.count > 0 && (now - self.mirrorOriginsAt) < kMVMirrorCacheTTL) {
            completion(self.mirrorOrigins);
            return;
        }
    }

    NSArray<NSString *> *entries = @[
        @"https://kinokino.red/film/258687/",
        @"https://www.sspoisk.ru/film/258687/"
    ];

    dispatch_group_t group = dispatch_group_create();
    NSMutableOrderedSet<NSString *> *found = [NSMutableOrderedSet orderedSet];

    for (NSString *entry in entries) {
        dispatch_group_enter(group);
        [self followRedirectFrom:entry hopsLeft:4 completion:^(NSString *origin) {
            if (origin.length > 0) {
                @synchronized(found) {
                    [found addObject:origin];
                }
            }
            dispatch_group_leave(group);
        }];
    }

    dispatch_group_notify(group, dispatch_get_global_queue(DISPATCH_QUEUE_PRIORITY_DEFAULT, 0), ^{
        NSArray<NSString *> *result = found.count > 0
            ? [found array]
            : @[@"https://brogiro.lat", @"https://gimobrimo.lat"];
        @synchronized(self) {
            self.mirrorOrigins = result;
            self.mirrorOriginsAt = [[NSDate date] timeIntervalSince1970];
        }
        MVLog(@"SourcesService: resolved mirrors = %@", [result componentsJoinedByString:@", "]);
        completion(result);
    });
}

#pragma mark - Kinobox + Collaps Fetch

- (NSString *)normalizeURL:(NSString *)raw {
    NSString *s = [raw stringByTrimmingCharactersInSet:[NSCharacterSet whitespaceAndNewlineCharacterSet]];
    if (s.length == 0) return @"";
    if ([s hasPrefix:@"//"]) return [@"https:" stringByAppendingString:s];
    return s;
}

- (NSString *)labelForType:(NSString *)type {
    NSDictionary *map = @{
        @"COLLAPS": @"Collaps",
        @"KODIK": @"Kodik",
        @"ALLOHA": @"Alloha",
        @"TURBO": @"Turbo",
        @"HDVB": @"HDVB",
        @"VIDEOCDN": @"VideoCDN"
    };
    return map[type] ?: type;
}

- (void)registerAllAudioMetaForSources:(MVSources *)src {
    if ([src.kind isEqualToString:@"movie"]) {
        [[MVLocalProxy shared] registerAudioNames:src.movieAudioNames forRawHls:src.movieRawHls];
    } else if ([src.kind isEqualToString:@"series"]) {
        for (MVSeason *s in src.seasons) {
            for (MVEpisode *ep in s.episodes) {
                [[MVLocalProxy shared] registerAudioNames:ep.audioNames forRawHls:ep.rawHls];
            }
        }
    }
}

- (void)fetchTurboAtIndex:(NSUInteger)idx
               turboItems:(NSArray<MVFallbackLink *> *)turboItems
             collapsItems:(NSArray<MVFallbackLink *> *)collapsItems
                fallbacks:(NSMutableArray<MVFallbackLink *> *)fallbacks
                   origin:(NSString *)usedOrigin
                     kpId:(NSString *)kpId
               completion:(void (^)(MVSources *, NSError *))completion {
    if (idx >= turboItems.count) {
        [self fetchCollapsAtIndex:0 items:collapsItems fallbacks:fallbacks origin:usedOrigin kpId:kpId completion:completion];
        return;
    }

    MVFallbackLink *tb = turboItems[idx];
    NSDictionary *headers = @{
        @"Accept": @"text/html,*/*",
        @"Referer": [usedOrigin stringByAppendingString:@"/"]
    };
    [[MVNetwork shared] GET:tb.url headers:headers timeout:9.0 completion:^(NSData *data, NSHTTPURLResponse *resp, NSError *error) {
        if (!error && resp && resp.statusCode < 400 && data.length > 0) {
            NSString *html = [[NSString alloc] initWithData:data encoding:NSUTF8StringEncoding];
            if (!html) html = [[NSString alloc] initWithData:data encoding:NSISOLatin1StringEncoding];
            MVSources *parsed = [MVTurboParser parseHTML:html ?: @""];
            if (parsed) {
                parsed.kpId = kpId;
                parsed.providerName = @"Turbo";
                parsed.fallbacks = [fallbacks copy];
                [self registerAllAudioMetaForSources:parsed];
                @synchronized(self.sourcesCache) {
                    self.sourcesCache[kpId] = @{
                        @"at": @([[NSDate date] timeIntervalSince1970]),
                        @"sources": parsed
                    };
                }
                dispatch_async(dispatch_get_main_queue(), ^{
                    completion(parsed, nil);
                });
                return;
            }
        } else {
            MVLog(@"SourcesService: Turbo fetch failed for %@ status=%ld err=%@",
                  tb.url, (long)(resp ? resp.statusCode : 0), error.localizedDescription ?: @"-");
        }
        [self fetchTurboAtIndex:idx + 1
                     turboItems:turboItems
                   collapsItems:collapsItems
                      fallbacks:fallbacks
                         origin:usedOrigin
                           kpId:kpId
                     completion:completion];
    }];
}

- (void)fetchCollapsAtIndex:(NSUInteger)idx
                      items:(NSArray<MVFallbackLink *> *)collapsItems
                  fallbacks:(NSMutableArray<MVFallbackLink *> *)fallbacks
                     origin:(NSString *)usedOrigin
                       kpId:(NSString *)kpId
                 completion:(void (^)(MVSources *, NSError *))completion {
    if (idx >= collapsItems.count) {
        MVSources *none = [[MVSources alloc] init];
        none.kpId = kpId;
        none.kind = @"none";
        none.fallbacks = [fallbacks copy];
        MVLog(@"SourcesService: no playable native HLS for kpId=%@", kpId);
        dispatch_async(dispatch_get_main_queue(), ^{
            completion(none, nil);
        });
        return;
    }

    MVFallbackLink *col = collapsItems[idx];
    NSDictionary *headers = @{
        @"Accept": @"text/html,*/*",
        @"Referer": [usedOrigin stringByAppendingString:@"/"]
    };
    [[MVNetwork shared] GET:col.url headers:headers timeout:8.0 completion:^(NSData *data, NSHTTPURLResponse *resp, NSError *error) {
        if (!error && resp && resp.statusCode < 400 && data.length > 0) {
            NSString *html = [[NSString alloc] initWithData:data encoding:NSUTF8StringEncoding];
            if (!html) html = [[NSString alloc] initWithData:data encoding:NSISOLatin1StringEncoding];
            MVSources *parsed = [MVCollapsParser parseHTML:html ?: @""];
            if (parsed) {
                parsed.kpId = kpId;
                parsed.providerName = @"Collaps";
                parsed.fallbacks = [fallbacks copy];
                [self registerAllAudioMetaForSources:parsed];
                @synchronized(self.sourcesCache) {
                    self.sourcesCache[kpId] = @{
                        @"at": @([[NSDate date] timeIntervalSince1970]),
                        @"sources": parsed
                    };
                }
                dispatch_async(dispatch_get_main_queue(), ^{
                    completion(parsed, nil);
                });
                return;
            }
        } else {
            MVLog(@"SourcesService: Collaps fetch failed for %@ status=%ld err=%@",
                  col.url, (long)(resp ? resp.statusCode : 0), error.localizedDescription ?: @"-");
        }
        [self fetchCollapsAtIndex:idx + 1 items:collapsItems fallbacks:fallbacks origin:usedOrigin kpId:kpId completion:completion];
    }];
}

- (void)tryKinoboxOrigins:(NSArray<NSString *> *)origins
                    index:(NSUInteger)idx
                     kpId:(NSString *)kpId
                  lastErr:(NSError *)lastErr
               completion:(void (^)(MVSources *, NSError *))completion {
    if (idx >= origins.count) {
        MVSources *none = [[MVSources alloc] init];
        none.kpId = kpId;
        none.kind = @"none";
        MVLog(@"SourcesService: all mirrors failed for kpId=%@", kpId);
        dispatch_async(dispatch_get_main_queue(), ^{
            completion(none, lastErr);
        });
        return;
    }

    NSString *origin = origins[idx];
    NSString *apiUrl = [NSString stringWithFormat:@"%@/kinobox/index.php?kinopoisk=%@", origin, kpId];
    NSDictionary *headers = @{
        @"Accept": @"application/json",
        @"Referer": [NSString stringWithFormat:@"%@/watch?id=%@", origin, kpId]
    };

    [[MVNetwork shared] GET:apiUrl headers:headers timeout:7.0 completion:^(NSData *data, NSHTTPURLResponse *resp, NSError *error) {
        if (error || !resp || resp.statusCode >= 400 || data.length == 0) {
            [self tryKinoboxOrigins:origins index:idx + 1 kpId:kpId lastErr:(error ?: lastErr) completion:completion];
            return;
        }

        id json = [NSJSONSerialization JSONObjectWithData:data options:0 error:nil];
        NSArray *arr = ([json isKindOfClass:[NSDictionary class]] && [json[@"data"] isKindOfClass:[NSArray class]]) ? json[@"data"] : nil;

        NSMutableArray<MVFallbackLink *> *turboItems = [NSMutableArray array];
        NSMutableArray<MVFallbackLink *> *collapsItems = [NSMutableArray array];
        NSMutableArray<MVFallbackLink *> *fallbacks = [NSMutableArray array];

        for (id item in arr) {
            if (![item isKindOfClass:[NSDictionary class]]) continue;
            NSString *rawUrl = [item[@"iframeUrl"] isKindOfClass:[NSString class]] ? item[@"iframeUrl"] : @"";
            NSString *url = [self normalizeURL:rawUrl];
            if (url.length == 0) continue;

            NSString *type = [item[@"type"] isKindOfClass:[NSString class]] ? [[item[@"type"] uppercaseString] copy] : @"STREAM";
            NSString *q = [item[@"quality"] isKindOfClass:[NSString class]] ? [item[@"quality"] stringByTrimmingCharactersInSet:[NSCharacterSet whitespaceAndNewlineCharacterSet]] : @"";
            if ([q isEqualToString:@"null"]) q = @"";
            NSString *tr = [item[@"translation"] isKindOfClass:[NSString class]] ? [item[@"translation"] stringByTrimmingCharactersInSet:[NSCharacterSet whitespaceAndNewlineCharacterSet]] : @"";
            if ([tr caseInsensitiveCompare:@"не указано"] == NSOrderedSame) tr = @"";

            NSString *baseName = [self labelForType:type];
            NSString *extra = q.length > 0 ? q : tr;
            NSString *label = extra.length > 0 ? [NSString stringWithFormat:@"%@ · %@", baseName, extra] : baseName;

            MVFallbackLink *link = [[MVFallbackLink alloc] init];
            link.type = type;
            link.label = label;
            link.url = url;
            link.referer = [origin stringByAppendingString:@"/"];

            if ([type isEqualToString:@"COLLAPS"]) {
                [collapsItems addObject:link];
            } else {
                if ([type isEqualToString:@"TURBO"]) {
                    [turboItems addObject:link];
                }
                [fallbacks addObject:link];
            }
        }

        // Prioritize iOS 9 ES5-compatible Turbo first, then Alloha, Kodik, and Collaps Web as fallback
        [fallbacks sortUsingComparator:^NSComparisonResult(MVFallbackLink *a, MVFallbackLink *b) {
            NSArray<NSString *> *order = @[@"TURBO", @"ALLOHA", @"KODIK", @"HDVB", @"VIDEOCDN"];
            NSUInteger ia = [order indexOfObject:a.type ?: @""];
            NSUInteger ib = [order indexOfObject:b.type ?: @""];
            if (ia == ib) return NSOrderedSame;
            return (ia < ib) ? NSOrderedAscending : NSOrderedDescending;
        }];
        for (MVFallbackLink *col in collapsItems) {
            MVFallbackLink *webCol = [[MVFallbackLink alloc] init];
            webCol.type = @"COLLAPS_WEB";
            webCol.label = @"Collaps (Веб)";
            webCol.url = col.url;
            webCol.referer = col.referer;
            [fallbacks addObject:webCol];
        }

        if (turboItems.count == 0 && collapsItems.count == 0 && fallbacks.count == 0) {
            [self tryKinoboxOrigins:origins index:idx + 1 kpId:kpId lastErr:lastErr completion:completion];
            return;
        }

        MVLog(@"SourcesService: kinobox (%@) kpId=%@ -> turbo=%lu, collaps=%lu, web=%lu",
              origin, kpId, (unsigned long)turboItems.count, (unsigned long)collapsItems.count, (unsigned long)fallbacks.count);
        // Try clean ad-free Turbo native HLS first; fall back to Collaps if Turbo is unavailable
        [self fetchTurboAtIndex:0
                     turboItems:turboItems
                   collapsItems:collapsItems
                      fallbacks:fallbacks
                         origin:origin
                           kpId:kpId
                     completion:completion];
    }];
}

- (void)sourcesForKpId:(NSString *)kpId
               refresh:(BOOL)refresh
            completion:(void (^)(MVSources *sources, NSError *error))completion {
    NSString *cleanId = [(kpId ?: @"") stringByTrimmingCharactersInSet:[NSCharacterSet whitespaceAndNewlineCharacterSet]];
    if (cleanId.length == 0 || [cleanId rangeOfString:@"^\\d+$" options:NSRegularExpressionSearch].location == NSNotFound) {
        MVSources *none = [[MVSources alloc] init];
        none.kpId = cleanId;
        dispatch_async(dispatch_get_main_queue(), ^{
            completion(none, nil);
        });
        return;
    }

    if (!refresh) {
        @synchronized(self.sourcesCache) {
            NSDictionary *entry = self.sourcesCache[cleanId];
            if (entry) {
                NSTimeInterval age = [[NSDate date] timeIntervalSince1970] - [entry[@"at"] doubleValue];
                if (age < kMVSourcesCacheTTL) {
                    MVSources *cached = entry[@"sources"];
                    dispatch_async(dispatch_get_main_queue(), ^{
                        completion(cached, nil);
                    });
                    return;
                }
            }
        }
    }

    [self resolveMirrorOrigins:^(NSArray<NSString *> *origins) {
        [self tryKinoboxOrigins:origins index:0 kpId:cleanId lastErr:nil completion:completion];
    }];
}

@end
