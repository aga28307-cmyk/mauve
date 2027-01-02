#import <Foundation/Foundation.h>

@interface MVLocalProxy : NSObject

@property (nonatomic, assign, readonly) BOOL running;
@property (nonatomic, assign, readonly) NSUInteger port;
@property (nonatomic, copy, readonly) NSString *startErrorMessage;

+ (instancetype)shared;

- (BOOL)start;
- (void)registerAudioNames:(NSArray<NSString *> *)names forRawHls:(NSString *)rawHls;
- (NSArray<NSString *> *)audioNamesForRawHls:(NSString *)rawHls;
- (NSURL *)playURLForRawHls:(NSString *)rawHls audio:(NSInteger)audioIndex maxHeight:(NSInteger)maxHeight;
- (NSURL *)playURLForRawMp4:(NSString *)rawMp4;

@end
