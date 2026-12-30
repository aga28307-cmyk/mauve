#import <Foundation/Foundation.h>

FOUNDATION_EXTERN void MVLog(NSString *format, ...) NS_FORMAT_FUNCTION(1, 2);

@interface MVLogger : NSObject
+ (NSString *)logFilePath;
+ (NSString *)readLogText;
+ (void)readLogTextWithCompletion:(void (^)(NSString *text))completion;
+ (void)clearLog;
+ (void)clearLogWithCompletion:(void (^)(void))completion;
@end
