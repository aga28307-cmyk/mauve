#import "MVHLSRewriter.h"

@implementation MVHLSRewriter

+ (NSString *)b64urlEncode:(NSString *)str {
    NSData *data = [(str ?: @"") dataUsingEncoding:NSUTF8StringEncoding];
    NSString *b64 = [data base64EncodedStringWithOptions:0];
    b64 = [b64 stringByReplacingOccurrencesOfString:@"+" withString:@"-"];
    b64 = [b64 stringByReplacingOccurrencesOfString:@"/" withString:@"_"];
    b64 = [b64 stringByReplacingOccurrencesOfString:@"=" withString:@""];
    return b64;
}

+ (NSString *)b64urlDecode:(NSString *)b64 {
    if (b64.length == 0) return nil;
    NSString *s = [[b64 stringByReplacingOccurrencesOfString:@"-" withString:@"+"]
                        stringByReplacingOccurrencesOfString:@"_" withString:@"/"];
    NSUInteger rem = s.length % 4;
    if (rem == 2) s = [s stringByAppendingString:@"=="];
    else if (rem == 3) s = [s stringByAppendingString:@"="];
    else if (rem == 1) return nil;

    NSData *data = [[NSData alloc] initWithBase64EncodedString:s options:NSDataBase64DecodingIgnoreUnknownCharacters];
    if (!data) return nil;
    return [[NSString alloc] initWithData:data encoding:NSUTF8StringEncoding];
}

+ (NSString *)sanitizeExtFromPath:(NSString *)path {
    NSRegularExpression *re = [NSRegularExpression regularExpressionWithPattern:@"(\\.[a-zA-Z0-9]{1,5})$" options:0 error:nil];
    NSTextCheckingResult *m = [re firstMatchInString:path ?: @"" options:0 range:NSMakeRange(0, path.length)];
    if (m && m.numberOfRanges >= 2) {
        return [[path substringWithRange:[m rangeAtIndex:1]] lowercaseString];
    }
    return @".ts";
}

+ (NSString *)rewriteURI:(NSString *)rawURI base:(NSURL *)baseURL {
    if (rawURI.length == 0) return rawURI ?: @"";
    NSURL *resolved = [NSURL URLWithString:rawURI relativeToURL:baseURL];
    NSString *abs = resolved.absoluteString;
    if (abs.length == 0) return rawURI;

    NSString *scheme = [resolved.scheme lowercaseString];
    if (![scheme isEqualToString:@"http"] && ![scheme isEqualToString:@"https"]) {
        return rawURI;
    }

    NSString *pathLower = [resolved.path lowercaseString];
    if ([pathLower hasSuffix:@".m3u8"]) {
        return [NSString stringWithFormat:@"/hls/pl/%@.m3u8", [self b64urlEncode:abs]];
    }
    NSString *ext = [self sanitizeExtFromPath:resolved.path];
    return [NSString stringWithFormat:@"/hls/seg/%@%@", [self b64urlEncode:abs], ext];
}

+ (NSString *)rewriteURIAttributesInLine:(NSString *)line base:(NSURL *)baseURL {
    NSRegularExpression *re = [NSRegularExpression regularExpressionWithPattern:@"URI=\"([^\"]+)\"" options:0 error:nil];
    NSArray<NSTextCheckingResult *> *matches = [re matchesInString:line options:0 range:NSMakeRange(0, line.length)];
    if (matches.count == 0) return line;

    NSMutableString *out = [line mutableCopy];
    for (NSInteger i = (NSInteger)matches.count - 1; i >= 0; i--) {
        NSTextCheckingResult *m = matches[i];
        NSString *uri = [line substringWithRange:[m rangeAtIndex:1]];
        NSString *rewritten = [self rewriteURI:uri base:baseURL];
        NSString *rep = [NSString stringWithFormat:@"URI=\"%@\"", rewritten];
        [out replaceCharactersInRange:m.range withString:rep];
    }
    return out;
}

+ (NSString *)sanitizeHLSName:(NSString *)name {
    NSString *s = [name ?: @"" stringByReplacingOccurrencesOfString:@"\r" withString:@" "];
    s = [s stringByReplacingOccurrencesOfString:@"\n" withString:@" "];
    s = [s stringByReplacingOccurrencesOfString:@"\"" withString:@"'"];
    return [s stringByTrimmingCharactersInSet:[NSCharacterSet whitespaceAndNewlineCharacterSet]];
}

+ (NSString *)setAttribute:(NSString *)key value:(NSString *)value inLine:(NSString *)line {
    NSString *pattern = [NSString stringWithFormat:@"\\b%@=(?:\"[^\"]*\"|[^,]*)", [NSRegularExpression escapedPatternForString:key]];
    NSRegularExpression *re = [NSRegularExpression regularExpressionWithPattern:pattern options:0 error:nil];
    NSTextCheckingResult *m = [re firstMatchInString:line options:0 range:NSMakeRange(0, line.length)];
    NSString *pair = [NSString stringWithFormat:@"%@=%@", key, value];
    if (m) {
        return [line stringByReplacingCharactersInRange:m.range withString:pair];
    }
    return [NSString stringWithFormat:@"%@,%@", line, pair];
}

+ (NSInteger)resolutionHeightInLine:(NSString *)line {
    NSRegularExpression *re = [NSRegularExpression regularExpressionWithPattern:@"RESOLUTION=\\d+x(\\d+)"
                                                                        options:NSRegularExpressionCaseInsensitive
                                                                          error:nil];
    NSTextCheckingResult *m = [re firstMatchInString:line options:0 range:NSMakeRange(0, line.length)];
    if (m && m.numberOfRanges >= 2) {
        return [[line substringWithRange:[m rangeAtIndex:1]] integerValue];
    }
    return 0;
}

+ (NSInteger)audioIndexInMediaLine:(NSString *)line {
    NSRegularExpression *uriRe = [NSRegularExpression regularExpressionWithPattern:@"URI=\"([^\"]+)\"" options:0 error:nil];
    NSTextCheckingResult *um = [uriRe firstMatchInString:line options:0 range:NSMakeRange(0, line.length)];
    if (!um || um.numberOfRanges < 2) return -1;
    NSString *uri = [line substringWithRange:[um rangeAtIndex:1]];
    NSRegularExpression *idxRe = [NSRegularExpression regularExpressionWithPattern:@"index-a(\\d+)"
                                                                           options:NSRegularExpressionCaseInsensitive
                                                                             error:nil];
    NSTextCheckingResult *im = [idxRe firstMatchInString:uri options:0 range:NSMakeRange(0, uri.length)];
    if (!im || im.numberOfRanges < 2) return -1;
    NSInteger oneBased = [[uri substringWithRange:[im rangeAtIndex:1]] integerValue];
    return oneBased - 1;
}

+ (long long)bandwidthInLine:(NSString *)line {
    NSRegularExpression *re = [NSRegularExpression regularExpressionWithPattern:@"(?:AVERAGE-)?BANDWIDTH=(\\d+)"
                                                                        options:NSRegularExpressionCaseInsensitive
                                                                          error:nil];
    NSTextCheckingResult *m = [re firstMatchInString:line options:0 range:NSMakeRange(0, line.length)];
    if (m && m.numberOfRanges >= 2) {
        return [[line substringWithRange:[m rangeAtIndex:1]] longLongValue];
    }
    return 0;
}

+ (double)frameRateInLine:(NSString *)line {
    NSRegularExpression *re = [NSRegularExpression regularExpressionWithPattern:@"FRAME-RATE=([0-9.]+)"
                                                                        options:NSRegularExpressionCaseInsensitive
                                                                          error:nil];
    NSTextCheckingResult *m = [re firstMatchInString:line options:0 range:NSMakeRange(0, line.length)];
    if (m && m.numberOfRanges >= 2) {
        return [[line substringWithRange:[m rangeAtIndex:1]] doubleValue];
    }
    return 0.0;
}

+ (BOOL)isUnsupportedOnIOS9Line:(NSString *)line {
    NSString *lower = [line lowercaseString];
    // iOS 9 / Apple A5 hardware decoder does not support HEVC, AV1, VP9, Dolby Vision, or HDR (#67, #69)
    NSArray<NSString *> *badTokens = @[
        @"hvc1", @"hev1", @"dvh1", @"dvhe", @"av01", @"vp09",
        @"video-range=pq", @"video-range=hlg"
    ];
    for (NSString *tok in badTokens) {
        if ([lower rangeOfString:tok].location != NSNotFound) return YES;
    }
    return NO;
}

+ (NSString *)rewriteMaster:(NSString *)text
                   upstream:(NSURL *)upstreamURL
                 audioNames:(NSArray<NSString *> *)audioNames
                 audioIndex:(NSInteger)audioIndex
                  maxHeight:(NSInteger)maxHeight {
    NSArray<NSString *> *rawLines = [text componentsSeparatedByCharactersInSet:[NSCharacterSet newlineCharacterSet]];

    // Pass 1: collect header/media lines and structured variants so we can filter HEVC/HDR/60fps
    // and prioritize the optimal Apple A5 H.264 720p@30fps stream first (#67, #69).
    NSMutableSet<NSNumber *> *seenAudio = [NSMutableSet set];
    NSMutableArray<NSString *> *headerLines = [NSMutableArray arrayWithCapacity:rawLines.count];
    NSMutableArray<NSDictionary *> *variants = [NSMutableArray array];

    for (NSUInteger i = 0; i < rawLines.count; i++) {
        NSString *line = [rawLines[i] stringByTrimmingCharactersInSet:[NSCharacterSet whitespaceAndNewlineCharacterSet]];
        if (line.length == 0) continue;
        if ([line hasPrefix:@"#EXT-X-I-FRAME-STREAM-INF:"]) continue;

        if ([line hasPrefix:@"#EXT-X-STREAM-INF:"]) {
            NSString *uriLine = nil;
            while (i + 1 < rawLines.count) {
                i++;
                NSString *cand = [rawLines[i] stringByTrimmingCharactersInSet:[NSCharacterSet whitespaceAndNewlineCharacterSet]];
                if (cand.length == 0) continue;
                uriLine = cand;
                break;
            }
            if (uriLine.length > 0 && ![uriLine hasPrefix:@"#"]) {
                NSInteger h = [self resolutionHeightInLine:line];
                long long bw = [self bandwidthInLine:line];
                double fps = [self frameRateInLine:line];
                BOOL unsupported = [self isUnsupportedOnIOS9Line:line];
                [variants addObject:@{
                    @"inf": line,
                    @"uri": uriLine,
                    @"h": @(h),
                    @"bw": @(bw),
                    @"fps": @(fps),
                    @"unsupported": @(unsupported)
                }];
            }
            continue;
        }

        if ([line hasPrefix:@"#EXT-X-MEDIA:"] && [line rangeOfString:@"TYPE=AUDIO" options:NSCaseInsensitiveSearch].location != NSNotFound) {
            NSInteger idx = [self audioIndexInMediaLine:line];
            if (idx >= 0) [seenAudio addObject:@(idx)];
        }
        [headerLines addObject:line];
    }

    NSInteger effectiveAudio = (seenAudio.count == 0 || [seenAudio containsObject:@(audioIndex)]) ? audioIndex : 0;
    NSInteger effectiveMaxH = (maxHeight > 0) ? maxHeight : 720;

    // Filter variants for iOS 9 / A5 hardware decoder safety (#67, #69)
    NSMutableArray<NSDictionary *> *compatible = [NSMutableArray array];
    for (NSDictionary *v in variants) {
        if ([v[@"unsupported"] boolValue]) continue;
        [compatible addObject:v];
    }
    if (compatible.count == 0) {
        [compatible addObjectsFromArray:variants];
    }

    // Prefer <= effectiveMaxH and <= 31 fps and <= 4.5 Mbps on Apple A5
    NSMutableArray<NSDictionary *> *filtered = [NSMutableArray array];
    for (NSDictionary *v in compatible) {
        NSInteger h = [v[@"h"] integerValue];
        double fps = [v[@"fps"] doubleValue];
        long long bw = [v[@"bw"] longLongValue];
        if (effectiveMaxH > 0 && h > effectiveMaxH) continue;
        if (fps > 31.0) continue;
        if (effectiveMaxH <= 720 && bw > 4500000LL) continue;
        [filtered addObject:v];
    }
    if (filtered.count == 0 && compatible.count > 0) {
        // Fallback: pick the gentlest compatible variant (lowest height, then lowest bandwidth)
        NSArray<NSDictionary *> *sortedGentle = [compatible sortedArrayUsingComparator:^NSComparisonResult(NSDictionary *a, NSDictionary *b) {
            NSInteger ha = [a[@"h"] integerValue];
            NSInteger hb = [b[@"h"] integerValue];
            if (ha != hb) {
                if (ha == 0) return NSOrderedDescending;
                if (hb == 0) return NSOrderedAscending;
                return (ha < hb) ? NSOrderedAscending : NSOrderedDescending;
            }
            long long ba = [a[@"bw"] longLongValue];
            long long bb = [b[@"bw"] longLongValue];
            if (ba == bb) return NSOrderedSame;
            return (ba < bb) ? NSOrderedAscending : NSOrderedDescending;
        }];
        [filtered addObject:sortedGentle.firstObject];
    }

    // Put the optimal A5 variant FIRST so AVPlayer begins buffering immediately without ABR stutter
    [filtered sortUsingComparator:^NSComparisonResult(NSDictionary *a, NSDictionary *b) {
        NSInteger ha = [a[@"h"] integerValue];
        NSInteger hb = [b[@"h"] integerValue];
        // Closest to effectiveMaxH (e.g. 720p) wins, tie-break by moderate bitrate (1.5-3.5 Mbps)
        NSInteger da = (ha > 0) ? labs(effectiveMaxH - ha) : 9999;
        NSInteger db = (hb > 0) ? labs(effectiveMaxH - hb) : 9999;
        if (da != db) return (da < db) ? NSOrderedAscending : NSOrderedDescending;
        long long ba = [a[@"bw"] longLongValue];
        long long bb = [b[@"bw"] longLongValue];
        long long targetBw = 2400000LL;
        long long dba = (ba > 0) ? llabs(ba - targetBw) : 99999999LL;
        long long dbb = (bb > 0) ? llabs(bb - targetBw) : 99999999LL;
        if (dba == dbb) return NSOrderedSame;
        return (dba < dbb) ? NSOrderedAscending : NSOrderedDescending;
    }];

    // Pass 2: emit rewritten header/audio lines then prioritized compatible variants
    NSMutableArray<NSString *> *outLines = [NSMutableArray arrayWithCapacity:headerLines.count + filtered.count * 2];
    for (NSString *line in headerLines) {
        if ([line hasPrefix:@"#EXT-X-MEDIA:"] && [line rangeOfString:@"TYPE=AUDIO" options:NSCaseInsensitiveSearch].location != NSNotFound) {
            NSString *updated = line;
            NSInteger k = [self audioIndexInMediaLine:updated];
            if (k >= 0) {
                if (audioNames && (NSUInteger)k < audioNames.count && audioNames[k].length > 0) {
                    NSString *quoted = [NSString stringWithFormat:@"\"%@\"", [self sanitizeHLSName:audioNames[k]]];
                    updated = [self setAttribute:@"NAME" value:quoted inLine:updated];
                }
                NSString *flag = (k == effectiveAudio) ? @"YES" : @"NO";
                updated = [self setAttribute:@"DEFAULT" value:flag inLine:updated];
                updated = [self setAttribute:@"AUTOSELECT" value:flag inLine:updated];
            }
            updated = [self rewriteURIAttributesInLine:updated base:upstreamURL];
            [outLines addObject:updated];
        } else {
            [outLines addObject:[self rewriteURIAttributesInLine:line base:upstreamURL]];
        }
    }

    for (NSDictionary *v in filtered) {
        [outLines addObject:v[@"inf"]];
        [outLines addObject:[self rewriteURI:v[@"uri"] base:upstreamURL]];
    }

    return [[outLines componentsJoinedByString:@"\n"] stringByAppendingString:@"\n"];
}

+ (NSString *)rewriteVariant:(NSString *)text base:(NSURL *)baseURL {
    NSArray<NSString *> *rawLines = [text componentsSeparatedByCharactersInSet:[NSCharacterSet newlineCharacterSet]];
    NSMutableArray<NSString *> *outLines = [NSMutableArray arrayWithCapacity:rawLines.count];
    for (NSString *raw in rawLines) {
        NSString *line = [raw stringByTrimmingCharactersInSet:[NSCharacterSet whitespaceAndNewlineCharacterSet]];
        if (line.length == 0) continue;
        if ([line hasPrefix:@"#"]) {
            [outLines addObject:[self rewriteURIAttributesInLine:line base:baseURL]];
        } else {
            [outLines addObject:[self rewriteURI:line base:baseURL]];
        }
    }
    return [[outLines componentsJoinedByString:@"\n"] stringByAppendingString:@"\n"];
}

@end
