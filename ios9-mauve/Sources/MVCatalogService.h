#import <Foundation/Foundation.h>
#import "MVModels.h"

@interface MVCatalogService : NSObject

+ (instancetype)shared;

- (NSArray<MVMovie *> *)curatedMovies;
- (MVMovie *)findCuratedByKpId:(NSString *)kpId;

- (void)search:(NSString *)query completion:(void (^)(NSArray<MVMovie *> *items, NSError *error))completion;
- (void)synopsisForMovie:(MVMovie *)movie completion:(void (^)(NSString *synopsis))completion;

@end
