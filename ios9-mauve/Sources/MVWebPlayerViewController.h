#import <UIKit/UIKit.h>
#import "MVModels.h"

@interface MVWebPlayerViewController : UIViewController

- (instancetype)initWithMovie:(MVMovie *)movie
                    fallbacks:(NSArray<MVFallbackLink *> *)fallbacks
                 initialIndex:(NSInteger)initialIndex;

@end
