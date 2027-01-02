#import <Foundation/Foundation.h>
#import "MVModels.h"

extern NSString *const kMVDownloadsDidChangeNotification;

@interface MVDownloadItem : NSObject
@property (nonatomic, copy) NSString *downloadKey; // kpId_s0_e0
@property (nonatomic, copy) NSString *kpId;
@property (nonatomic, copy) NSString *title;
@property (nonatomic, copy) NSString *posterUrl;
@property (nonatomic, assign) NSInteger season;
@property (nonatomic, copy) NSString *episode;
@property (nonatomic, assign) NSInteger quality;
@property (nonatomic, copy) NSString *audioName;
@property (nonatomic, copy) NSString *fileName;
@property (nonatomic, copy) NSString *status; // "downloading", "completed", "failed"
@property (nonatomic, assign) double progress; // 0..1
@property (nonatomic, assign) long long downloadedBytes;
@property (nonatomic, assign) long long totalBytes;
@property (nonatomic, assign) double createdAt;
@property (nonatomic, copy) NSString *errorMessage;
- (instancetype)initWithDictionary:(NSDictionary *)dict;
- (NSDictionary *)toDictionary;
@end

@interface MVDownloadManager : NSObject

+ (instancetype)shared;

+ (NSString *)keyForKpId:(NSString *)kpId season:(NSInteger)season episode:(NSString *)episode;
+ (NSString *)formatBytes:(long long)bytes;

- (NSArray<MVDownloadItem *> *)allDownloads;
- (NSArray<MVDownloadItem *> *)completedDownloads;
- (MVDownloadItem *)downloadForKpId:(NSString *)kpId season:(NSInteger)season episode:(NSString *)episode;
- (NSString *)localFilePathForItem:(MVDownloadItem *)item;
- (NSString *)completedFilePathForKpId:(NSString *)kpId season:(NSInteger)season episode:(NSString *)episode;

- (void)startDownloadForMovie:(MVMovie *)movie
                       season:(NSInteger)season
                      episode:(NSString *)episode
                          url:(NSString *)mp4Url
                      quality:(NSInteger)quality
                    audioName:(NSString *)audioName;

- (void)cancelDownloadForKey:(NSString *)downloadKey;
- (void)deleteDownloadForKey:(NSString *)downloadKey;

@end
