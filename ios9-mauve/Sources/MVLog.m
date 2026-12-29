#import "MVLog.h"

static const unsigned long long kMVMaxLogBytes = 512ULL * 1024ULL;
static const NSUInteger kMVKeepLogBytes = 256U * 1024U;

static dispatch_queue_t MVLogQueue(void) {
    static dispatch_queue_t q = nil;
    static dispatch_once_t onceToken;
    dispatch_once(&onceToken, ^{
        q = dispatch_queue_create("com.alex.mauve.log", DISPATCH_QUEUE_SERIAL);
    });
    return q;
}

static NSDateFormatter *MVLogDateFormatter(void) {
    static NSDateFormatter *fmt = nil;
    static dispatch_once_t onceToken;
    dispatch_once(&onceToken, ^{
        fmt = [[NSDateFormatter alloc] init];
        fmt.locale = [NSLocale localeWithLocaleIdentifier:@"en_US_POSIX"];
        fmt.dateFormat = @"HH:mm:ss.SSS";
    });
    return fmt;
}

@implementation MVLogger

+ (NSString *)logDirectoryPath {
    return [[NSHomeDirectory() stringByAppendingPathComponent:@"Library/Logs"] stringByAppendingPathComponent:@"Mauve"];
}

+ (NSString *)logFilePath {
    return [[self logDirectoryPath] stringByAppendingPathComponent:@"mauve.log"];
}

+ (void)appendLine:(NSString *)line {
    dispatch_async(MVLogQueue(), ^{
        NSFileManager *fm = [NSFileManager defaultManager];
        NSString *dir = [self logDirectoryPath];
        if (![fm fileExistsAtPath:dir]) {
            [fm createDirectoryAtPath:dir withIntermediateDirectories:YES attributes:nil error:nil];
        }
        NSString *path = [self logFilePath];
        if ([fm fileExistsAtPath:path]) {
            NSDictionary *attrs = [fm attributesOfItemAtPath:path error:nil];
            unsigned long long size = [attrs fileSize];
            if (size >= kMVMaxLogBytes) {
                NSData *existing = [NSData dataWithContentsOfFile:path];
                if (existing.length > kMVKeepLogBytes) {
                    NSData *tail = [existing subdataWithRange:NSMakeRange(existing.length - kMVKeepLogBytes, kMVKeepLogBytes)];
                    [tail writeToFile:path atomically:YES];
                } else {
                    [@"" writeToFile:path atomically:YES encoding:NSUTF8StringEncoding error:nil];
                }
            }
        }
        NSString *entry = [NSString stringWithFormat:@"[%@] %@\n", [MVLogDateFormatter() stringFromDate:[NSDate date]], line];
        NSData *data = [entry dataUsingEncoding:NSUTF8StringEncoding];
        if (!data) return;

        if (![fm fileExistsAtPath:path]) {
            [data writeToFile:path atomically:YES];
        } else {
            NSFileHandle *fh = [NSFileHandle fileHandleForWritingAtPath:path];
            if (fh) {
                @try {
                    [fh seekToEndOfFile];
                    [fh writeData:data];
                } @catch (NSException *ex) {
                    (void)ex;
                } @finally {
                    [fh closeFile];
                }
            }
        }
    });
}

+ (NSString *)readLogText {
    __block NSString *result = @"";
    dispatch_sync(MVLogQueue(), ^{
        NSString *path = [self logFilePath];
        NSData *data = [NSData dataWithContentsOfFile:path];
        if (data.length > 0) {
            NSString *str = [[NSString alloc] initWithData:data encoding:NSUTF8StringEncoding];
            if (str) result = str;
        }
    });
    return result;
}

+ (void)clearLog {
    dispatch_sync(MVLogQueue(), ^{
        NSString *path = [self logFilePath];
        [@"" writeToFile:path atomically:YES encoding:NSUTF8StringEncoding error:nil];
    });
}

@end

void MVLog(NSString *format, ...) {
    if (!format) return;
    va_list args;
    va_start(args, format);
    NSString *msg = [[NSString alloc] initWithFormat:format arguments:args];
    va_end(args);

    NSLog(@"[Mauve] %@", msg);
    [MVLogger appendLine:msg];
}
