#import "MVStore.h"

static NSString *const kMVKeyFavorites = @"mauve.favorites";
static NSString *const kMVKeyProgress = @"mauve.progress";
static NSString *const kMVKeyMeta = @"mauve.meta";
static NSString *const kMVKeyQuality = @"mauve.quality";
static NSString *const kMVKeyAudioIndex = @"mauve.audioIndex";

static const NSUInteger kMVMaxProgressItems = 60;
static const NSUInteger kMVMaxMetaItems = 120;

@implementation MVStore

+ (instancetype)shared {
    static MVStore *instance = nil;
    static dispatch_once_t onceToken;
    dispatch_once(&onceToken, ^{
        instance = [[MVStore alloc] init];
    });
    return instance;
}

- (NSMutableDictionary *)loadDictForKey:(NSString *)key {
    id obj = [[NSUserDefaults standardUserDefaults] dictionaryForKey:key];
    if ([obj isKindOfClass:[NSDictionary class]]) {
        return [(NSDictionary *)obj mutableCopy];
    }
    return [NSMutableDictionary dictionary];
}

- (void)saveDict:(NSDictionary *)dict forKey:(NSString *)key {
    NSUserDefaults *ud = [NSUserDefaults standardUserDefaults];
    [ud setObject:dict forKey:key];
    [ud synchronize];
}

static double MVStoreDouble(id obj) {
    if ([obj isKindOfClass:[NSNumber class]]) return [(NSNumber *)obj doubleValue];
    if ([obj isKindOfClass:[NSString class]]) return [(NSString *)obj doubleValue];
    return 0.0;
}

- (NSMutableDictionary *)trimDict:(NSMutableDictionary *)dict maxItems:(NSUInteger)maxItems {
    if (dict.count <= maxItems) return dict;
    NSArray *sortedKeys = [dict keysSortedByValueUsingComparator:^NSComparisonResult(id obj1, id obj2) {
        double a = [obj1 isKindOfClass:[NSDictionary class]] ? MVStoreDouble(obj1[@"at"]) : 0.0;
        double b = [obj2 isKindOfClass:[NSDictionary class]] ? MVStoreDouble(obj2[@"at"]) : 0.0;
        if (a > b) return NSOrderedAscending;
        if (a < b) return NSOrderedDescending;
        return NSOrderedSame;
    }];
    NSMutableDictionary *trimmed = [NSMutableDictionary dictionaryWithCapacity:maxItems];
    NSUInteger limit = MIN(maxItems, sortedKeys.count);
    for (NSUInteger i = 0; i < limit; i++) {
        id k = sortedKeys[i];
        trimmed[k] = dict[k];
    }
    return trimmed;
}

#pragma mark - Favorites

- (BOOL)isFavorite:(NSString *)kpId {
    if (kpId.length == 0) return NO;
    @synchronized(self) {
        NSDictionary *favs = [self loadDictForKey:kMVKeyFavorites];
        return favs[kpId] != nil;
    }
}

- (BOOL)toggleFavorite:(MVMovie *)movie {
    if (!movie || movie.kpId.length == 0) return NO;
    @synchronized(self) {
        NSMutableDictionary *favs = [self loadDictForKey:kMVKeyFavorites];
        BOOL nowFav = NO;
        if (favs[movie.kpId]) {
            [favs removeObjectForKey:movie.kpId];
            nowFav = NO;
        } else {
            MVMovie *copy = [[MVMovie alloc] initWithDictionary:[movie toDictionary]];
            copy.savedAt = [[NSDate date] timeIntervalSince1970] * 1000.0;
            favs[movie.kpId] = [copy toDictionary];
            nowFav = YES;
        }
        [self saveDict:favs forKey:kMVKeyFavorites];
        return nowFav;
    }
}

- (NSArray<MVMovie *> *)favoritesList {
    @synchronized(self) {
        NSDictionary *favs = [self loadDictForKey:kMVKeyFavorites];
        NSMutableArray<MVMovie *> *arr = [NSMutableArray arrayWithCapacity:favs.count];
        for (id key in favs) {
            id val = favs[key];
            if ([val isKindOfClass:[NSDictionary class]]) {
                [arr addObject:[[MVMovie alloc] initWithDictionary:val]];
            }
        }
        [arr sortUsingComparator:^NSComparisonResult(MVMovie *a, MVMovie *b) {
            if (a.savedAt > b.savedAt) return NSOrderedAscending;
            if (a.savedAt < b.savedAt) return NSOrderedDescending;
            return NSOrderedSame;
        }];
        return arr;
    }
}

#pragma mark - Progress

- (NSString *)progressKeyForKpId:(NSString *)kpId season:(NSInteger)season episode:(NSString *)episode {
    return [NSString stringWithFormat:@"%@|%ld|%@",
            kpId ?: @"",
            (long)season,
            episode.length > 0 ? episode : @"0"];
}

- (MVProgress *)progressForKpId:(NSString *)kpId season:(NSInteger)season episode:(NSString *)episode {
    if (kpId.length == 0) return nil;
    @synchronized(self) {
        NSDictionary *map = [self loadDictForKey:kMVKeyProgress];
        NSString *k = [self progressKeyForKpId:kpId season:season episode:episode];
        id val = map[k];
        if ([val isKindOfClass:[NSDictionary class]]) {
            return [[MVProgress alloc] initWithDictionary:val];
        }
        return nil;
    }
}

- (void)saveProgress:(MVProgress *)progress {
    if (!progress || progress.kpId.length == 0) return;
    @synchronized(self) {
        NSMutableDictionary *map = [self loadDictForKey:kMVKeyProgress];
        progress.updatedAt = [[NSDate date] timeIntervalSince1970] * 1000.0;
        if (progress.duration > 0 && (progress.position / progress.duration) > 0.90) {
            progress.watched = YES;
        }
        map[[progress storageKey]] = [progress toDictionary];
        map = [self trimDict:map maxItems:kMVMaxProgressItems];
        [self saveDict:map forKey:kMVKeyProgress];
    }
}

- (NSArray<MVProgress *> *)continueWatchingList {
    @synchronized(self) {
        NSDictionary *map = [self loadDictForKey:kMVKeyProgress];
        NSMutableDictionary<NSString *, MVProgress *> *byKp = [NSMutableDictionary dictionary];
        for (NSString *k in map) {
            id val = map[k];
            if (![val isKindOfClass:[NSDictionary class]]) continue;
            MVProgress *p = [[MVProgress alloc] initWithDictionary:val];
            if (p.kpId.length == 0 || p.position < 5.0) continue;
            MVProgress *existing = byKp[p.kpId];
            if (!existing || p.updatedAt > existing.updatedAt) {
                byKp[p.kpId] = p;
            }
        }
        NSMutableArray<MVProgress *> *arr = [[byKp allValues] mutableCopy];
        [arr sortUsingComparator:^NSComparisonResult(MVProgress *a, MVProgress *b) {
            if (a.updatedAt > b.updatedAt) return NSOrderedAscending;
            if (a.updatedAt < b.updatedAt) return NSOrderedDescending;
            return NSOrderedSame;
        }];
        return arr;
    }
}

- (MVProgress *)latestSeriesProgressForKpId:(NSString *)kpId {
    if (kpId.length == 0) return nil;
    @synchronized(self) {
        NSDictionary *map = [self loadDictForKey:kMVKeyProgress];
        NSString *prefix = [kpId stringByAppendingString:@"|"];
        MVProgress *latest = nil;
        for (NSString *k in map) {
            if (![k hasPrefix:prefix]) continue;
            id val = map[k];
            if (![val isKindOfClass:[NSDictionary class]]) continue;
            MVProgress *p = [[MVProgress alloc] initWithDictionary:val];
            if (p.season <= 0) continue;
            if (!latest || p.updatedAt > latest.updatedAt) {
                latest = p;
            }
        }
        return latest;
    }
}

#pragma mark - Meta

- (void)saveMeta:(MVMovie *)movie {
    if (!movie || movie.kpId.length == 0) return;
    @synchronized(self) {
        NSMutableDictionary *stored = [self loadDictForKey:kMVKeyMeta];
        MVMovie *copy = [[MVMovie alloc] initWithDictionary:[movie toDictionary]];
        copy.savedAt = [[NSDate date] timeIntervalSince1970] * 1000.0;
        stored[movie.kpId] = [copy toDictionary];
        stored = [self trimDict:stored maxItems:kMVMaxMetaItems];
        [self saveDict:stored forKey:kMVKeyMeta];
    }
}

- (MVMovie *)metaForKpId:(NSString *)kpId {
    if (kpId.length == 0) return nil;
    @synchronized(self) {
        NSDictionary *stored = [self loadDictForKey:kMVKeyMeta];
        id val = stored[kpId];
        if ([val isKindOfClass:[NSDictionary class]]) {
            return [[MVMovie alloc] initWithDictionary:val];
        }
        NSDictionary *favs = [self loadDictForKey:kMVKeyFavorites];
        id favVal = favs[kpId];
        if ([favVal isKindOfClass:[NSDictionary class]]) {
            return [[MVMovie alloc] initWithDictionary:favVal];
        }
        return nil;
    }
}

#pragma mark - Preferences

- (NSInteger)savedQuality {
    NSInteger q = [[NSUserDefaults standardUserDefaults] integerForKey:kMVKeyQuality];
    if (q == 360 || q == 720 || q == 1080) return q;
    return 720;
}

- (void)setSavedQuality:(NSInteger)quality {
    NSUserDefaults *ud = [NSUserDefaults standardUserDefaults];
    [ud setInteger:quality forKey:kMVKeyQuality];
    [ud synchronize];
}

- (NSInteger)savedAudioIndex {
    NSInteger idx = [[NSUserDefaults standardUserDefaults] integerForKey:kMVKeyAudioIndex];
    return idx >= 0 ? idx : 0;
}

- (void)setSavedAudioIndex:(NSInteger)audioIndex {
    NSUserDefaults *ud = [NSUserDefaults standardUserDefaults];
    [ud setInteger:MAX(0, audioIndex) forKey:kMVKeyAudioIndex];
    [ud synchronize];
}

// Per-title studio voiceover memory (#78)
- (NSString *)preferredAudioNameForKpId:(NSString *)kpId {
    if (kpId.length == 0) return nil;
    @synchronized(self) {
        NSDictionary *map = [[NSUserDefaults standardUserDefaults] dictionaryForKey:@"mauve.audioByKpId"];
        id val = [map isKindOfClass:[NSDictionary class]] ? map[kpId] : nil;
        return ([val isKindOfClass:[NSString class]] && ((NSString *)val).length > 0) ? (NSString *)val : nil;
    }
}

- (void)setPreferredAudioName:(NSString *)audioName forKpId:(NSString *)kpId {
    if (kpId.length == 0 || audioName.length == 0) return;
    @synchronized(self) {
        NSUserDefaults *ud = [NSUserDefaults standardUserDefaults];
        NSDictionary *existing = [ud dictionaryForKey:@"mauve.audioByKpId"];
        NSMutableDictionary *mut = [existing isKindOfClass:[NSDictionary class]]
            ? [existing mutableCopy]
            : [NSMutableDictionary dictionary];
        if (mut.count > 250) {
            NSString *dropKey = mut.allKeys.firstObject;
            if (dropKey) [mut removeObjectForKey:dropKey];
        }
        mut[kpId] = [audioName copy];
        [ud setObject:mut forKey:@"mauve.audioByKpId"];
        [ud synchronize];
    }
}

#pragma mark - Series Tracker & LAN Handoff

- (BOOL)toggleEpisodeWatchedForKpId:(NSString *)kpId season:(NSInteger)season episode:(NSString *)episode {
    if (kpId.length == 0 || season <= 0 || episode.length == 0) return NO;
    @synchronized(self) {
        NSMutableDictionary *map = [self loadDictForKey:kMVKeyProgress];
        NSString *k = [self progressKeyForKpId:kpId season:season episode:episode];
        MVProgress *p = nil;
        id existing = map[k];
        if ([existing isKindOfClass:[NSDictionary class]]) {
            p = [[MVProgress alloc] initWithDictionary:existing];
        } else {
            p = [[MVProgress alloc] init];
            p.kpId = kpId;
            p.season = season;
            p.episode = episode;
        }
        p.watched = !p.watched;
        if (!p.watched) {
            p.position = 0.0;
        }
        p.updatedAt = [[NSDate date] timeIntervalSince1970] * 1000.0;
        map[k] = [p toDictionary];
        map = [self trimDict:map maxItems:kMVMaxProgressItems];
        [self saveDict:map forKey:kMVKeyProgress];
        return p.watched;
    }
}

- (NSInteger)watchedCountForKpId:(NSString *)kpId season:(NSInteger)season {
    if (kpId.length == 0 || season <= 0) return 0;
    @synchronized(self) {
        NSDictionary *map = [self loadDictForKey:kMVKeyProgress];
        NSString *prefix = [NSString stringWithFormat:@"%@|%ld|", kpId, (long)season];
        NSInteger count = 0;
        for (NSString *k in map) {
            if (![k hasPrefix:prefix]) continue;
            id val = map[k];
            if (![val isKindOfClass:[NSDictionary class]]) continue;
            MVProgress *p = [[MVProgress alloc] initWithDictionary:val];
            if (p.watched) count++;
        }
        return count;
    }
}

- (NSString *)handoffHost {
    NSString *s = [[NSUserDefaults standardUserDefaults] stringForKey:@"mauve.handoffHost"];
    return s ?: @"";
}

- (void)setHandoffHost:(NSString *)host {
    NSUserDefaults *ud = [NSUserDefaults standardUserDefaults];
    [ud setObject:(host ?: @"") forKey:@"mauve.handoffHost"];
    [ud synchronize];
}

- (NSString *)handoffPin {
    NSString *s = [[NSUserDefaults standardUserDefaults] stringForKey:@"mauve.handoffPin"];
    return s ?: @"";
}

- (void)setHandoffPin:(NSString *)pin {
    NSUserDefaults *ud = [NSUserDefaults standardUserDefaults];
    [ud setObject:(pin ?: @"") forKey:@"mauve.handoffPin"];
    [ud synchronize];
}

- (NSString *)sourceSelectionMode {
    NSString *m = [[NSUserDefaults standardUserDefaults] stringForKey:@"mauve.sourceMode"];
    return [m isEqualToString:@"manual"] ? @"manual" : @"auto";
}

- (void)setSourceSelectionMode:(NSString *)mode {
    NSUserDefaults *ud = [NSUserDefaults standardUserDefaults];
    [ud setObject:([mode isEqualToString:@"manual"] ? @"manual" : @"auto") forKey:@"mauve.sourceMode"];
    [ud synchronize];
}

- (NSString *)manualSourceId {
    NSString *s = [[NSUserDefaults standardUserDefaults] stringForKey:@"mauve.manualSourceId"];
    return s ?: @"";
}

- (void)setManualSourceId:(NSString *)sourceId {
    NSUserDefaults *ud = [NSUserDefaults standardUserDefaults];
    [ud setObject:(sourceId ?: @"") forKey:@"mauve.manualSourceId"];
    [ud synchronize];
}

#pragma mark - Formatting

+ (NSString *)formatTime:(double)seconds {
    NSInteger total = (NSInteger)MAX(0.0, floor(seconds));
    NSInteger h = total / 3600;
    NSInteger m = (total % 3600) / 60;
    NSInteger s = total % 60;
    if (h > 0) {
        return [NSString stringWithFormat:@"%ld:%02ld:%02ld", (long)h, (long)m, (long)s];
    }
    return [NSString stringWithFormat:@"%02ld:%02ld", (long)m, (long)s];
}

+ (NSString *)formatDurationMinutes:(NSInteger)seconds {
    NSInteger mins = (NSInteger)llround((double)seconds / 60.0);
    return mins > 0 ? [NSString stringWithFormat:@"%ld мин", (long)mins] : @"";
}

@end
