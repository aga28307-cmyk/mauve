#import <Foundation/Foundation.h>
#import "MVModels.h"

@interface MVCollapsParser : NSObject

+ (NSString *)extractBalancedFrom:(NSString *)str start:(NSUInteger)startIdx open:(unichar)openCh close:(unichar)closeCh;
+ (MVSources *)parseHTML:(NSString *)html;

@end
