#import <Foundation/Foundation.h>
#import "MVModels.h"

@interface MVSourcesService : NSObject

+ (instancetype)shared;

- (void)sourcesForKpId:(NSString *)kpId
               refresh:(BOOL)refresh
            completion:(void (^)(MVSources *sources, NSError *error))completion;

@end
