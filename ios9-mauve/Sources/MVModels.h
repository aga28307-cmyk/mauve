#import <Foundation/Foundation.h>

@interface MVMovie : NSObject
@property (nonatomic, copy) NSString *kpId;
@property (nonatomic, copy) NSString *title;
@property (nonatomic, copy) NSString *originalTitle;
@property (nonatomic, assign) NSInteger year;
@property (nonatomic, assign) double ratingKp;
@property (nonatomic, copy) NSString *mediaType;
@property (nonatomic, copy) NSString *duration;
@property (nonatomic, copy) NSString *synopsis;
@property (nonatomic, copy) NSString *posterUrl;
@property (nonatomic, assign) double savedAt;

- (instancetype)initWithDictionary:(NSDictionary *)dict;
- (NSDictionary *)toDictionary;
- (BOOL)isSeries;
@end

@interface MVEpisode : NSObject
@property (nonatomic, copy) NSString *episode;
@property (nonatomic, copy) NSString *title;
@property (nonatomic, assign) NSInteger duration;
@property (nonatomic, copy) NSString *rawHls;
@property (nonatomic, copy) NSArray<NSString *> *audioNames;
@property (nonatomic, copy) NSArray<NSString *> *audioHlsUrls;
@property (nonatomic, copy) NSArray<NSDictionary<NSNumber *, NSString *> *> *audioMp4Maps;
- (NSString *)hlsForAudioIndex:(NSInteger)audioIndex;
- (NSString *)mp4ForAudioIndex:(NSInteger)audioIndex maxHeight:(NSInteger)maxHeight;
@end

@interface MVSeason : NSObject
@property (nonatomic, assign) NSInteger season;
@property (nonatomic, copy) NSArray<MVEpisode *> *episodes;
@end

@interface MVFallbackLink : NSObject
@property (nonatomic, copy) NSString *type;
@property (nonatomic, copy) NSString *label;
@property (nonatomic, copy) NSString *url;
@property (nonatomic, copy) NSString *referer;
@end

@interface MVSourceCandidate : NSObject
@property (nonatomic, copy) NSString *sourceId;   // "TURBO_MP4", "TURBO_HLS", "COLLAPS_HLS", "TURBO_WEB", "ALLOHA", "KODIK", "COLLAPS_WEB"
@property (nonatomic, copy) NSString *label;
@property (nonatomic, copy) NSString *mode;       // "mp4", "hls", "web"
@property (nonatomic, copy) NSString *url;
@property (nonatomic, copy) NSString *referer;
@property (nonatomic, assign) BOOL healthy;
@property (nonatomic, assign) NSInteger latencyMs;
@end

@interface MVSources : NSObject
@property (nonatomic, copy) NSString *kpId;
@property (nonatomic, copy) NSString *title;
@property (nonatomic, copy) NSString *providerName; // "Turbo", "Collaps", etc.
@property (nonatomic, assign) BOOL blocked;
@property (nonatomic, copy) NSString *kind; // "movie", "series", "none"
@property (nonatomic, copy) NSString *movieRawHls;
@property (nonatomic, copy) NSArray<NSString *> *movieAudioNames;
@property (nonatomic, copy) NSArray<NSString *> *movieAudioHlsUrls;
@property (nonatomic, copy) NSArray<NSDictionary<NSNumber *, NSString *> *> *movieAudioMp4Maps;
@property (nonatomic, copy) NSString *collapsMovieRawHls;
@property (nonatomic, copy) NSArray<MVSeason *> *seasons;
@property (nonatomic, copy) NSArray<MVFallbackLink *> *fallbacks;
@property (nonatomic, copy) NSArray<MVSourceCandidate *> *candidates;
@property (nonatomic, strong) MVSourceCandidate *autoSelectedCandidate;
- (NSString *)movieHlsForAudioIndex:(NSInteger)audioIndex;
- (NSString *)movieMp4ForAudioIndex:(NSInteger)audioIndex maxHeight:(NSInteger)maxHeight;
@end

@interface MVProgress : NSObject
@property (nonatomic, copy) NSString *kpId;
@property (nonatomic, assign) NSInteger season;
@property (nonatomic, copy) NSString *episode;
@property (nonatomic, assign) double position;
@property (nonatomic, assign) double duration;
@property (nonatomic, assign) double updatedAt;
@property (nonatomic, copy) NSString *title;
@property (nonatomic, copy) NSString *posterUrl;
@property (nonatomic, assign) BOOL watched;

- (instancetype)initWithDictionary:(NSDictionary *)dict;
- (NSDictionary *)toDictionary;
- (NSString *)storageKey;
@end
