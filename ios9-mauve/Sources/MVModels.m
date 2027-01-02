#import "MVModels.h"

static NSString *MVStr(id obj) {
    if ([obj isKindOfClass:[NSString class]]) return (NSString *)obj;
    if ([obj isKindOfClass:[NSNumber class]]) return [(NSNumber *)obj stringValue];
    return @"";
}

static NSInteger MVInt(id obj) {
    if ([obj isKindOfClass:[NSNumber class]]) return [(NSNumber *)obj integerValue];
    if ([obj isKindOfClass:[NSString class]]) return [(NSString *)obj integerValue];
    return 0;
}

static double MVDouble(id obj) {
    if ([obj isKindOfClass:[NSNumber class]]) return [(NSNumber *)obj doubleValue];
    if ([obj isKindOfClass:[NSString class]]) return [(NSString *)obj doubleValue];
    return 0.0;
}

static BOOL MVBool(id obj) {
    if ([obj isKindOfClass:[NSNumber class]]) return [(NSNumber *)obj boolValue];
    if ([obj isKindOfClass:[NSString class]]) return [(NSString *)obj boolValue];
    return NO;
}

@implementation MVMovie

- (instancetype)initWithDictionary:(NSDictionary *)dict {
    self = [super init];
    if (self) {
        NSDictionary *safeDict = [dict isKindOfClass:[NSDictionary class]] ? dict : @{};
        _kpId = MVStr(safeDict[@"kpId"]);
        _title = MVStr(safeDict[@"title"]);
        _originalTitle = MVStr(safeDict[@"originalTitle"]);
        _year = MVInt(safeDict[@"year"]);
        _ratingKp = MVDouble(safeDict[@"ratingKp"]);
        NSString *mt = MVStr(safeDict[@"mediaType"]);
        _mediaType = mt.length > 0 ? mt : @"FILM";
        _duration = MVStr(safeDict[@"duration"]);
        _synopsis = MVStr(safeDict[@"synopsis"]);
        NSString *poster = MVStr(safeDict[@"posterUrl"]);
        if (poster.length == 0) poster = MVStr(safeDict[@"poster"]);
        if (poster.length == 0 && _kpId.length > 0) {
            poster = [NSString stringWithFormat:@"https://st.kp.yandex.net/images/film_big/%@.jpg", _kpId];
        }
        _posterUrl = poster;
        _savedAt = MVDouble(safeDict[@"at"]);
    }
    return self;
}

- (NSDictionary *)toDictionary {
    return @{
        @"kpId": self.kpId ?: @"",
        @"title": self.title ?: @"",
        @"originalTitle": self.originalTitle ?: @"",
        @"year": @(self.year),
        @"ratingKp": @(self.ratingKp),
        @"mediaType": self.mediaType ?: @"FILM",
        @"duration": self.duration ?: @"",
        @"synopsis": self.synopsis ?: @"",
        @"posterUrl": self.posterUrl ?: @"",
        @"at": @(self.savedAt)
    };
}

- (BOOL)isSeries {
    return [[self.mediaType uppercaseString] isEqualToString:@"SERIES"];
}

@end

static NSString *MVPickMp4FromMap(NSDictionary<NSNumber *, NSString *> *map, NSInteger maxHeight) {
    if (![map isKindOfClass:[NSDictionary class]] || map.count == 0) return @"";
    NSInteger target = maxHeight > 0 ? maxHeight : 720;
    NSString *exact = map[@(target)];
    if (exact.length > 0) return exact;

    NSArray<NSNumber *> *keys = [map.allKeys sortedArrayUsingSelector:@selector(compare:)];
    NSNumber *bestUnder = nil;
    for (NSNumber *q in keys) {
        if (q.integerValue <= target) {
            bestUnder = q;
        }
    }
    if (bestUnder && map[bestUnder].length > 0) return map[bestUnder];
    NSNumber *lowest = keys.firstObject;
    return (lowest && map[lowest].length > 0) ? map[lowest] : @"";
}

@implementation MVEpisode
- (NSString *)hlsForAudioIndex:(NSInteger)audioIndex {
    if (self.audioHlsUrls.count > 0) {
        if (audioIndex >= 0 && (NSUInteger)audioIndex < self.audioHlsUrls.count) {
            NSString *u = self.audioHlsUrls[(NSUInteger)audioIndex];
            if (u.length > 0) return u;
        }
        NSString *first = self.audioHlsUrls.firstObject;
        if (first.length > 0) return first;
    }
    return self.rawHls ?: @"";
}

- (NSString *)mp4ForAudioIndex:(NSInteger)audioIndex maxHeight:(NSInteger)maxHeight {
    if (self.audioMp4Maps.count == 0) return @"";
    NSDictionary<NSNumber *, NSString *> *map = nil;
    if (audioIndex >= 0 && (NSUInteger)audioIndex < self.audioMp4Maps.count) {
        map = self.audioMp4Maps[(NSUInteger)audioIndex];
    }
    if (map.count == 0) map = self.audioMp4Maps.firstObject;
    return MVPickMp4FromMap(map, maxHeight);
}
@end

@implementation MVSeason
@end

@implementation MVFallbackLink
@end

@implementation MVSourceCandidate
@end

@implementation MVSources
- (instancetype)init {
    self = [super init];
    if (self) {
        _kpId = @"";
        _title = @"";
        _providerName = @"";
        _kind = @"none";
        _movieAudioNames = @[];
        _movieAudioHlsUrls = @[];
        _movieAudioMp4Maps = @[];
        _seasons = @[];
        _fallbacks = @[];
        _candidates = @[];
    }
    return self;
}

- (NSString *)movieHlsForAudioIndex:(NSInteger)audioIndex {
    if (self.movieAudioHlsUrls.count > 0) {
        if (audioIndex >= 0 && (NSUInteger)audioIndex < self.movieAudioHlsUrls.count) {
            NSString *u = self.movieAudioHlsUrls[(NSUInteger)audioIndex];
            if (u.length > 0) return u;
        }
        NSString *first = self.movieAudioHlsUrls.firstObject;
        if (first.length > 0) return first;
    }
    return self.movieRawHls ?: @"";
}

- (NSString *)movieMp4ForAudioIndex:(NSInteger)audioIndex maxHeight:(NSInteger)maxHeight {
    if (self.movieAudioMp4Maps.count == 0) return @"";
    NSDictionary<NSNumber *, NSString *> *map = nil;
    if (audioIndex >= 0 && (NSUInteger)audioIndex < self.movieAudioMp4Maps.count) {
        map = self.movieAudioMp4Maps[(NSUInteger)audioIndex];
    }
    if (map.count == 0) map = self.movieAudioMp4Maps.firstObject;
    return MVPickMp4FromMap(map, maxHeight);
}
@end

@implementation MVProgress

- (instancetype)initWithDictionary:(NSDictionary *)dict {
    self = [super init];
    if (self) {
        NSDictionary *safeDict = [dict isKindOfClass:[NSDictionary class]] ? dict : @{};
        _kpId = MVStr(safeDict[@"kpId"]);
        _season = MVInt(safeDict[@"s"]);
        NSString *ep = MVStr(safeDict[@"e"]);
        _episode = ep.length > 0 ? ep : @"0";
        _position = MVDouble(safeDict[@"t"]);
        _duration = MVDouble(safeDict[@"d"]);
        _updatedAt = MVDouble(safeDict[@"at"]);
        _title = MVStr(safeDict[@"title"]);
        _posterUrl = MVStr(safeDict[@"poster"]);
        _watched = MVBool(safeDict[@"watched"]);
    }
    return self;
}

- (NSDictionary *)toDictionary {
    return @{
        @"kpId": self.kpId ?: @"",
        @"s": @(self.season),
        @"e": self.episode ?: @"0",
        @"t": @(self.position),
        @"d": @(self.duration),
        @"at": @(self.updatedAt),
        @"title": self.title ?: @"",
        @"poster": self.posterUrl ?: @"",
        @"watched": @(self.watched)
    };
}

- (NSString *)storageKey {
    return [NSString stringWithFormat:@"%@|%ld|%@",
            self.kpId ?: @"",
            (long)self.season,
            self.episode.length > 0 ? self.episode : @"0"];
}

@end
