#import <Foundation/Foundation.h>

FOUNDATION_EXTERN NSString *const kMVChromeUserAgent;

@interface MVNetwork : NSObject

+ (instancetype)shared;

- (NSURLSessionDataTask *)GET:(NSString *)urlString
                      headers:(NSDictionary<NSString *, NSString *> *)headers
                      timeout:(NSTimeInterval)timeout
                   completion:(void (^)(NSData *data, NSHTTPURLResponse *response, NSError *error))completion;

- (NSURLSessionDataTask *)fetchNoRedirect:(NSString *)urlString
                                  timeout:(NSTimeInterval)timeout
                               completion:(void (^)(NSInteger status, NSString *location, NSError *error))completion;

@end
