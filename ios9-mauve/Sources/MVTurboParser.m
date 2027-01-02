#import "MVTurboParser.h"
#import "MVLog.h"

@implementation MVTurboParser

+ (NSString *)extractRawPlayerPayloadFromHTML:(NSString *)html outArgRange:(NSRange *)outArgRange {
    if (html.length == 0) return nil;
    NSRegularExpression *re = [NSRegularExpression regularExpressionWithPattern:@"new\\s+Player\\s*\\(\\s*[\"']([^\"']+)[\"']"
                                                                        options:0
                                                                          error:nil];
    NSTextCheckingResult *m = [re firstMatchInString:html options:0 range:NSMakeRange(0, html.length)];
    if (!m || m.numberOfRanges < 2) return nil;
    NSRange r = [m rangeAtIndex:1];
    if (outArgRange) *outArgRange = r;
    return [html substringWithRange:r];
}

+ (NSDictionary *)decodePayloadString:(NSString *)raw outPrefix:(NSString **)outPrefix {
    if (raw.length < 16) return nil;
    NSRange eyjRange = [raw rangeOfString:@"eyJ"];
    if (eyjRange.location == NSNotFound) return nil;

    if (outPrefix) {
        *outPrefix = [raw substringToIndex:eyjRange.location];
    }

    NSString *body = [raw substringFromIndex:eyjRange.location];
    NSRegularExpression *saltRe = [NSRegularExpression regularExpressionWithPattern:@"//[A-Za-z0-9+/]{4,24}=+"
                                                                            options:0
                                                                              error:nil];
    NSString *clean = [saltRe stringByReplacingMatchesInString:body
                                                       options:0
                                                         range:NSMakeRange(0, body.length)
                                                  withTemplate:@""];
    clean = [[clean componentsSeparatedByCharactersInSet:[NSCharacterSet whitespaceAndNewlineCharacterSet]] componentsJoinedByString:@""];
    if (clean.length == 0) return nil;

    NSUInteger rem = clean.length % 4;
    if (rem == 2) clean = [clean stringByAppendingString:@"=="];
    else if (rem == 3) clean = [clean stringByAppendingString:@"="];

    NSData *decoded = [[NSData alloc] initWithBase64EncodedString:clean
                                                          options:NSDataBase64DecodingIgnoreUnknownCharacters];
    if (decoded.length == 0) return nil;

    id obj = [NSJSONSerialization JSONObjectWithData:decoded options:0 error:nil];
    if (![obj isKindOfClass:[NSDictionary class]]) return nil;
    return (NSDictionary *)obj;
}

+ (NSString *)extractHlsUrlFromFileString:(NSString *)fileStr {
    if (![fileStr isKindOfClass:[NSString class]] || fileStr.length == 0) return @"";
    NSString *s = [fileStr stringByReplacingOccurrencesOfString:@"\\/" withString:@"/"];

    NSRegularExpression *autoRe = [NSRegularExpression regularExpressionWithPattern:@"\\[Auto\\]((?:https?:)?//[^\\s,\"'<>]+\\.m3u8[^\\s,\"'<>]*)"
                                                                            options:NSRegularExpressionCaseInsensitive
                                                                              error:nil];
    NSTextCheckingResult *am = [autoRe firstMatchInString:s options:0 range:NSMakeRange(0, s.length)];
    if (am && am.numberOfRanges >= 2) {
        NSString *u = [s substringWithRange:[am rangeAtIndex:1]];
        return [u hasPrefix:@"//"] ? [@"https:" stringByAppendingString:u] : u;
    }

    NSRegularExpression *anyRe = [NSRegularExpression regularExpressionWithPattern:@"((?:https?:)?//[^\\s,\"'<>\\]]+\\.m3u8[^\\s,\"'<>]*)"
                                                                           options:NSRegularExpressionCaseInsensitive
                                                                             error:nil];
    NSTextCheckingResult *m = [anyRe firstMatchInString:s options:0 range:NSMakeRange(0, s.length)];
    if (m && m.numberOfRanges >= 2) {
        NSString *u = [s substringWithRange:[m rangeAtIndex:1]];
        return [u hasPrefix:@"//"] ? [@"https:" stringByAppendingString:u] : u;
    }
    return @"";
}

+ (NSDictionary<NSNumber *, NSString *> *)extractMp4MapFromFileString:(NSString *)fileStr {
    NSMutableDictionary<NSNumber *, NSString *> *map = [NSMutableDictionary dictionary];
    if (![fileStr isKindOfClass:[NSString class]] || fileStr.length == 0) return @{};
    NSString *s = [fileStr stringByReplacingOccurrencesOfString:@"\\/" withString:@"/"];

    NSRegularExpression *re = [NSRegularExpression regularExpressionWithPattern:@"\\[(\\d{3,4})p\\]((?:https?:)?//[^\\s,\"'<>\\]]+\\.mp4[^\\s,\"'<>\\]]*)"
                                                                        options:NSRegularExpressionCaseInsensitive
                                                                          error:nil];
    NSArray<NSTextCheckingResult *> *matches = [re matchesInString:s options:0 range:NSMakeRange(0, s.length)];
    for (NSTextCheckingResult *m in matches) {
        if (m.numberOfRanges < 3) continue;
        NSInteger q = [[s substringWithRange:[m rangeAtIndex:1]] integerValue];
        NSString *u = [s substringWithRange:[m rangeAtIndex:2]];
        if ([u hasPrefix:@"//"]) u = [@"https:" stringByAppendingString:u];
        if (q > 0 && u.length > 0) {
            map[@(q)] = u;
        }
    }
    return [map copy];
}

+ (NSString *)cleanDubTitle:(id)rawTitle fallbackIndex:(NSUInteger)idx {
    if ([rawTitle isKindOfClass:[NSString class]]) {
        NSString *t = [(NSString *)rawTitle stringByTrimmingCharactersInSet:[NSCharacterSet whitespaceAndNewlineCharacterSet]];
        if (t.length > 0) return t;
    }
    return [NSString stringWithFormat:@"Озвучка %lu", (unsigned long)(idx + 1)];
}

+ (NSInteger)extractNumberFromTitle:(NSString *)title fallback:(NSInteger)fallback {
    if (![title isKindOfClass:[NSString class]] || title.length == 0) return fallback;
    NSRegularExpression *re = [NSRegularExpression regularExpressionWithPattern:@"(\\d+)" options:0 error:nil];
    NSTextCheckingResult *m = [re firstMatchInString:title options:0 range:NSMakeRange(0, title.length)];
    if (m && m.numberOfRanges >= 2) {
        NSInteger n = [[title substringWithRange:[m rangeAtIndex:1]] integerValue];
        if (n > 0) return n;
    }
    return fallback;
}

+ (NSInteger)safeInt:(id)v {
    if ([v isKindOfClass:[NSNumber class]]) return [(NSNumber *)v integerValue];
    if ([v isKindOfClass:[NSString class]]) return [(NSString *)v integerValue];
    return 0;
}

+ (MVSources *)parseHTML:(NSString *)html {
    NSRange argRange = NSMakeRange(NSNotFound, 0);
    NSString *raw = [self extractRawPlayerPayloadFromHTML:html outArgRange:&argRange];
    if (raw.length == 0) return nil;

    NSDictionary *config = [self decodePayloadString:raw outPrefix:nil];
    if (!config) {
        MVLog(@"TurboParser: failed to decode Player payload");
        return nil;
    }

    id fileField = config[@"file"];
    if ([fileField isKindOfClass:[NSString class]]) {
        NSString *hls = [self extractHlsUrlFromFileString:(NSString *)fileField];
        NSDictionary<NSNumber *, NSString *> *mp4s = [self extractMp4MapFromFileString:(NSString *)fileField];
        if (hls.length == 0 && mp4s.count == 0) return nil;
        MVSources *src = [[MVSources alloc] init];
        src.providerName = @"Turbo";
        src.kind = @"movie";
        src.movieRawHls = hls;
        src.movieAudioNames = @[@"Основная"];
        src.movieAudioHlsUrls = hls.length > 0 ? @[hls] : @[];
        src.movieAudioMp4Maps = @[mp4s];
        MVLog(@"TurboParser: parsed direct single-stream movie (hls=%d mp4=%lu)", hls.length > 0, (unsigned long)mp4s.count);
        return src;
    }

    if (![fileField isKindOfClass:[NSArray class]]) return nil;
    NSArray *items = (NSArray *)fileField;
    if (items.count == 0) return nil;

    BOOL hasFolders = NO;
    for (id it in items) {
        if ([it isKindOfClass:[NSDictionary class]] && [it[@"folder"] isKindOfClass:[NSArray class]]) {
            hasFolders = YES;
            break;
        }
    }

    if (!hasFolders) {
        NSMutableArray<NSString *> *audioNames = [NSMutableArray array];
        NSMutableArray<NSString *> *audioUrls = [NSMutableArray array];
        NSMutableArray<NSDictionary<NSNumber *, NSString *> *> *audioMp4Maps = [NSMutableArray array];
        for (NSUInteger i = 0; i < items.count; i++) {
            id it = items[i];
            if (![it isKindOfClass:[NSDictionary class]]) continue;
            NSString *hls = [self extractHlsUrlFromFileString:it[@"file"]];
            NSDictionary<NSNumber *, NSString *> *mp4s = [self extractMp4MapFromFileString:it[@"file"]];
            if (hls.length == 0 && mp4s.count == 0) continue;
            [audioNames addObject:[self cleanDubTitle:it[@"title"] fallbackIndex:audioNames.count]];
            [audioUrls addObject:hls ?: @""];
            [audioMp4Maps addObject:mp4s ?: @{}];
        }
        if (audioNames.count == 0) return nil;

        MVSources *src = [[MVSources alloc] init];
        src.providerName = @"Turbo";
        src.kind = @"movie";
        src.movieRawHls = audioUrls.firstObject ?: @"";
        src.movieAudioNames = [audioNames copy];
        src.movieAudioHlsUrls = [audioUrls copy];
        src.movieAudioMp4Maps = [audioMp4Maps copy];
        MVLog(@"TurboParser: parsed movie with %lu dubs (HLS + MP4)", (unsigned long)audioNames.count);
        return src;
    }

    NSMutableArray<MVSeason *> *seasons = [NSMutableArray array];
    for (NSUInteger si = 0; si < items.count; si++) {
        id sObj = items[si];
        if (![sObj isKindOfClass:[NSDictionary class]]) continue;
        NSArray *epFolder = [sObj[@"folder"] isKindOfClass:[NSArray class]] ? sObj[@"folder"] : nil;
        if (epFolder.count == 0) continue;

        NSString *sTitle = [sObj[@"title"] isKindOfClass:[NSString class]] ? sObj[@"title"] : @"";
        NSInteger seasonNum = [self extractNumberFromTitle:sTitle fallback:(NSInteger)(si + 1)];

        NSMutableArray<MVEpisode *> *episodes = [NSMutableArray array];
        for (NSUInteger ei = 0; ei < epFolder.count; ei++) {
            id epObj = epFolder[ei];
            if (![epObj isKindOfClass:[NSDictionary class]]) continue;

            NSString *epTitleRaw = [epObj[@"title"] isKindOfClass:[NSString class]] ? epObj[@"title"] : @"";
            NSInteger epNum = [self extractNumberFromTitle:epTitleRaw fallback:(NSInteger)(ei + 1)];

            NSMutableArray<NSString *> *dubNames = [NSMutableArray array];
            NSMutableArray<NSString *> *dubUrls = [NSMutableArray array];
            NSMutableArray<NSDictionary<NSNumber *, NSString *> *> *dubMp4s = [NSMutableArray array];
            NSString *subTitle = @"";
            NSInteger durationSec = 0;

            if ([epObj[@"folder"] isKindOfClass:[NSArray class]]) {
                NSArray *dubs = epObj[@"folder"];
                for (NSUInteger di = 0; di < dubs.count; di++) {
                    id dObj = dubs[di];
                    if (![dObj isKindOfClass:[NSDictionary class]]) continue;
                    NSString *hls = [self extractHlsUrlFromFileString:dObj[@"file"]];
                    NSDictionary<NSNumber *, NSString *> *mp4s = [self extractMp4MapFromFileString:dObj[@"file"]];
                    if (hls.length == 0 && mp4s.count == 0) continue;
                    [dubNames addObject:[self cleanDubTitle:dObj[@"title"] fallbackIndex:dubNames.count]];
                    [dubUrls addObject:hls ?: @""];
                    [dubMp4s addObject:mp4s ?: @{}];
                    if (subTitle.length == 0 && [dObj[@"t1"] isKindOfClass:[NSString class]]) {
                        subTitle = [(NSString *)dObj[@"t1"] stringByTrimmingCharactersInSet:[NSCharacterSet whitespaceAndNewlineCharacterSet]];
                    }
                    if (durationSec <= 0) {
                        durationSec = [self safeInt:dObj[@"duration"]];
                    }
                }
            } else {
                NSString *hls = [self extractHlsUrlFromFileString:epObj[@"file"]];
                NSDictionary<NSNumber *, NSString *> *mp4s = [self extractMp4MapFromFileString:epObj[@"file"]];
                if (hls.length > 0 || mp4s.count > 0) {
                    [dubNames addObject:@"Основная"];
                    [dubUrls addObject:hls ?: @""];
                    [dubMp4s addObject:mp4s ?: @{}];
                    if ([epObj[@"t1"] isKindOfClass:[NSString class]]) {
                        subTitle = [(NSString *)epObj[@"t1"] stringByTrimmingCharactersInSet:[NSCharacterSet whitespaceAndNewlineCharacterSet]];
                    }
                    durationSec = [self safeInt:epObj[@"duration"]];
                }
            }

            if (dubNames.count == 0) continue;

            MVEpisode *ep = [[MVEpisode alloc] init];
            ep.episode = [NSString stringWithFormat:@"%ld", (long)epNum];
            ep.title = subTitle;
            ep.duration = durationSec;
            ep.rawHls = dubUrls.firstObject ?: @"";
            ep.audioNames = [dubNames copy];
            ep.audioHlsUrls = [dubUrls copy];
            ep.audioMp4Maps = [dubMp4s copy];
            [episodes addObject:ep];
        }

        if (episodes.count > 0) {
            MVSeason *s = [[MVSeason alloc] init];
            s.season = seasonNum;
            s.episodes = [episodes copy];
            [seasons addObject:s];
        }
    }

    if (seasons.count == 0) return nil;

    [seasons sortUsingComparator:^NSComparisonResult(MVSeason *a, MVSeason *b) {
        if (a.season < b.season) return NSOrderedAscending;
        if (a.season > b.season) return NSOrderedDescending;
        return NSOrderedSame;
    }];

    MVSources *src = [[MVSources alloc] init];
    src.providerName = @"Turbo";
    src.kind = @"series";
    src.seasons = [seasons copy];
    MVLog(@"TurboParser: parsed series with %lu seasons (HLS + MP4)", (unsigned long)seasons.count);
    return src;
}

+ (NSString *)sanitizeTurboHTML:(NSString *)html {
    NSRange argRange = NSMakeRange(NSNotFound, 0);
    NSString *raw = [self extractRawPlayerPayloadFromHTML:html outArgRange:&argRange];
    if (raw.length == 0 || argRange.location == NSNotFound) return html;

    NSString *prefix = nil;
    NSDictionary *config = [self decodePayloadString:raw outPrefix:&prefix];
    if (!config || !prefix) return html;

    NSMutableDictionary *clean = [config mutableCopy];
    clean[@"vast"] = @0;
    clean[@"prerolls"] = @0;
    clean[@"midrolls"] = @0;
    clean[@"preroll"] = @"";
    clean[@"midroll"] = @[];
    clean[@"postroll"] = @"";
    clean[@"vast_preroll_limit"] = @0;
    clean[@"vast_midroll_limit"] = @0;
    clean[@"yamtr"] = @0;
    clean[@"yamtrid"] = @"";

    NSData *jsonData = [NSJSONSerialization dataWithJSONObject:clean options:0 error:nil];
    if (jsonData.length == 0) return html;

    NSString *reencoded = [prefix stringByAppendingString:[jsonData base64EncodedStringWithOptions:0]];
    NSMutableString *mut = [html mutableCopy];
    [mut replaceCharactersInRange:argRange withString:reencoded];
    MVLog(@"TurboParser: stripped VAST/preroll/midroll config from Turbo HTML");
    return [mut copy];
}

@end
