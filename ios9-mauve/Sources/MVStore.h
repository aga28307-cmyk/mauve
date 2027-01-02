#import <Foundation/Foundation.h>
#import "MVModels.h"

@interface MVStore : NSObject

+ (instancetype)shared;

// Favorites
- (BOOL)isFavorite:(NSString *)kpId;
- (BOOL)toggleFavorite:(MVMovie *)movie;
- (NSArray<MVMovie *> *)favoritesList;

// Progress
- (MVProgress *)progressForKpId:(NSString *)kpId season:(NSInteger)season episode:(NSString *)episode;
- (void)saveProgress:(MVProgress *)progress;
- (NSArray<MVProgress *> *)continueWatchingList;
- (MVProgress *)latestSeriesProgressForKpId:(NSString *)kpId;

// Meta cache
- (void)saveMeta:(MVMovie *)movie;
- (MVMovie *)metaForKpId:(NSString *)kpId;

// Preferences
- (NSInteger)savedQuality;
- (void)setSavedQuality:(NSInteger)quality;
- (NSInteger)savedAudioIndex;
- (void)setSavedAudioIndex:(NSInteger)audioIndex;
- (NSString *)preferredAudioNameForKpId:(NSString *)kpId;
- (void)setPreferredAudioName:(NSString *)audioName forKpId:(NSString *)kpId;

// Per-episode watched toggle (#23) & LAN Handoff (#14 / #84)
- (BOOL)toggleEpisodeWatchedForKpId:(NSString *)kpId season:(NSInteger)season episode:(NSString *)episode;
- (NSInteger)watchedCountForKpId:(NSString *)kpId season:(NSInteger)season;
- (NSString *)handoffHost;
- (void)setHandoffHost:(NSString *)host;
- (NSString *)handoffPin;
- (void)setHandoffPin:(NSString *)pin;

// Source selection mode ("auto" or "manual") & manual sourceId
- (NSString *)sourceSelectionMode;
- (void)setSourceSelectionMode:(NSString *)mode;
- (NSString *)manualSourceId;
- (void)setManualSourceId:(NSString *)sourceId;

// Formatting helpers
+ (NSString *)formatTime:(double)seconds;
+ (NSString *)formatDurationMinutes:(NSInteger)seconds;

@end
