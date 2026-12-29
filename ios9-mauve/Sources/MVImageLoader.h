#import <UIKit/UIKit.h>

@interface MVImageLoader : NSObject

+ (instancetype)shared;

- (NSURLSessionDataTask *)loadImageURL:(NSString *)urlString
                            targetSize:(CGSize)targetSize
                            completion:(void (^)(UIImage *image))completion;

@end
