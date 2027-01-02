#import "MVImageLoader.h"
#import "MVNetwork.h"
#import <ImageIO/ImageIO.h>
#import <CommonCrypto/CommonDigest.h>

// 28 MB RAM ceiling (16 MB in Low Power Mode) + 48 MB LRU L2 disk cache (#63, #64, #91)
static const NSUInteger kMVImageCacheCostLimit = 28U * 1024U * 1024U;
static const NSUInteger kMVImageCacheLowPowerCostLimit = 16U * 1024U * 1024U;
static const NSUInteger kMVImageCacheCountLimit = 120U;
static const unsigned long long kMVDiskCacheQuotaBytes = 48ULL * 1024ULL * 1024ULL;

@interface MVImageLoader ()
@property (nonatomic, strong) NSCache<NSString *, UIImage *> *cache;
@property (nonatomic, strong) NSOperationQueue *decodeQueue;
@property (nonatomic, strong) dispatch_queue_t diskQueue;
@property (nonatomic, copy) NSString *diskCacheDir;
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
        _cache.totalCostLimit = [self effectiveRamCostLimit];

        _decodeQueue = [[NSOperationQueue alloc] init];
        _decodeQueue.name = @"com.alex.mauve.imgdecode";
        _decodeQueue.maxConcurrentOperationCount = 2;
        if ([_decodeQueue respondsToSelector:@selector(setQualityOfService:)]) {
            _decodeQueue.qualityOfService = NSQualityOfServiceUtility;
        }

        _diskQueue = dispatch_queue_create("com.alex.mauve.imgdisk", DISPATCH_QUEUE_SERIAL);
        NSString *caches = NSSearchPathForDirectoriesInDomains(NSCachesDirectory, NSUserDomainMask, YES).firstObject;
        _diskCacheDir = [caches stringByAppendingPathComponent:@"mv_posters"];
        if (_diskCacheDir.length > 0) {
            [[NSFileManager defaultManager] createDirectoryAtPath:_diskCacheDir
                                      withIntermediateDirectories:YES
                                                       attributes:nil
                                                            error:nil];
            NSURL *dirURL = [NSURL fileURLWithPath:_diskCacheDir];
            [dirURL setResourceValue:@YES forKey:NSURLIsExcludedFromBackupKey error:nil];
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

        NSNotificationCenter *nc = [NSNotificationCenter defaultCenter];
        [nc addObserver:self
               selector:@selector(handleMemoryWarning:)
                   name:UIApplicationDidReceiveMemoryWarningNotification
                 object:nil];
        [nc addObserver:self
               selector:@selector(handleEnterBackground:)
                   name:UIApplicationDidEnterBackgroundNotification
                 object:nil];
        if ([[NSProcessInfo processInfo] respondsToSelector:@selector(isLowPowerModeEnabled)]) {
            [nc addObserver:self
                   selector:@selector(handlePowerStateChanged:)
                       name:NSProcessInfoPowerStateDidChangeNotification
                     object:nil];
        }
    }
    return self;
}

- (void)dealloc {
    [[NSNotificationCenter defaultCenter] removeObserver:self];
}

- (BOOL)isLowPowerMode {
    NSProcessInfo *pi = [NSProcessInfo processInfo];
    if ([pi respondsToSelector:@selector(isLowPowerModeEnabled)]) {
        return pi.lowPowerModeEnabled;
    }
    return NO;
}

- (NSUInteger)effectiveRamCostLimit {
    return [self isLowPowerMode] ? kMVImageCacheLowPowerCostLimit : kMVImageCacheCostLimit;
}

- (void)handlePowerStateChanged:(NSNotification *)note {
    (void)note;
    self.cache.totalCostLimit = [self effectiveRamCostLimit];
    if ([self isLowPowerMode]) {
        [self.cache removeAllObjects];
    }
}

- (void)handleMemoryWarning:(NSNotification *)note {
    (void)note;
    [self.cache removeAllObjects];
}

- (void)handleEnterBackground:(NSNotification *)note {
    (void)note;
    [self pruneDiskCacheAsync];
}

- (NSString *)diskPathForKey:(NSString *)cacheKey {
    if (self.diskCacheDir.length == 0 || cacheKey.length == 0) return nil;
    NSData *utf8 = [cacheKey dataUsingEncoding:NSUTF8StringEncoding];
    unsigned char digest[CC_SHA1_DIGEST_LENGTH];
    CC_SHA1(utf8.bytes, (CC_LONG)utf8.length, digest);
    NSMutableString *hex = [NSMutableString stringWithCapacity:CC_SHA1_DIGEST_LENGTH * 2];
    for (int i = 0; i < CC_SHA1_DIGEST_LENGTH; i++) {
        [hex appendFormat:@"%02x", digest[i]];
    }
    return [self.diskCacheDir stringByAppendingPathComponent:[hex stringByAppendingString:@".jpg"]];
}

- (void)pruneDiskCacheAsync {
    NSString *dir = self.diskCacheDir;
    if (dir.length == 0) return;
    dispatch_async(self.diskQueue, ^{
        @autoreleasepool {
            NSFileManager *fm = [NSFileManager defaultManager];
            NSURL *dirURL = [NSURL fileURLWithPath:dir];
            NSArray<NSString *> *keys = @[NSURLContentAccessDateKey, NSURLFileSizeKey];
            NSArray<NSURL *> *files = [fm contentsOfDirectoryAtURL:dirURL
                                        includingPropertiesForKeys:keys
                                                           options:NSDirectoryEnumerationSkipsHiddenFiles
                                                             error:nil];
            if (files.count == 0) return;
            unsigned long long total = 0;
            NSMutableArray<NSDictionary *> *entries = [NSMutableArray arrayWithCapacity:files.count];
            for (NSURL *u in files) {
                NSNumber *sizeNum = nil;
                NSDate *accessDate = nil;
                [u getResourceValue:&sizeNum forKey:NSURLFileSizeKey error:nil];
                [u getResourceValue:&accessDate forKey:NSURLContentAccessDateKey error:nil];
                unsigned long long sz = sizeNum ? sizeNum.unsignedLongLongValue : 0ULL;
                total += sz;
                [entries addObject:@{
                    @"url": u,
                    @"size": @(sz),
                    @"date": accessDate ?: [NSDate distantPast]
                }];
            }
            if (total <= kMVDiskCacheQuotaBytes) return;
            [entries sortUsingComparator:^NSComparisonResult(NSDictionary *a, NSDictionary *b) {
                return [a[@"date"] compare:b[@"date"]];
            }];
            unsigned long long target = (unsigned long long)(kMVDiskCacheQuotaBytes * 0.75);
            for (NSDictionary *e in entries) {
                if (total <= target) break;
                NSURL *u = e[@"url"];
                unsigned long long sz = [e[@"size"] unsignedLongLongValue];
                if ([fm removeItemAtURL:u error:nil]) {
                    total = (total >= sz) ? (total - sz) : 0;
                }
            }
        }
    });
}

- (UIImage *)decodeAndDownsampleData:(NSData *)data toSize:(CGSize)targetSize {
    if (data.length == 0) return nil;
    CGFloat scale = self.screenScale > 0 ? self.screenScale : 1.0;
    CGFloat maxPointDim = MAX(targetSize.width, targetSize.height);
    NSUInteger maxCap = [self isLowPowerMode] ? 360U : 720U;
    NSUInteger maxPixelSize = (maxPointDim > 0)
        ? (NSUInteger)ceil(maxPointDim * scale)
        : 420U;
    if (maxPixelSize < 64U) maxPixelSize = 64U;
    if (maxPixelSize > maxCap) maxPixelSize = maxCap;

    // kCGImageSourceShouldCache = NO enables pure DCT subsampling without full RGBA decode (#63)
    NSDictionary *srcOpts = @{ (id)kCGImageSourceShouldCache: @NO };
    CGImageSourceRef source = CGImageSourceCreateWithData((__bridge CFDataRef)data, (__bridge CFDictionaryRef)srcOpts);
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

    // Fast L2 disk cache check using mmap (#64)
    NSString *diskPath = [self diskPathForKey:cacheKey];
    if (diskPath.length > 0 && [[NSFileManager defaultManager] fileExistsAtPath:diskPath]) {
        [self.decodeQueue addOperationWithBlock:^{
            @autoreleasepool {
                NSData *mapped = [NSData dataWithContentsOfFile:diskPath
                                                        options:NSDataReadingMappedIfSafe
                                                          error:nil];
                UIImage *diskImg = [self decodeAndDownsampleData:mapped toSize:targetSize];
                if (diskImg) {
                    NSUInteger cost = [self estimatedCostForImage:diskImg];
                    [self.cache setObject:diskImg forKey:cacheKey cost:cost];
                    // Touch access date for LRU accounting
                    [[NSFileManager defaultManager] setAttributes:@{ NSFileModificationDate: [NSDate date] }
                                                     ofItemAtPath:diskPath
                                                            error:nil];
                    if (completion) {
                        dispatch_async(dispatch_get_main_queue(), ^{ completion(diskImg); });
                    }
                    return;
                }
                // Corrupt disk file -> remove and fall through to network
                [[NSFileManager defaultManager] removeItemAtPath:diskPath error:nil];
                dispatch_async(dispatch_get_main_queue(), ^{
                    [self loadImageURL:urlString targetSize:targetSize completion:completion];
                });
            }
        }];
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
                    // Persist pre-downsampled opaque JPEG to L2 disk cache (#64)
                    if (diskPath.length > 0) {
                        NSData *jpeg = UIImageJPEGRepresentation(finalImg, 0.82f);
                        if (jpeg.length > 0) {
                            dispatch_async(self.diskQueue, ^{
                                [jpeg writeToFile:diskPath atomically:YES];
                            });
                        }
                    }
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
