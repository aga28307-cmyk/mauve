#import <AVKit/AVKit.h>
#import <AVFoundation/AVFoundation.h>
#import "MVModels.h"

@interface MVPlayContext : NSObject
@property (nonatomic, copy) NSString *kpId;
@property (nonatomic, copy) NSString *baseTitle;
@property (nonatomic, copy) NSString *posterUrl;
@property (nonatomic, assign) NSInteger season;
@property (nonatomic, copy) NSString *episode;
@property (nonatomic, copy) NSString *rawHls;
@property (nonatomic, copy) NSString *rawMp4;
@property (nonatomic, copy) NSString *localFilePath;
@property (nonatomic, assign) NSInteger audioIndex;
@property (nonatomic, assign) NSInteger maxHeight;
@property (nonatomic, assign) double resumeSeconds;
@property (nonatomic, strong) MVSources *sources;
@end

@interface MVPlayerViewController : AVPlayerViewController

- (void)playWithContext:(MVPlayContext *)context;

@end
