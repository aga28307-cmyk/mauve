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

// Formatting helpers
+ (NSString *)formatTime:(double)seconds;
+ (NSString *)formatDurationMinutes:(NSInteger)seconds;

@end
