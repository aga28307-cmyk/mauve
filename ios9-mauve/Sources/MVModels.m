#import "MVModels.h"

static NSString *MVStr(id obj) {
    if ([obj isKindOfClass:[NSString class]]) return (NSString *)obj;
    if ([obj isKindOfClass:[NSNumber class]]) return [(NSNumber *)obj stringValue];
    return @"";
}

@implementation MVMovie

- (instancetype)initWithDictionary:(NSDictionary *)dict {
    self = [super init];
    if (self && [dict isKindOfClass:[NSDictionary class]]) {
        _kpId = MVStr(dict[@"kpId"]);
        _title = MVStr(dict[@"title"]);
        _originalTitle = MVStr(dict[@"originalTitle"]);
        _year = [dict[@"year"] integerValue];
        _ratingKp = [dict[@"ratingKp"] doubleValue];
        NSString *mt = MVStr(dict[@"mediaType"]);
        _mediaType = mt.length > 0 ? mt : @"FILM";
        _duration = MVStr(dict[@"duration"]);
        _synopsis = MVStr(dict[@"synopsis"]);
        NSString *poster = MVStr(dict[@"posterUrl"]);
        if (poster.length == 0) poster = MVStr(dict[@"poster"]);
        if (poster.length == 0 && _kpId.length > 0) {
            poster = [NSString stringWithFormat:@"https://st.kp.yandex.net/images/film_big/%@.jpg", _kpId];
        }
        _posterUrl = poster;
        _savedAt = [dict[@"at"] doubleValue];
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

@implementation MVEpisode
@end

@implementation MVSeason
@end

@implementation MVFallbackLink
@end

@implementation MVSources
- (instancetype)init {
    self = [super init];
    if (self) {
        _kpId = @"";
        _title = @"";
        _kind = @"none";
        _movieAudioNames = @[];
        _seasons = @[];
        _fallbacks = @[];
    }
    return self;
}
@end

@implementation MVProgress

- (instancetype)initWithDictionary:(NSDictionary *)dict {
    self = [super init];
    if (self && [dict isKindOfClass:[NSDictionary class]]) {
        _kpId = MVStr(dict[@"kpId"]);
        _season = [dict[@"s"] integerValue];
        NSString *ep = MVStr(dict[@"e"]);
        _episode = ep.length > 0 ? ep : @"0";
        _position = [dict[@"t"] doubleValue];
        _duration = [dict[@"d"] doubleValue];
        _updatedAt = [dict[@"at"] doubleValue];
        _title = MVStr(dict[@"title"]);
        _posterUrl = MVStr(dict[@"poster"]);
        _watched = [dict[@"watched"] boolValue];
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
