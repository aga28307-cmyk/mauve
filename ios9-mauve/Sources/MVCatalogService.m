#import "MVCatalogService.h"
#import "MVNetwork.h"
#import "MVLog.h"

static NSInteger MVSafeInteger(id obj) {
    if ([obj isKindOfClass:[NSNumber class]]) return [(NSNumber *)obj integerValue];
    if ([obj isKindOfClass:[NSString class]]) return [(NSString *)obj integerValue];
    return 0;
}

static double MVSafeDouble(id obj) {
    if ([obj isKindOfClass:[NSNumber class]]) return [(NSNumber *)obj doubleValue];
    if ([obj isKindOfClass:[NSString class]]) return [(NSString *)obj doubleValue];
    return 0.0;
}

static const NSTimeInterval kMVSearchCacheTTL = 5.0 * 60.0;

@interface MVCatalogService ()
@property (nonatomic, strong) NSArray<MVMovie *> *curated;
@property (nonatomic, strong) NSMutableDictionary<NSString *, NSDictionary *> *searchCache;
@property (nonatomic, strong) NSMutableDictionary<NSString *, NSString *> *synopsisCache;
@end

@implementation MVCatalogService

+ (instancetype)shared {
    static MVCatalogService *instance = nil;
    static dispatch_once_t onceToken;
    dispatch_once(&onceToken, ^{
        instance = [[MVCatalogService alloc] init];
    });
    return instance;
}

- (instancetype)init {
    self = [super init];
    if (self) {
        _searchCache = [NSMutableDictionary dictionary];
        _synopsisCache = [NSMutableDictionary dictionary];
        [self loadCuratedCatalog];
    }
    return self;
}

- (void)loadCuratedCatalog {
    NSString *path = [[NSBundle mainBundle] pathForResource:@"catalog" ofType:@"json"];
    if (!path) {
        MVLog(@"CatalogService: catalog.json not found in bundle");
        self.curated = @[];
        return;
    }
    NSData *data = [NSData dataWithContentsOfFile:path];
    if (!data) {
        self.curated = @[];
        return;
    }
    NSError *err = nil;
    id json = [NSJSONSerialization JSONObjectWithData:data options:0 error:&err];
    if (err || ![json isKindOfClass:[NSArray class]]) {
        MVLog(@"CatalogService: failed parsing catalog.json: %@", err.localizedDescription);
        self.curated = @[];
        return;
    }
    NSMutableArray<MVMovie *> *list = [NSMutableArray array];
    for (id item in (NSArray *)json) {
        if ([item isKindOfClass:[NSDictionary class]]) {
            [list addObject:[[MVMovie alloc] initWithDictionary:item]];
        }
    }
    self.curated = list;
}

- (NSArray<MVMovie *> *)curatedMovies {
    return self.curated ?: @[];
}

- (MVMovie *)findCuratedByKpId:(NSString *)kpId {
    if (kpId.length == 0) return nil;
    for (MVMovie *m in self.curated) {
        if ([m.kpId isEqualToString:kpId]) return m;
    }
    return nil;
}

#pragma mark - Helpers

- (NSString *)urlEncode:(NSString *)str {
    NSMutableCharacterSet *allowed = [[NSCharacterSet URLQueryAllowedCharacterSet] mutableCopy];
    [allowed removeCharactersInString:@"!*'();:@&=+$,/?%#[]"];
    return [str stringByAddingPercentEncodingWithAllowedCharacters:allowed] ?: @"";
}

- (NSString *)normalizePosterURL:(NSString *)raw kpId:(NSString *)kpId {
    NSString *s = [raw stringByTrimmingCharactersInSet:[NSCharacterSet whitespaceAndNewlineCharacterSet]];
    if (s.length > 0) {
        if ([s hasPrefix:@"//"]) s = [@"https:" stringByAppendingString:s];
        else if (![s hasPrefix:@"http"]) s = [@"https://" stringByAppendingString:s];
        if (![s hasSuffix:@"/300x450"] && ![s hasSuffix:@"/600x900"] && ![s hasSuffix:@".jpg"]) {
            s = [s stringByAppendingString:@"/300x450"];
        }
        return s;
    }
    return [NSString stringWithFormat:@"https://st.kp.yandex.net/images/film_big/%@.jpg", kpId ?: @""];
}

- (NSString *)replaceRegex:(NSString *)pattern inString:(NSString *)str with:(NSString *)rep {
    NSRegularExpression *re = [NSRegularExpression regularExpressionWithPattern:pattern
                                                                        options:NSRegularExpressionCaseInsensitive
                                                                          error:nil];
    return [re stringByReplacingMatchesInString:str options:0 range:NSMakeRange(0, str.length) withTemplate:rep];
}

- (NSString *)swapLatinToRussianLayout:(NSString *)raw {
    if (raw.length < 2) return nil;
    static NSDictionary<NSString *, NSString *> *enToRu = nil;
    static dispatch_once_t onceToken;
    dispatch_once(&onceToken, ^{
        enToRu = @{
            @"q": @"й", @"w": @"ц", @"e": @"у", @"r": @"к", @"t": @"е", @"y": @"н",
            @"u": @"г", @"i": @"ш", @"o": @"щ", @"p": @"з", @"[": @"х", @"]": @"ъ",
            @"a": @"ф", @"s": @"ы", @"d": @"в", @"f": @"а", @"g": @"п", @"h": @"р",
            @"j": @"о", @"k": @"л", @"l": @"д", @";": @"ж", @"'": @"э", @"z": @"я",
            @"x": @"ч", @"c": @"с", @"v": @"м", @"b": @"и", @"n": @"т", @"m": @"ь",
            @",": @"б", @".": @"ю", @"`": @"ё"
        };
    });
    NSString *lower = [raw lowercaseString];
    BOOL hasLatin = NO;
    BOOL hasCyrillic = NO;
    NSMutableString *out = [NSMutableString stringWithCapacity:lower.length];
    for (NSUInteger i = 0; i < lower.length; i++) {
        unichar ch = [lower characterAtIndex:i];
        if (ch >= 0x0410 && ch <= 0x044F) hasCyrillic = YES;
        if (ch >= 'a' && ch <= 'z') hasLatin = YES;
        NSString *key = [NSString stringWithCharacters:&ch length:1];
        [out appendString:(enToRu[key] ?: key)];
    }
    if (!hasLatin || hasCyrillic) return nil;
    return out;
}

- (NSArray<NSString *> *)buildSearchVariants:(NSString *)raw {
    NSMutableOrderedSet<NSString *> *set = [NSMutableOrderedSet orderedSet];
    NSString *primary = raw ?: @"";
    primary = [self replaceRegex:@"\\s*[-–—|•]\\s*(?:фильм|сериал|аниме|мультфильм|сезон.*|смотреть.*)$" inString:primary with:@""];
    primary = [self replaceRegex:@"\\s+[★⭐]?\\s*\\d[.,]\\d\\s*$" inString:primary with:@""];
    primary = [self replaceRegex:@"\\s*[\\[(]?(19\\d{2}|20\\d{2})[\\])]?\\s*$" inString:primary with:@""];
    primary = [self replaceRegex:@"[\"'«»]" inString:primary with:@""];
    primary = [self replaceRegex:@"\\s+" inString:primary with:@" "];
    primary = [primary stringByTrimmingCharactersInSet:[NSCharacterSet whitespaceAndNewlineCharacterSet]];
    // If mistyped Russian on Latin keyboard (e.g. "bynthcntkkfh"), try Cyrillic layout too (#7)
    NSString *swapped = [self swapLatinToRussianLayout:primary];
    if (primary.length >= 2) [set addObject:primary];
    if (swapped.length >= 2 && ![swapped isEqualToString:[primary lowercaseString]]) {
        [set addObject:swapped];
    }

    NSString *noParens = [self replaceRegex:@"\\([^)]*\\)" inString:primary with:@" "];
    noParens = [[self replaceRegex:@"\\s+" inString:noParens with:@" "] stringByTrimmingCharactersInSet:[NSCharacterSet whitespaceAndNewlineCharacterSet]];
    if (noParens.length >= 2) [set addObject:noParens];

    NSRegularExpression *dashRe = [NSRegularExpression regularExpressionWithPattern:@"\\s+[-–—/]\\s+" options:0 error:nil];
    NSTextCheckingResult *dm = [dashRe firstMatchInString:noParens options:0 range:NSMakeRange(0, noParens.length)];
    NSString *beforeDash = dm ? [[noParens substringToIndex:dm.range.location] stringByTrimmingCharactersInSet:[NSCharacterSet whitespaceAndNewlineCharacterSet]] : noParens;
    if (beforeDash.length >= 2) [set addObject:beforeDash];

    NSRange colonRange = [beforeDash rangeOfString:@":"];
    if (colonRange.location != NSNotFound) {
        NSString *beforeColon = [[beforeDash substringToIndex:colonRange.location] stringByTrimmingCharactersInSet:[NSCharacterSet whitespaceAndNewlineCharacterSet]];
        if (beforeColon.length >= 3) [set addObject:beforeColon];
    }
    return [set array];
}

#pragma mark - Kinopoisk Suggest V2 + Wikidata Fallback

- (MVMovie *)parseSuggestV2Node:(id)obj {
    if (![obj isKindOfClass:[NSDictionary class]]) return nil;
    NSDictionary *node = (NSDictionary *)obj;
    NSString *typeName = [node[@"__typename"] isKindOfClass:[NSString class]] ? node[@"__typename"] : @"";
    if ([typeName rangeOfString:@"Person|Cinema|MovieList" options:(NSRegularExpressionSearch | NSCaseInsensitiveSearch)].location != NSNotFound) {
        return nil;
    }
    NSString *kpId = [[node[@"id"] description] stringByTrimmingCharactersInSet:[NSCharacterSet whitespaceAndNewlineCharacterSet]];
    if (kpId.length == 0 || [kpId rangeOfString:@"^\\d+$" options:NSRegularExpressionSearch].location == NSNotFound) {
        return nil;
    }

    NSDictionary *titleObj = [node[@"title"] isKindOfClass:[NSDictionary class]] ? node[@"title"] : nil;
    NSString *ru = [titleObj[@"russian"] isKindOfClass:[NSString class]] ? [titleObj[@"russian"] stringByTrimmingCharactersInSet:[NSCharacterSet whitespaceAndNewlineCharacterSet]] : @"";
    NSString *orig = [titleObj[@"original"] isKindOfClass:[NSString class]] ? [titleObj[@"original"] stringByTrimmingCharactersInSet:[NSCharacterSet whitespaceAndNewlineCharacterSet]] : @"";
    NSString *title = ru.length > 0 ? ru : orig;
    if (title.length == 0) return nil;

    BOOL isSeries = ([typeName rangeOfString:@"Series" options:NSCaseInsensitiveSearch].location != NSNotFound) ||
                    [node[@"releaseYears"] isKindOfClass:[NSArray class]];

    NSInteger year = MVSafeInteger(node[@"productionYear"]);
    if (year == 0 && [node[@"releaseYears"] isKindOfClass:[NSArray class]]) {
        NSArray *ry = node[@"releaseYears"];
        if (ry.count > 0 && [ry[0] isKindOfClass:[NSDictionary class]]) {
            year = MVSafeInteger(ry[0][@"start"]);
        }
    }

    double rating = 0.0;
    NSDictionary *rObj = [node[@"rating"] isKindOfClass:[NSDictionary class]] ? node[@"rating"] : nil;
    NSDictionary *kpR = [rObj[@"kinopoisk"] isKindOfClass:[NSDictionary class]] ? rObj[@"kinopoisk"] : nil;
    double rawRating = MVSafeDouble(kpR[@"value"]);
    if (rawRating > 0.0) {
        rating = round(rawRating * 10.0) / 10.0;
    }

    NSString *rawAvatar = @"";
    NSDictionary *gallery = [node[@"gallery"] isKindOfClass:[NSDictionary class]] ? node[@"gallery"] : nil;
    NSDictionary *posters = [gallery[@"posters"] isKindOfClass:[NSDictionary class]] ? gallery[@"posters"] : nil;
    NSDictionary *kpVert = [posters[@"kpVertical"] isKindOfClass:[NSDictionary class]] ? posters[@"kpVertical"] : nil;
    NSDictionary *hdVert = [posters[@"hdVertical"] isKindOfClass:[NSDictionary class]] ? posters[@"hdVertical"] : nil;
    if ([kpVert[@"avatarsUrl"] isKindOfClass:[NSString class]]) rawAvatar = kpVert[@"avatarsUrl"];
    else if ([hdVert[@"avatarsUrl"] isKindOfClass:[NSString class]]) rawAvatar = hdVert[@"avatarsUrl"];

    MVMovie *m = [[MVMovie alloc] init];
    m.kpId = kpId;
    m.title = title;
    m.originalTitle = (orig.length > 0 && ![orig isEqualToString:title]) ? orig : @"";
    m.year = year;
    m.ratingKp = rating;
    m.mediaType = isSeries ? @"SERIES" : @"FILM";
    m.posterUrl = [self normalizePosterURL:rawAvatar kpId:kpId];
    return m;
}

- (void)searchKinopoiskV2:(NSString *)variant completion:(void (^)(NSArray<MVMovie *> *items, NSError *error))completion {
    NSString *url = [NSString stringWithFormat:@"https://www.kinopoisk.ru/api/suggest/v2/?query=%@&type=ALL", [self urlEncode:variant]];
    NSDictionary *headers = @{
        @"Accept": @"application/json, text/plain, */*",
        @"Referer": @"https://www.kinopoisk.ru/",
        @"X-Requested-With": @"XMLHttpRequest"
    };
    [[MVNetwork shared] GET:url headers:headers timeout:8.0 completion:^(NSData *data, NSHTTPURLResponse *resp, NSError *error) {
        if (error || !resp || resp.statusCode >= 400 || data.length == 0) {
            completion(@[], error);
            return;
        }
        id json = [NSJSONSerialization JSONObjectWithData:data options:0 error:nil];
        NSDictionary *suggest = [json isKindOfClass:[NSDictionary class]] && [json[@"suggest"] isKindOfClass:[NSDictionary class]] ? json[@"suggest"] : nil;
        NSDictionary *top = [suggest[@"top"] isKindOfClass:[NSDictionary class]] ? suggest[@"top"] : nil;
        if (!top) {
            completion(@[], nil);
            return;
        }

        NSMutableSet<NSString *> *seen = [NSMutableSet set];
        NSMutableArray<MVMovie *> *out = [NSMutableArray array];
        void (^push)(id) = ^(id node) {
            MVMovie *m = [self parseSuggestV2Node:node];
            if (m && ![seen containsObject:m.kpId]) {
                [seen addObject:m.kpId];
                [out addObject:m];
            }
        };

        NSDictionary *topResult = [top[@"topResult"] isKindOfClass:[NSDictionary class]] ? top[@"topResult"] : nil;
        push(topResult[@"global"]);
        NSArray *movies = [top[@"movies"] isKindOfClass:[NSArray class]] ? top[@"movies"] : nil;
        for (id item in movies) {
            if ([item isKindOfClass:[NSDictionary class]]) {
                push(item[@"movie"]);
            }
        }
        completion(out, nil);
    }];
}

- (void)searchWikidata:(NSString *)variant completion:(void (^)(NSArray<MVMovie *> *items, NSError *error))completion {
    NSString *sUrl = [NSString stringWithFormat:@"https://www.wikidata.org/w/api.php?action=wbsearchentities&search=%@&language=ru&uselang=ru&format=json&limit=5", [self urlEncode:variant]];
    NSDictionary *headers = @{ @"User-Agent": @"MauveIOS/1.0" };
    [[MVNetwork shared] GET:sUrl headers:headers timeout:7.0 completion:^(NSData *data, NSHTTPURLResponse *resp, NSError *error) {
        if (error || !resp || resp.statusCode >= 400 || data.length == 0) {
            completion(@[], error);
            return;
        }
        id sj = [NSJSONSerialization JSONObjectWithData:data options:0 error:nil];
        NSArray *searchArr = ([sj isKindOfClass:[NSDictionary class]] && [sj[@"search"] isKindOfClass:[NSArray class]]) ? sj[@"search"] : nil;
        NSMutableArray<NSString *> *ids = [NSMutableArray array];
        for (id x in searchArr) {
            if ([x isKindOfClass:[NSDictionary class]] && [x[@"id"] isKindOfClass:[NSString class]]) {
                [ids addObject:x[@"id"]];
            }
        }
        if (ids.count == 0) {
            completion(@[], nil);
            return;
        }

        NSString *idsParam = [self urlEncode:[ids componentsJoinedByString:@"|"]];
        NSString *eUrl = [NSString stringWithFormat:@"https://www.wikidata.org/w/api.php?action=wbgetentities&ids=%@&props=claims|labels|descriptions&languages=ru|en&format=json", idsParam];
        [[MVNetwork shared] GET:eUrl headers:headers timeout:7.0 completion:^(NSData *eData, NSHTTPURLResponse *eResp, NSError *eErr) {
            if (eErr || !eResp || eResp.statusCode >= 400 || eData.length == 0) {
                completion(@[], eErr);
                return;
            }
            id ej = [NSJSONSerialization JSONObjectWithData:eData options:0 error:nil];
            NSDictionary *entities = ([ej isKindOfClass:[NSDictionary class]] && [ej[@"entities"] isKindOfClass:[NSDictionary class]]) ? ej[@"entities"] : nil;
            NSMutableArray<MVMovie *> *out = [NSMutableArray array];
            NSMutableSet<NSString *> *seen = [NSMutableSet set];

            for (NSString *qid in ids) {
                NSDictionary *ent = [entities[qid] isKindOfClass:[NSDictionary class]] ? entities[qid] : nil;
                NSDictionary *claims = [ent[@"claims"] isKindOfClass:[NSDictionary class]] ? ent[@"claims"] : nil;
                NSArray *p2603 = [claims[@"P2603"] isKindOfClass:[NSArray class]] ? claims[@"P2603"] : nil;
                NSDictionary *snak = (p2603.count > 0 && [p2603[0] isKindOfClass:[NSDictionary class]]) ? p2603[0][@"mainsnak"] : nil;
                NSDictionary *dv = [snak isKindOfClass:[NSDictionary class]] ? snak[@"datavalue"] : nil;
                NSString *kpId = ([dv isKindOfClass:[NSDictionary class]] && [dv[@"value"] isKindOfClass:[NSString class]]) ? dv[@"value"] : @"";
                if (kpId.length == 0 || [kpId rangeOfString:@"^\\d+$" options:NSRegularExpressionSearch].location == NSNotFound || [seen containsObject:kpId]) {
                    continue;
                }
                [seen addObject:kpId];

                NSDictionary *labels = [ent[@"labels"] isKindOfClass:[NSDictionary class]] ? ent[@"labels"] : nil;
                NSString *ru = ([labels[@"ru"] isKindOfClass:[NSDictionary class]] && [labels[@"ru"][@"value"] isKindOfClass:[NSString class]]) ? labels[@"ru"][@"value"] : @"";
                NSString *en = ([labels[@"en"] isKindOfClass:[NSDictionary class]] && [labels[@"en"][@"value"] isKindOfClass:[NSString class]]) ? labels[@"en"][@"value"] : @"";
                NSString *title = ru.length > 0 ? ru : en;
                if (title.length == 0) continue;

                NSDictionary *descs = [ent[@"descriptions"] isKindOfClass:[NSDictionary class]] ? ent[@"descriptions"] : nil;
                NSString *descRu = ([descs[@"ru"] isKindOfClass:[NSDictionary class]] && [descs[@"ru"][@"value"] isKindOfClass:[NSString class]]) ? descs[@"ru"][@"value"] : @"";
                NSString *descEn = ([descs[@"en"] isKindOfClass:[NSDictionary class]] && [descs[@"en"][@"value"] isKindOfClass:[NSString class]]) ? descs[@"en"][@"value"] : @"";
                NSString *desc = [NSString stringWithFormat:@"%@ %@", descRu, descEn];
                BOOL isSeries = [desc rangeOfString:@"сериал|television series|tv series|miniseries" options:(NSRegularExpressionSearch | NSCaseInsensitiveSearch)].location != NSNotFound;

                NSInteger year = 0;
                NSRegularExpression *yrRe = [NSRegularExpression regularExpressionWithPattern:@"\\b(19\\d{2}|20\\d{2})\\b" options:0 error:nil];
                NSTextCheckingResult *ym = [yrRe firstMatchInString:desc options:0 range:NSMakeRange(0, desc.length)];
                if (ym) year = [[desc substringWithRange:ym.range] integerValue];

                MVMovie *m = [[MVMovie alloc] init];
                m.kpId = kpId;
                m.title = title;
                m.originalTitle = (en.length > 0 && ![en isEqualToString:title]) ? en : @"";
                m.year = year;
                m.mediaType = isSeries ? @"SERIES" : @"FILM";
                m.posterUrl = [self normalizePosterURL:@"" kpId:kpId];
                [out addObject:m];
            }
            completion(out, nil);
        }];
    }];
}

- (void)runVariants:(NSArray<NSString *> *)variants index:(NSUInteger)idx cacheKey:(NSString *)cacheKey lastErr:(NSError *)lastErr completion:(void (^)(NSArray<MVMovie *> *, NSError *))completion {
    if (idx >= variants.count) {
        @synchronized(self.searchCache) {
            self.searchCache[cacheKey] = @{ @"at": @([[NSDate date] timeIntervalSince1970]), @"items": @[] };
        }
        if (completion) {
            dispatch_async(dispatch_get_main_queue(), ^{
                completion(@[], lastErr);
            });
        }
        return;
    }

    NSString *variant = variants[idx];
    [self searchKinopoiskV2:variant completion:^(NSArray<MVMovie *> *items, NSError *kpErr) {
        if (items.count > 0) {
            @synchronized(self.searchCache) {
                self.searchCache[cacheKey] = @{ @"at": @([[NSDate date] timeIntervalSince1970]), @"items": items };
            }
            if (completion) {
                dispatch_async(dispatch_get_main_queue(), ^{
                    completion(items, nil);
                });
            }
            return;
        }
        [self searchWikidata:variant completion:^(NSArray<MVMovie *> *wdItems, NSError *wdErr) {
            if (wdItems.count > 0) {
                @synchronized(self.searchCache) {
                    self.searchCache[cacheKey] = @{ @"at": @([[NSDate date] timeIntervalSince1970]), @"items": wdItems };
                }
                if (completion) {
                    dispatch_async(dispatch_get_main_queue(), ^{
                        completion(wdItems, nil);
                    });
                }
                return;
            }
            [self runVariants:variants index:idx + 1 cacheKey:cacheKey lastErr:(kpErr ?: wdErr ?: lastErr) completion:completion];
        }];
    }];
}

- (void)search:(NSString *)query completion:(void (^)(NSArray<MVMovie *> *items, NSError *error))completion {
    NSString *trimmed = [(query ?: @"") stringByTrimmingCharactersInSet:[NSCharacterSet whitespaceAndNewlineCharacterSet]];
    if (trimmed.length < 2) {
        if (completion) {
            dispatch_async(dispatch_get_main_queue(), ^{
                completion(@[], nil);
            });
        }
        return;
    }

    // Direct URL e.g. kinopoisk.ru/film/258687/
    NSRegularExpression *urlRe = [NSRegularExpression regularExpressionWithPattern:@"/(film|series)/(\\d+)"
                                                                           options:NSRegularExpressionCaseInsensitive
                                                                             error:nil];
    NSTextCheckingResult *um = [urlRe firstMatchInString:trimmed options:0 range:NSMakeRange(0, trimmed.length)];
    if (um && um.numberOfRanges >= 3) {
        BOOL isSeries = [[[trimmed substringWithRange:[um rangeAtIndex:1]] lowercaseString] isEqualToString:@"series"];
        NSString *kpId = [trimmed substringWithRange:[um rangeAtIndex:2]];
        MVMovie *m = [[MVMovie alloc] init];
        m.kpId = kpId;
        m.title = [NSString stringWithFormat:@"%@ #%@", isSeries ? @"Сериал" : @"Фильм", kpId];
        m.mediaType = isSeries ? @"SERIES" : @"FILM";
        m.posterUrl = [self normalizePosterURL:@"" kpId:kpId];
        if (completion) {
            dispatch_async(dispatch_get_main_queue(), ^{
                completion(@[m], nil);
            });
        }
        return;
    }

    // Direct numeric ID
    if ([trimmed rangeOfString:@"^\\d{3,9}$" options:NSRegularExpressionSearch].location != NSNotFound) {
        MVMovie *cur = [self findCuratedByKpId:trimmed];
        if (cur) {
            if (completion) {
                dispatch_async(dispatch_get_main_queue(), ^{
                    completion(@[cur], nil);
                });
            }
            return;
        }
        MVMovie *m = [[MVMovie alloc] init];
        m.kpId = trimmed;
        m.title = [NSString stringWithFormat:@"Фильм #%@", trimmed];
        m.mediaType = @"FILM";
        m.posterUrl = [self normalizePosterURL:@"" kpId:trimmed];
        if (completion) {
            dispatch_async(dispatch_get_main_queue(), ^{
                completion(@[m], nil);
            });
        }
        return;
    }

    NSString *cacheKey = [trimmed lowercaseString];
    @synchronized(self.searchCache) {
        NSDictionary *entry = self.searchCache[cacheKey];
        if (entry) {
            NSTimeInterval age = [[NSDate date] timeIntervalSince1970] - MVSafeDouble(entry[@"at"]);
            if (age < kMVSearchCacheTTL) {
                NSArray<MVMovie *> *cached = entry[@"items"];
                if (completion) {
                    dispatch_async(dispatch_get_main_queue(), ^{
                        completion(cached, nil);
                    });
                }
                return;
            }
        }
    }

    NSArray<NSString *> *variants = [self buildSearchVariants:trimmed];
    [self runVariants:variants index:0 cacheKey:cacheKey lastErr:nil completion:completion];
}

#pragma mark - Wikipedia Synopsis

- (void)tryWikiCandidates:(NSArray<NSString *> *)candidates index:(NSUInteger)idx kpId:(NSString *)kpId completion:(void (^)(NSString *))completion {
    if (idx >= candidates.count) {
        if (completion) {
            dispatch_async(dispatch_get_main_queue(), ^{
                completion(@"");
            });
        }
        return;
    }
    NSString *q = [candidates[idx] stringByReplacingOccurrencesOfString:@" " withString:@"_"];
    NSString *url = [NSString stringWithFormat:@"https://ru.wikipedia.org/api/rest_v1/page/summary/%@", [self urlEncode:q]];
    NSDictionary *headers = @{
        @"User-Agent": @"MauveIOS/1.0",
        @"Accept": @"application/json"
    };
    [[MVNetwork shared] GET:url headers:headers timeout:5.0 completion:^(NSData *data, NSHTTPURLResponse *resp, NSError *error) {
        if (!error && resp && resp.statusCode == 200 && data.length > 0) {
            id j = [NSJSONSerialization JSONObjectWithData:data options:0 error:nil];
            if ([j isKindOfClass:[NSDictionary class]]) {
                NSString *type = [j[@"type"] isKindOfClass:[NSString class]] ? j[@"type"] : @"";
                NSString *ext = [j[@"extract"] isKindOfClass:[NSString class]]
                    ? [j[@"extract"] stringByTrimmingCharactersInSet:[NSCharacterSet whitespaceAndNewlineCharacterSet]]
                    : @"";
                if (![type isEqualToString:@"disambiguation"] && ext.length >= 45) {
                    @synchronized(self.synopsisCache) {
                        self.synopsisCache[kpId] = ext;
                    }
                    if (completion) {
                        dispatch_async(dispatch_get_main_queue(), ^{
                            completion(ext);
                        });
                    }
                    return;
                }
            }
        }
        [self tryWikiCandidates:candidates index:idx + 1 kpId:kpId completion:completion];
    }];
}

- (void)synopsisForMovie:(MVMovie *)movie completion:(void (^)(NSString *synopsis))completion {
    if (!movie || movie.kpId.length == 0 || movie.title.length == 0) {
        if (completion) {
            dispatch_async(dispatch_get_main_queue(), ^{
                completion(@"");
            });
        }
        return;
    }
    @synchronized(self.synopsisCache) {
        NSString *cached = self.synopsisCache[movie.kpId];
        if (cached.length > 0) {
            if (completion) {
                dispatch_async(dispatch_get_main_queue(), ^{
                    completion(cached);
                });
            }
            return;
        }
    }

    NSMutableArray<NSString *> *cands = [NSMutableArray array];
    if (movie.year > 0) {
        [cands addObject:[NSString stringWithFormat:@"%@ (фильм, %ld)", movie.title, (long)movie.year]];
    }
    [cands addObject:[NSString stringWithFormat:@"%@ (фильм)", movie.title]];
    [cands addObject:[NSString stringWithFormat:@"%@ (телесериал)", movie.title]];
    [cands addObject:movie.title];

    [self tryWikiCandidates:cands index:0 kpId:movie.kpId completion:completion];
}

@end
