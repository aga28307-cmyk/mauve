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

static NSData *MVUtf8SafeTailData(NSData *existing, NSUInteger keepBytes) {
    if (existing.length <= keepBytes) return existing;
    const uint8_t *bytes = (const uint8_t *)existing.bytes;
    NSUInteger len = existing.length;
    NSUInteger start = len - keepBytes;

    // Prefer aligning to the next newline boundary so log entries stay intact and UTF-8 safe.
    NSUInteger nl = start;
    while (nl < len && bytes[nl] != '\n') {
        nl++;
    }
    if (nl + 1 < len) {
        start = nl + 1;
    } else {
        // Fallback: skip any UTF-8 continuation bytes (10xxxxxx)
        while (start < len && (bytes[start] & 0xC0) == 0x80) {
            start++;
        }
    }
    if (start >= len) return [NSData data];
    return [existing subdataWithRange:NSMakeRange(start, len - start)];
}

static NSString *MVDecodeLogData(NSData *data) {
    if (data.length == 0) return @"";
    NSString *str = [[NSString alloc] initWithData:data encoding:NSUTF8StringEncoding];
    if (str) return str;

    // Recover gracefully if an older log rotation left leading broken UTF-8 bytes.
    const uint8_t *bytes = (const uint8_t *)data.bytes;
    NSUInteger len = data.length;
    NSUInteger offset = 0;
    while (offset < len && offset < 16 && bytes[offset] != '\n') {
        offset++;
    }
    if (offset + 1 < len && bytes[offset] == '\n') {
        NSData *trimmed = [data subdataWithRange:NSMakeRange(offset + 1, len - offset - 1)];
        str = [[NSString alloc] initWithData:trimmed encoding:NSUTF8StringEncoding];
        if (str) return str;
    }
    return [[NSString alloc] initWithData:data encoding:NSISOLatin1StringEncoding] ?: @"";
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
                    NSData *tail = MVUtf8SafeTailData(existing, kMVKeepLogBytes);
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
        result = MVDecodeLogData(data);
    });
    return result;
}

+ (void)readLogTextWithCompletion:(void (^)(NSString *text))completion {
    dispatch_async(MVLogQueue(), ^{
        NSString *path = [self logFilePath];
        NSData *data = [NSData dataWithContentsOfFile:path];
        NSString *result = MVDecodeLogData(data);
        if (completion) {
            dispatch_async(dispatch_get_main_queue(), ^{
                completion(result);
            });
        }
    });
}

+ (void)clearLog {
    dispatch_sync(MVLogQueue(), ^{
        NSString *path = [self logFilePath];
        [@"" writeToFile:path atomically:YES encoding:NSUTF8StringEncoding error:nil];
    });
}

+ (void)clearLogWithCompletion:(void (^)(void))completion {
    dispatch_async(MVLogQueue(), ^{
        NSString *path = [self logFilePath];
        [@"" writeToFile:path atomically:YES encoding:NSUTF8StringEncoding error:nil];
        if (completion) {
            dispatch_async(dispatch_get_main_queue(), ^{
                completion();
            });
        }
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
