#import "MVImageLoader.h"
#import "MVNetwork.h"

@interface MVImageLoader ()
@property (nonatomic, strong) NSCache<NSString *, UIImage *> *cache;
@property (nonatomic, strong) dispatch_queue_t decodeQueue;
@end

@implementation MVImageLoader

+ (instancetype)shared {
    static MVImageLoader *instance = nil;
    static dispatch_once_t onceToken;
    dispatch_once(&onceToken, ^{
        instance = [[MVImageLoader alloc] init];
    });
    return instance;
}

- (instancetype)init {
    self = [super init];
    if (self) {
        _cache = [[NSCache alloc] init];
        _cache.countLimit = 150;
        _decodeQueue = dispatch_queue_create("com.alex.mauve.imgdecode", DISPATCH_QUEUE_CONCURRENT);
    }
    return self;
}

- (UIImage *)downscaleImage:(UIImage *)src toSize:(CGSize)targetSize {
    if (!src || targetSize.width <= 0 || targetSize.height <= 0) return src;
    CGFloat scale = [UIScreen mainScreen].scale;
    CGSize srcSize = src.size;
    if (srcSize.width <= 0 || srcSize.height <= 0) return src;

    // Aspect-fill into targetSize
    CGFloat rw = targetSize.width / srcSize.width;
    CGFloat rh = targetSize.height / srcSize.height;
    CGFloat ratio = MAX(rw, rh);
    CGSize drawSize = CGSizeMake(srcSize.width * ratio, srcSize.height * ratio);
    CGRect drawRect = CGRectMake((targetSize.width - drawSize.width) * 0.5,
                                 (targetSize.height - drawSize.height) * 0.5,
                                 drawSize.width,
                                 drawSize.height);

    UIGraphicsBeginImageContextWithOptions(targetSize, YES, scale);
    [[UIColor colorWithRed:0.17 green:0.13 blue:0.16 alpha:1.0] setFill];
    UIRectFill(CGRectMake(0, 0, targetSize.width, targetSize.height));
    [src drawInRect:drawRect];
    UIImage *resized = UIGraphicsGetImageFromCurrentImageContext();
    UIGraphicsEndImageContext();
    return resized ?: src;
}

- (NSURLSessionDataTask *)loadImageURL:(NSString *)urlString
                            targetSize:(CGSize)targetSize
                            completion:(void (^)(UIImage *image))completion {
    if (urlString.length == 0) {
        if (completion) {
            dispatch_async(dispatch_get_main_queue(), ^{ completion(nil); });
        }
        return nil;
    }

    NSString *cacheKey = [NSString stringWithFormat:@"%@|%.0fx%.0f", urlString, targetSize.width, targetSize.height];
    UIImage *cached = [self.cache objectForKey:cacheKey];
    if (cached) {
        if (completion) {
            dispatch_async(dispatch_get_main_queue(), ^{ completion(cached); });
        }
        return nil;
    }

    NSDictionary *headers = @{ @"Referer": @"https://www.kinopoisk.ru/" };
    return [[MVNetwork shared] GET:urlString headers:headers timeout:15.0 completion:^(NSData *data, NSHTTPURLResponse *resp, NSError *error) {
        if (error || !resp || resp.statusCode >= 400 || data.length == 0) {
            if (completion) {
                dispatch_async(dispatch_get_main_queue(), ^{ completion(nil); });
            }
            return;
        }
        dispatch_async(self.decodeQueue, ^{
            UIImage *raw = [UIImage imageWithData:data];
            UIImage *finalImg = raw ? [self downscaleImage:raw toSize:targetSize] : nil;
            if (finalImg) {
                [self.cache setObject:finalImg forKey:cacheKey];
            }
            if (completion) {
                dispatch_async(dispatch_get_main_queue(), ^{ completion(finalImg); });
            }
        });
    }];
}

@end
