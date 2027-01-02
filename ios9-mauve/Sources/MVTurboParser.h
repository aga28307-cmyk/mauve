#import <Foundation/Foundation.h>
#import "MVModels.h"

@interface MVTurboParser : NSObject

+ (MVSources *)parseHTML:(NSString *)html;
+ (NSString *)sanitizeTurboHTML:(NSString *)html;

@end
