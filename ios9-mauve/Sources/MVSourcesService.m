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
        NSMutableOrderedSet<NSString *> *merged = [NSMutableOrderedSet orderedSetWithOrderedSet:found];
        [merged addObject:@"https://brogiro.lat"];
        [merged addObject:@"https://gimobrimo.lat"];
        NSArray<NSString *> *result = [merged array];
        @synchronized(self) {
            self.mirrorOrigins = result;
            self.mirrorOriginsAt = [[NSDate date] timeIntervalSince1970];
        }
        MVLog(@"SourcesService: resolved mirrors = %@", [result componentsJoinedByString:@", "]);
        completion(result);
    });
}

#pragma mark - Kinobox + Auto-Probe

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
        if (src.movieRawHls.length > 0) {
            [[MVLocalProxy shared] registerAudioNames:src.movieAudioNames forRawHls:src.movieRawHls];
        }
        if (src.collapsMovieRawHls.length > 0) {
            [[MVLocalProxy shared] registerAudioNames:src.movieAudioNames forRawHls:src.collapsMovieRawHls];
        }
    } else if ([src.kind isEqualToString:@"series"]) {
        for (MVSeason *s in src.seasons) {
            for (MVEpisode *ep in s.episodes) {
                [[MVLocalProxy shared] registerAudioNames:ep.audioNames forRawHls:ep.rawHls];
            }
        }
    }
}

// Probes all candidate playback methods concurrently and picks the best live working one for Auto mode
- (void)probeCandidatesAndFinishSources:(MVSources *)src
                                 kpId:(NSString *)kpId
                           completion:(void (^)(MVSources *, NSError *))completion {
    NSMutableArray<MVSourceCandidate *> *cands = [NSMutableArray array];

    // 1. Native Turbo MP4 (best on iOS 9: direct Range-206 MP4, 0% ads, no 5-min cutoff)
    NSString *sampleMp4 = nil;
    if ([src.providerName isEqualToString:@"Turbo"]) {
        if ([src.kind isEqualToString:@"movie"]) {
            sampleMp4 = [src movieMp4ForAudioIndex:0 maxHeight:720];
        } else if ([src.kind isEqualToString:@"series"] && src.seasons.count > 0 && src.seasons[0].episodes.count > 0) {
            sampleMp4 = [src.seasons[0].episodes[0] mp4ForAudioIndex:0 maxHeight:720];
        }
    }
    if (sampleMp4.length > 0) {
        MVSourceCandidate *c = [[MVSourceCandidate alloc] init];
        c.sourceId = @"TURBO_MP4";
        c.label = @"Turbo MP4 (AVPlayer · без рекламы)";
        c.mode = @"mp4";
        c.url = sampleMp4;
        c.referer = @"https://obrut.show/";
        [cands addObject:c];
    }

    // 2. Native Turbo HLS (AVPlayer · 0% ads)
    NSString *sampleTurboHls = nil;
    if ([src.providerName isEqualToString:@"Turbo"]) {
        if ([src.kind isEqualToString:@"movie"]) {
            sampleTurboHls = [src movieHlsForAudioIndex:0];
        } else if ([src.kind isEqualToString:@"series"] && src.seasons.count > 0 && src.seasons[0].episodes.count > 0) {
            sampleTurboHls = [src.seasons[0].episodes[0] hlsForAudioIndex:0];
        }
    }
    if (sampleTurboHls.length > 0) {
        MVSourceCandidate *c = [[MVSourceCandidate alloc] init];
        c.sourceId = @"TURBO_HLS";
        c.label = @"Turbo HLS (AVPlayer · без рекламы)";
        c.mode = @"hls";
        c.url = sampleTurboHls;
        c.referer = @"https://obrut.show/";
        [cands addObject:c];
    }

    // 3. Native Collaps HLS (if available)
    NSString *sampleCollapsHls = nil;
    if ([src.providerName isEqualToString:@"Collaps"]) {
        if ([src.kind isEqualToString:@"movie"]) {
            sampleCollapsHls = src.movieRawHls;
        } else if ([src.kind isEqualToString:@"series"] && src.seasons.count > 0 && src.seasons[0].episodes.count > 0) {
            sampleCollapsHls = src.seasons[0].episodes[0].rawHls;
        }
    } else if (src.collapsMovieRawHls.length > 0) {
        sampleCollapsHls = src.collapsMovieRawHls;
    }
    if (sampleCollapsHls.length > 0) {
        MVSourceCandidate *c = [[MVSourceCandidate alloc] init];
        c.sourceId = @"COLLAPS_HLS";
        c.label = @"Collaps HLS (AVPlayer)";
        c.mode = @"hls";
        c.url = sampleCollapsHls;
        c.referer = @"https://api.datavex.ws/";
        [cands addObject:c];
    }

    // 4. Web Players (Turbo Web, Alloha, Kodik, Collaps Web)
    for (MVFallbackLink *fb in src.fallbacks) {
        MVSourceCandidate *c = [[MVSourceCandidate alloc] init];
        NSString *t = fb.type.length > 0 ? fb.type : @"WEB";
        c.sourceId = [t isEqualToString:@"TURBO"] ? @"TURBO_WEB" : t;
        c.label = [NSString stringWithFormat:@"%@ (Веб)", fb.label.length > 0 ? fb.label : t];
        c.mode = @"web";
        c.url = fb.url;
        c.referer = fb.referer;
        [cands addObject:c];
    }

    if (cands.count == 0) {
        src.candidates = @[];
        src.autoSelectedCandidate = nil;
        dispatch_async(dispatch_get_main_queue(), ^{
            completion(src, nil);
        });
        return;
    }

    dispatch_group_t group = dispatch_group_create();
    for (MVSourceCandidate *cand in cands) {
        dispatch_group_enter(group);
        NSTimeInterval t0 = [[NSDate date] timeIntervalSince1970];
        NSMutableDictionary<NSString *, NSString *> *hdrs = [NSMutableDictionary dictionary];
        if (cand.referer.length > 0) hdrs[@"Referer"] = cand.referer;
        if ([cand.mode isEqualToString:@"mp4"]) {
            hdrs[@"Range"] = @"bytes=0-1023";
        } else {
            hdrs[@"Accept"] = @"*/*";
        }
        [[MVNetwork shared] GET:cand.url headers:hdrs timeout:4.5 completion:^(NSData *data, NSHTTPURLResponse *resp, NSError *error) {
            NSInteger ms = (NSInteger)llround(([[NSDate date] timeIntervalSince1970] - t0) * 1000.0);
            cand.latencyMs = MAX(10, ms);
            BOOL ok = NO;
            if (!error && resp && resp.statusCode >= 200 && resp.statusCode < 400 && data.length > 0) {
                if ([cand.mode isEqualToString:@"hls"]) {
                    NSString *txt = [[NSString alloc] initWithData:data encoding:NSUTF8StringEncoding] ?: @"";
                    ok = ([txt rangeOfString:@"#EXTM3U"].location != NSNotFound);
                } else {
                    ok = YES;
                }
            }
            cand.healthy = ok;
            MVLog(@"AutoProbe [%@]: %@ (HTTP %ld · %ld мс)",
                  cand.sourceId, ok ? @"OK" : @"FAIL", (long)(resp ? resp.statusCode : 0), (long)cand.latencyMs);
            dispatch_group_leave(group);
        }];
    }

    dispatch_group_notify(group, dispatch_get_global_queue(DISPATCH_QUEUE_PRIORITY_DEFAULT, 0), ^{
        MVSourceCandidate *best = nil;
        for (MVSourceCandidate *c in cands) {
            if (c.healthy) {
                best = c;
                break;
            }
        }
        if (!best) best = cands.firstObject;

        src.candidates = [cands copy];
        src.autoSelectedCandidate = best;
        [self registerAllAudioMetaForSources:src];

        @synchronized(self.sourcesCache) {
            self.sourcesCache[kpId] = @{
                @"at": @([[NSDate date] timeIntervalSince1970]),
                @"sources": src
            };
        }
        MVLog(@"SourcesService: AutoSelected [%@] (%@ · %ld мс) for kpId=%@",
              best.sourceId ?: @"-", best.healthy ? @"OK" : @"fallback", (long)best.latencyMs, kpId);
        dispatch_async(dispatch_get_main_queue(), ^{
            completion(src, nil);
        });
    });
}

- (void)fetchNativeProvidersForTurbo:(NSArray<MVFallbackLink *> *)turboItems
                             collaps:(NSArray<MVFallbackLink *> *)collapsItems
                           fallbacks:(NSMutableArray<MVFallbackLink *> *)fallbacks
                              origin:(NSString *)usedOrigin
                                kpId:(NSString *)kpId
                          completion:(void (^)(MVSources *, NSError *))completion {
    dispatch_group_t group = dispatch_group_create();
    __block MVSources *turboParsed = nil;
    __block MVSources *collapsParsed = nil;

    NSDictionary *headers = @{
        @"Accept": @"text/html,*/*",
        @"Referer": [usedOrigin stringByAppendingString:@"/"]
    };

    if (turboItems.count > 0) {
        dispatch_group_enter(group);
        MVFallbackLink *tb = turboItems.firstObject;
        [[MVNetwork shared] GET:tb.url headers:headers timeout:8.5 completion:^(NSData *data, NSHTTPURLResponse *resp, NSError *error) {
            if (!error && resp && resp.statusCode < 400 && data.length > 0) {
                NSString *html = [[NSString alloc] initWithData:data encoding:NSUTF8StringEncoding];
                if (!html) html = [[NSString alloc] initWithData:data encoding:NSISOLatin1StringEncoding];
                turboParsed = [MVTurboParser parseHTML:html ?: @""];
            } else {
                MVLog(@"SourcesService: Turbo fetch failed status=%ld err=%@",
                      (long)(resp ? resp.statusCode : 0), error.localizedDescription ?: @"-");
            }
            dispatch_group_leave(group);
        }];
    }

    if (collapsItems.count > 0) {
        dispatch_group_enter(group);
        MVFallbackLink *col = collapsItems.firstObject;
        [[MVNetwork shared] GET:col.url headers:headers timeout:8.0 completion:^(NSData *data, NSHTTPURLResponse *resp, NSError *error) {
            if (!error && resp && resp.statusCode < 400 && data.length > 0) {
                NSString *html = [[NSString alloc] initWithData:data encoding:NSUTF8StringEncoding];
                if (!html) html = [[NSString alloc] initWithData:data encoding:NSISOLatin1StringEncoding];
                collapsParsed = [MVCollapsParser parseHTML:html ?: @""];
            } else {
                MVLog(@"SourcesService: Collaps fetch failed status=%ld err=%@",
                      (long)(resp ? resp.statusCode : 0), error.localizedDescription ?: @"-");
            }
            dispatch_group_leave(group);
        }];
    }

    dispatch_group_notify(group, dispatch_get_global_queue(DISPATCH_QUEUE_PRIORITY_DEFAULT, 0), ^{
        MVSources *chosen = turboParsed ?: collapsParsed;
        if (!chosen) {
            chosen = [[MVSources alloc] init];
            chosen.kind = @"none";
        }
        chosen.kpId = kpId;
        chosen.fallbacks = [fallbacks copy];
        if (turboParsed && collapsParsed && [collapsParsed.kind isEqualToString:@"movie"]) {
            chosen.collapsMovieRawHls = collapsParsed.movieRawHls;
        }
        if (turboParsed) {
            chosen.providerName = @"Turbo";
        } else if (collapsParsed) {
            chosen.providerName = @"Collaps";
        }
        [self probeCandidatesAndFinishSources:chosen kpId:kpId completion:completion];
    });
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
            webCol.label = @"Collaps";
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
        [self fetchNativeProvidersForTurbo:turboItems
                                   collaps:collapsItems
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
