#import "MVDownloadManager.h"
#import "MVNetwork.h"
#import "MVLog.h"

NSString *const kMVDownloadsDidChangeNotification = @"MVDownloadsDidChangeNotification";

static NSString *MVDlStr(id v) {
    if ([v isKindOfClass:[NSString class]]) return (NSString *)v;
    if ([v isKindOfClass:[NSNumber class]]) return [(NSNumber *)v stringValue];
    return @"";
}

static long long MVDlInt64(id v) {
    if ([v isKindOfClass:[NSNumber class]]) return [(NSNumber *)v longLongValue];
    if ([v isKindOfClass:[NSString class]]) return [(NSString *)v longLongValue];
    return 0;
}

static double MVDlDouble(id v) {
    if ([v isKindOfClass:[NSNumber class]]) return [(NSNumber *)v doubleValue];
    if ([v isKindOfClass:[NSString class]]) return [(NSString *)v doubleValue];
    return 0.0;
}

@implementation MVDownloadItem

- (instancetype)initWithDictionary:(NSDictionary *)dict {
    self = [super init];
    if (self) {
        NSDictionary *d = [dict isKindOfClass:[NSDictionary class]] ? dict : @{};
        _downloadKey = MVDlStr(d[@"downloadKey"]);
        _kpId = MVDlStr(d[@"kpId"]);
        _title = MVDlStr(d[@"title"]);
        _posterUrl = MVDlStr(d[@"posterUrl"]);
        _season = (NSInteger)MVDlInt64(d[@"season"]);
        NSString *ep = MVDlStr(d[@"episode"]);
        _episode = ep.length > 0 ? ep : @"0";
        _quality = (NSInteger)MVDlInt64(d[@"quality"]);
        _audioName = MVDlStr(d[@"audioName"]);
        _fileName = MVDlStr(d[@"fileName"]);
        _status = MVDlStr(d[@"status"]);
        _progress = MVDlDouble(d[@"progress"]);
        _downloadedBytes = MVDlInt64(d[@"downloadedBytes"]);
        _totalBytes = MVDlInt64(d[@"totalBytes"]);
        _createdAt = MVDlDouble(d[@"createdAt"]);
        _errorMessage = MVDlStr(d[@"errorMessage"]);
    }
    return self;
}

- (NSDictionary *)toDictionary {
    return @{
        @"downloadKey": self.downloadKey ?: @"",
        @"kpId": self.kpId ?: @"",
        @"title": self.title ?: @"",
        @"posterUrl": self.posterUrl ?: @"",
        @"season": @(self.season),
        @"episode": self.episode ?: @"0",
        @"quality": @(self.quality),
        @"audioName": self.audioName ?: @"",
        @"fileName": self.fileName ?: @"",
        @"status": self.status ?: @"failed",
        @"progress": @(self.progress),
        @"downloadedBytes": @(self.downloadedBytes),
        @"totalBytes": @(self.totalBytes),
        @"createdAt": @(self.createdAt),
        @"errorMessage": self.errorMessage ?: @""
    };
}

@end

@interface MVDownloadManager () <NSURLSessionDownloadDelegate>
@property (nonatomic, strong) NSURLSession *session;
@property (nonatomic, strong) NSMutableDictionary<NSString *, MVDownloadItem *> *itemsByKey;
@property (nonatomic, strong) NSMutableDictionary<NSNumber *, NSString *> *taskIdToKey;
@property (nonatomic, strong) NSMutableDictionary<NSString *, NSURLSessionDownloadTask *> *tasksByKey;
@property (nonatomic, assign) NSTimeInterval lastNotifyAt;
@end

@implementation MVDownloadManager

+ (instancetype)shared {
    static MVDownloadManager *instance = nil;
    static dispatch_once_t onceToken;
    dispatch_once(&onceToken, ^{
        instance = [[MVDownloadManager alloc] init];
    });
    return instance;
}

+ (NSString *)keyForKpId:(NSString *)kpId season:(NSInteger)season episode:(NSString *)episode {
    NSString *ep = (episode.length > 0) ? episode : @"0";
    return [NSString stringWithFormat:@"%@_s%ld_e%@", kpId ?: @"", (long)MAX(0, season), ep];
}

+ (NSString *)formatBytes:(long long)bytes {
    if (bytes <= 0) return @"0 МБ";
    double mb = (double)bytes / (1024.0 * 1024.0);
    if (mb >= 1024.0) {
        return [NSString stringWithFormat:@"%.2f ГБ", mb / 1024.0];
    }
    return [NSString stringWithFormat:@"%.0f МБ", MAX(1.0, mb)];
}

- (NSString *)downloadsDirectory {
    NSArray<NSString *> *paths = NSSearchPathForDirectoriesInDomains(NSDocumentDirectory, NSUserDomainMask, YES);
    NSString *docs = paths.firstObject ?: NSTemporaryDirectory();
    NSString *dir = [docs stringByAppendingPathComponent:@"OfflineDownloads"];
    [[NSFileManager defaultManager] createDirectoryAtPath:dir withIntermediateDirectories:YES attributes:nil error:nil];
    return dir;
}

- (NSString *)indexFilePath {
    return [[self downloadsDirectory] stringByAppendingPathComponent:@"downloads_index.json"];
}

- (instancetype)init {
    self = [super init];
    if (self) {
        _itemsByKey = [NSMutableDictionary dictionary];
        _taskIdToKey = [NSMutableDictionary dictionary];
        _tasksByKey = [NSMutableDictionary dictionary];

        NSURLSessionConfiguration *cfg = [NSURLSessionConfiguration defaultSessionConfiguration];
        cfg.HTTPAdditionalHeaders = @{ @"User-Agent": kMVChromeUserAgent };
        cfg.timeoutIntervalForRequest = 30.0;
        cfg.timeoutIntervalForResource = 60.0 * 60.0 * 4.0; // up to 4 hours for large HD movies

        NSOperationQueue *q = [[NSOperationQueue alloc] init];
        q.name = @"com.alex.mauve.downloads";
        q.maxConcurrentOperationCount = 2;

        _session = [NSURLSession sessionWithConfiguration:cfg delegate:self delegateQueue:q];
        [self loadIndexFromDisk];
    }
    return self;
}

- (void)loadIndexFromDisk {
    NSData *data = [NSData dataWithContentsOfFile:[self indexFilePath]];
    if (data.length == 0) return;
    id json = [NSJSONSerialization JSONObjectWithData:data options:0 error:nil];
    if (![json isKindOfClass:[NSArray class]]) return;
    NSFileManager *fm = [NSFileManager defaultManager];
    @synchronized(self) {
        for (id raw in (NSArray *)json) {
            if (![raw isKindOfClass:[NSDictionary class]]) continue;
            MVDownloadItem *it = [[MVDownloadItem alloc] initWithDictionary:raw];
            if (it.downloadKey.length == 0) continue;
            if ([it.status isEqualToString:@"completed"]) {
                NSString *path = [self localFilePathForItem:it];
                if (![fm fileExistsAtPath:path]) continue;
            } else if ([it.status isEqualToString:@"downloading"]) {
                // Previous session interrupted before completion
                it.status = @"failed";
                it.errorMessage = @"Загрузка прервана";
            }
            self.itemsByKey[it.downloadKey] = it;
        }
    }
}

- (void)saveIndexToDisk {
    NSMutableArray<NSDictionary *> *arr = [NSMutableArray array];
    @synchronized(self) {
        for (MVDownloadItem *it in self.itemsByKey.allValues) {
            [arr addObject:[it toDictionary]];
        }
    }
    NSData *data = [NSJSONSerialization dataWithJSONObject:arr options:0 error:nil];
    if (data.length > 0) {
        [data writeToFile:[self indexFilePath] atomically:YES];
    }
}

- (void)notifyChangedThrottled:(BOOL)throttled {
    NSTimeInterval now = [[NSDate date] timeIntervalSince1970];
    if (throttled && (now - self.lastNotifyAt) < 0.45) return;
    self.lastNotifyAt = now;
    dispatch_async(dispatch_get_main_queue(), ^{
        [[NSNotificationCenter defaultCenter] postNotificationName:kMVDownloadsDidChangeNotification object:nil];
    });
}

- (NSArray<MVDownloadItem *> *)allDownloads {
    @synchronized(self) {
        NSArray<MVDownloadItem *> *all = [self.itemsByKey.allValues copy];
        return [all sortedArrayUsingComparator:^NSComparisonResult(MVDownloadItem *a, MVDownloadItem *b) {
            if (a.createdAt > b.createdAt) return NSOrderedAscending;
            if (a.createdAt < b.createdAt) return NSOrderedDescending;
            return NSOrderedSame;
        }];
    }
}

- (NSArray<MVDownloadItem *> *)completedDownloads {
    NSMutableArray<MVDownloadItem *> *out = [NSMutableArray array];
    NSFileManager *fm = [NSFileManager defaultManager];
    for (MVDownloadItem *it in [self allDownloads]) {
        if ([it.status isEqualToString:@"completed"] && [fm fileExistsAtPath:[self localFilePathForItem:it]]) {
            [out addObject:it];
        }
    }
    return [out copy];
}

- (MVDownloadItem *)downloadForKpId:(NSString *)kpId season:(NSInteger)season episode:(NSString *)episode {
    NSString *key = [MVDownloadManager keyForKpId:kpId season:season episode:episode];
    @synchronized(self) {
        return self.itemsByKey[key];
    }
}

- (NSString *)localFilePathForItem:(MVDownloadItem *)item {
    if (!item || item.fileName.length == 0) return @"";
    return [[self downloadsDirectory] stringByAppendingPathComponent:item.fileName];
}

- (NSString *)completedFilePathForKpId:(NSString *)kpId season:(NSInteger)season episode:(NSString *)episode {
    MVDownloadItem *it = [self downloadForKpId:kpId season:season episode:episode];
    if (!it || ![it.status isEqualToString:@"completed"]) return nil;
    NSString *path = [self localFilePathForItem:it];
    return [[NSFileManager defaultManager] fileExistsAtPath:path] ? path : nil;
}

- (void)startDownloadForMovie:(MVMovie *)movie
                       season:(NSInteger)season
                      episode:(NSString *)episode
                          url:(NSString *)mp4Url
                      quality:(NSInteger)quality
                    audioName:(NSString *)audioName {
    NSURL *url = [NSURL URLWithString:mp4Url ?: @""];
    if (!url || movie.kpId.length == 0) return;

    NSString *key = [MVDownloadManager keyForKpId:movie.kpId season:season episode:episode];
    [self cancelDownloadForKey:key];

    MVDownloadItem *item = [[MVDownloadItem alloc] init];
    item.downloadKey = key;
    item.kpId = movie.kpId;
    item.title = movie.title.length > 0 ? movie.title : [NSString stringWithFormat:@"Фильм #%@", movie.kpId];
    item.posterUrl = movie.posterUrl ?: @"";
    item.season = MAX(0, season);
    item.episode = (episode.length > 0) ? episode : @"0";
    item.quality = quality > 0 ? quality : 720;
    item.audioName = audioName ?: @"";
    item.fileName = [NSString stringWithFormat:@"%@.mp4", key];
    item.status = @"downloading";
    item.progress = 0.0;
    item.downloadedBytes = 0;
    item.totalBytes = 0;
    item.createdAt = [[NSDate date] timeIntervalSince1970] * 1000.0;
    item.errorMessage = @"";

    NSMutableURLRequest *req = [NSMutableURLRequest requestWithURL:url];
    [req setValue:kMVChromeUserAgent forHTTPHeaderField:@"User-Agent"];
    if ([url.host.lowercaseString rangeOfString:@"obrut.show"].location != NSNotFound ||
        [url.host.lowercaseString rangeOfString:@"superdupercdn"].location != NSNotFound) {
        [req setValue:@"https://obrut.show/" forHTTPHeaderField:@"Referer"];
    }

    NSURLSessionDownloadTask *task = [self.session downloadTaskWithRequest:req];
    @synchronized(self) {
        self.itemsByKey[key] = item;
        self.taskIdToKey[@(task.taskIdentifier)] = key;
        self.tasksByKey[key] = task;
    }
    [self saveIndexToDisk];
    [self notifyChangedThrottled:NO];
    MVLog(@"DownloadManager: started %@ (%ldp) -> %@", key, (long)item.quality, mp4Url);
    [task resume];
}

- (void)cancelDownloadForKey:(NSString *)downloadKey {
    if (downloadKey.length == 0) return;
    NSURLSessionDownloadTask *task = nil;
    @synchronized(self) {
        task = self.tasksByKey[downloadKey];
        if (task) {
            [self.tasksByKey removeObjectForKey:downloadKey];
            [self.taskIdToKey removeObjectForKey:@(task.taskIdentifier)];
        }
        MVDownloadItem *it = self.itemsByKey[downloadKey];
        if (it && [it.status isEqualToString:@"downloading"]) {
            [self.itemsByKey removeObjectForKey:downloadKey];
        }
    }
    [task cancel];
    [self saveIndexToDisk];
    [self notifyChangedThrottled:NO];
}

- (void)deleteDownloadForKey:(NSString *)downloadKey {
    if (downloadKey.length == 0) return;
    [self cancelDownloadForKey:downloadKey];
    NSString *path = nil;
    @synchronized(self) {
        MVDownloadItem *it = self.itemsByKey[downloadKey];
        if (it) {
            path = [self localFilePathForItem:it];
            [self.itemsByKey removeObjectForKey:downloadKey];
        }
    }
    if (path.length > 0) {
        [[NSFileManager defaultManager] removeItemAtPath:path error:nil];
    }
    [self saveIndexToDisk];
    [self notifyChangedThrottled:NO];
}

#pragma mark - NSURLSessionDownloadDelegate

- (void)URLSession:(NSURLSession *)session
didReceiveChallenge:(NSURLAuthenticationChallenge *)challenge
 completionHandler:(void (^)(NSURLSessionAuthChallengeDisposition, NSURLCredential *))completionHandler {
    (void)session;
    if ([challenge.protectionSpace.authenticationMethod isEqualToString:NSURLAuthenticationMethodServerTrust] &&
        challenge.protectionSpace.serverTrust != NULL) {
        NSURLCredential *cred = [NSURLCredential credentialForTrust:challenge.protectionSpace.serverTrust];
        completionHandler(NSURLSessionAuthChallengeUseCredential, cred);
        return;
    }
    completionHandler(NSURLSessionAuthChallengePerformDefaultHandling, nil);
}

- (void)URLSession:(NSURLSession *)session
              task:(NSURLSessionTask *)task
didReceiveChallenge:(NSURLAuthenticationChallenge *)challenge
 completionHandler:(void (^)(NSURLSessionAuthChallengeDisposition, NSURLCredential *))completionHandler {
    (void)session;
    (void)task;
    if ([challenge.protectionSpace.authenticationMethod isEqualToString:NSURLAuthenticationMethodServerTrust] &&
        challenge.protectionSpace.serverTrust != NULL) {
        NSURLCredential *cred = [NSURLCredential credentialForTrust:challenge.protectionSpace.serverTrust];
        completionHandler(NSURLSessionAuthChallengeUseCredential, cred);
        return;
    }
    completionHandler(NSURLSessionAuthChallengePerformDefaultHandling, nil);
}

- (void)URLSession:(NSURLSession *)session
      downloadTask:(NSURLSessionDownloadTask *)downloadTask
      didWriteData:(int64_t)bytesWritten
 totalBytesWritten:(int64_t)totalBytesWritten
totalBytesExpectedToWrite:(int64_t)totalBytesExpectedToWrite {
    (void)session;
    (void)bytesWritten;
    @synchronized(self) {
        NSString *key = self.taskIdToKey[@(downloadTask.taskIdentifier)];
        MVDownloadItem *it = key ? self.itemsByKey[key] : nil;
        if (!it) return;
        it.downloadedBytes = totalBytesWritten;
        it.totalBytes = MAX(0, totalBytesExpectedToWrite);
        if (totalBytesExpectedToWrite > 0) {
            it.progress = MIN(1.0, MAX(0.0, (double)totalBytesWritten / (double)totalBytesExpectedToWrite));
        }
    }
    [self notifyChangedThrottled:YES];
}

- (void)URLSession:(NSURLSession *)session
      downloadTask:(NSURLSessionDownloadTask *)downloadTask
didFinishDownloadingToURL:(NSURL *)location {
    (void)session;
    NSString *key = nil;
    MVDownloadItem *it = nil;
    @synchronized(self) {
        key = self.taskIdToKey[@(downloadTask.taskIdentifier)];
        it = key ? self.itemsByKey[key] : nil;
    }
    if (!it || !location) return;

    NSHTTPURLResponse *httpResp = [downloadTask.response isKindOfClass:[NSHTTPURLResponse class]]
        ? (NSHTTPURLResponse *)downloadTask.response
        : nil;
    if (httpResp && httpResp.statusCode >= 400) {
        @synchronized(self) {
            it.status = @"failed";
            it.errorMessage = [NSString stringWithFormat:@"HTTP %ld", (long)httpResp.statusCode];
        }
        [self saveIndexToDisk];
        [self notifyChangedThrottled:NO];
        return;
    }

    NSString *destPath = [self localFilePathForItem:it];
    NSFileManager *fm = [NSFileManager defaultManager];
    [fm removeItemAtPath:destPath error:nil];
    NSError *moveErr = nil;
    BOOL moved = [fm moveItemAtURL:location toURL:[NSURL fileURLWithPath:destPath] error:&moveErr];
    NSDictionary *attrs = moved ? [fm attributesOfItemAtPath:destPath error:nil] : nil;
    long long fsize = [attrs[NSFileSize] longLongValue];

    @synchronized(self) {
        if (moved && fsize > 100000LL) {
            it.status = @"completed";
            it.progress = 1.0;
            it.downloadedBytes = fsize;
            it.totalBytes = fsize;
            it.errorMessage = @"";
            MVLog(@"DownloadManager: completed %@ (%@)", key, [MVDownloadManager formatBytes:fsize]);
        } else {
            [fm removeItemAtPath:destPath error:nil];
            it.status = @"failed";
            it.errorMessage = moveErr.localizedDescription ?: @"Файл повреждён";
            MVLog(@"DownloadManager: failed move %@ err=%@", key, it.errorMessage);
        }
        [self.taskIdToKey removeObjectForKey:@(downloadTask.taskIdentifier)];
        if (key) [self.tasksByKey removeObjectForKey:key];
    }
    [self saveIndexToDisk];
    [self notifyChangedThrottled:NO];
}

- (void)URLSession:(NSURLSession *)session
              task:(NSURLSessionTask *)task
didCompleteWithError:(NSError *)error {
    (void)session;
    if (!error) return;
    @synchronized(self) {
        NSString *key = self.taskIdToKey[@(task.taskIdentifier)];
        [self.taskIdToKey removeObjectForKey:@(task.taskIdentifier)];
        if (key) [self.tasksByKey removeObjectForKey:key];
        MVDownloadItem *it = key ? self.itemsByKey[key] : nil;
        if (it && error.code != NSURLErrorCancelled && ![it.status isEqualToString:@"completed"]) {
            it.status = @"failed";
            it.errorMessage = error.localizedDescription ?: @"Ошибка сети";
            MVLog(@"DownloadManager: network error %@ -> %@", key, it.errorMessage);
        }
    }
    [self saveIndexToDisk];
    [self notifyChangedThrottled:NO];
}

@end
