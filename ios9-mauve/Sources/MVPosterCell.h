#import <UIKit/UIKit.h>
#import "MVModels.h"

@interface MVPosterCell : UICollectionViewCell

- (void)configureWithMovie:(MVMovie *)movie progress:(MVProgress *)progress;

@end
