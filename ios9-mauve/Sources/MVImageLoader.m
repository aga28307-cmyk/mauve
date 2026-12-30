#import "MVImageLoader.h"
#import "MVNetwork.h"
#import <ImageIO/ImageIO.h>

// 28 MB byte ceiling for decoded bitmaps on 512 MB iPad mini 1
static const NSUInteger kMVImageCacheCostLimit = 28U * 1024U * 1024U;
static const NSUInteger kMVImageCacheCountLimit = 120U;

@interface MVImageLoader ()
@property (nonatomic, strong) NSCache<NSString *, UIImage *> *cache;
@property (nonatomic, strong) NSOperationQueue *decodeQueue;
@property (nonatomic, assign) CGFloat screenScale;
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
        _cache.countLimit = kMVImageCacheCountLimit;
        _cache.totalCostLimit = kMVImageCacheCostLimit;

        _decodeQueue = [[NSOperationQueue alloc] init];
        _decodeQueue.name = @"com.alex.mauve.imgdecode";
        _decodeQueue.maxConcurrentOperationCount = 2;
        if ([_decodeQueue respondsToSelector:@selector(setQualityOfService:)]) {
            _decodeQueue.qualityOfService = NSQualityOfServiceUtility;
        }

        if ([NSThread isMainThread]) {
            _screenScale = MAX(1.0, [UIScreen mainScreen].scale);
        } else {
            __block CGFloat sc = 1.0;
            dispatch_sync(dispatch_get_main_queue(), ^{
                sc = MAX(1.0, [UIScreen mainScreen].scale);
            });
            _screenScale = sc;
        }

        [[NSNotificationCenter defaultCenter] addObserver:self
                                                 selector:@selector(handleMemoryWarning:)
                                                     name:UIApplicationDidReceiveMemoryWarningNotification
                                                   object:nil];
    }
    return self;
}

- (void)dealloc {
    [[NSNotificationCenter defaultCenter] removeObserver:self];
}

- (void)handleMemoryWarning:(NSNotification *)note {
    (void)note;
    [self.cache removeAllObjects];
}

- (UIImage *)decodeAndDownsampleData:(NSData *)data toSize:(CGSize)targetSize {
    if (data.length == 0) return nil;
    CGFloat scale = self.screenScale > 0 ? self.screenScale : 1.0;
    CGFloat maxPointDim = MAX(targetSize.width, targetSize.height);
    NSUInteger maxPixelSize = (maxPointDim > 0)
        ? (NSUInteger)ceil(maxPointDim * scale)
        : 480U;
    if (maxPixelSize < 64U) maxPixelSize = 64U;
    if (maxPixelSize > 900U) maxPixelSize = 900U;

    CGImageSourceRef source = CGImageSourceCreateWithData((__bridge CFDataRef)data, NULL);
    if (!source) {
        return [UIImage imageWithData:data scale:scale];
    }

    NSDictionary *options = @{
        (id)kCGImageSourceCreateThumbnailFromImageAlways: @YES,
        (id)kCGImageSourceShouldCacheImmediately: @YES,
        (id)kCGImageSourceCreateThumbnailWithTransform: @YES,
        (id)kCGImageSourceThumbnailMaxPixelSize: @(maxPixelSize)
    };
    CGImageRef thumb = CGImageSourceCreateThumbnailAtIndex(source, 0, (__bridge CFDictionaryRef)options);
    CFRelease(source);
    if (!thumb) {
        return [UIImage imageWithData:data scale:scale];
    }

    UIImage *result = [UIImage imageWithCGImage:thumb scale:scale orientation:UIImageOrientationUp];
    CGImageRelease(thumb);
    return result;
}

- (NSUInteger)estimatedCostForImage:(UIImage *)image {
    if (!image) return 0;
    CGImageRef cg = image.CGImage;
    if (cg) {
        return CGImageGetBytesPerRow(cg) * CGImageGetHeight(cg);
    }
    CGFloat scale = image.scale > 0 ? image.scale : 1.0;
    return (NSUInteger)(image.size.width * scale * image.size.height * scale * 4.0);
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
    __block __weak NSURLSessionDataTask *weakTask = nil;
    NSURLSessionDataTask *task = [[MVNetwork shared] GET:urlString headers:headers timeout:15.0 completion:^(NSData *data, NSHTTPURLResponse *resp, NSError *error) {
        if (error) {
            if (error.code == NSURLErrorCancelled) return;
            if (completion) {
                dispatch_async(dispatch_get_main_queue(), ^{ completion(nil); });
            }
            return;
        }
        NSURLSessionDataTask *strongTask = weakTask;
        if (strongTask && strongTask.state == NSURLSessionTaskStateCanceling) {
            return;
        }
        if (!resp || resp.statusCode >= 400 || data.length == 0) {
            if (completion) {
                dispatch_async(dispatch_get_main_queue(), ^{ completion(nil); });
            }
            return;
        }

        [self.decodeQueue addOperationWithBlock:^{
            @autoreleasepool {
                NSURLSessionDataTask *currentTask = weakTask;
                if (currentTask && currentTask.state == NSURLSessionTaskStateCanceling) {
                    return;
                }
                UIImage *finalImg = [self decodeAndDownsampleData:data toSize:targetSize];
                if (finalImg) {
                    NSUInteger cost = [self estimatedCostForImage:finalImg];
                    [self.cache setObject:finalImg forKey:cacheKey cost:cost];
                }
                if (completion) {
                    dispatch_async(dispatch_get_main_queue(), ^{
                        completion(finalImg);
                    });
                }
            }
        }];
    }];
    weakTask = task;
    return task;
}

@end
