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

+ (NSString *)rewriteMaster:(NSString *)text
                   upstream:(NSURL *)upstreamURL
                 audioNames:(NSArray<NSString *> *)audioNames
                 audioIndex:(NSInteger)audioIndex
                  maxHeight:(NSInteger)maxHeight {
    NSArray<NSString *> *rawLines = [text componentsSeparatedByCharactersInSet:[NSCharacterSet newlineCharacterSet]];

    // Pass 1: discover available audio track indices and variant heights
    NSMutableSet<NSNumber *> *seenAudio = [NSMutableSet set];
    NSInteger minHeight = NSIntegerMax;
    BOOL foundHeight = NO;

    for (NSString *raw in rawLines) {
        NSString *line = [raw stringByTrimmingCharactersInSet:[NSCharacterSet whitespaceAndNewlineCharacterSet]];
        if ([line hasPrefix:@"#EXT-X-MEDIA:"] && [line rangeOfString:@"TYPE=AUDIO" options:NSCaseInsensitiveSearch].location != NSNotFound) {
            NSInteger idx = [self audioIndexInMediaLine:line];
            if (idx >= 0) [seenAudio addObject:@(idx)];
        } else if ([line hasPrefix:@"#EXT-X-STREAM-INF:"]) {
            NSInteger h = [self resolutionHeightInLine:line];
            if (h > 0) {
                foundHeight = YES;
                if (h < minHeight) minHeight = h;
            }
        }
    }

    NSInteger effectiveAudio = (seenAudio.count == 0 || [seenAudio containsObject:@(audioIndex)]) ? audioIndex : 0;
    NSInteger effectiveMaxH = maxHeight;
    if (effectiveMaxH > 0 && foundHeight && effectiveMaxH < minHeight) {
        effectiveMaxH = minHeight;
    }

    // Pass 2: rewrite lines
    NSMutableArray<NSString *> *outLines = [NSMutableArray arrayWithCapacity:rawLines.count];
    BOOL skipNextURI = NO;

    for (NSString *raw in rawLines) {
        NSString *line = [raw stringByTrimmingCharactersInSet:[NSCharacterSet whitespaceAndNewlineCharacterSet]];
        if (line.length == 0) continue;

        if ([line hasPrefix:@"#EXT-X-I-FRAME-STREAM-INF:"]) {
            continue;
        }

        if ([line hasPrefix:@"#EXT-X-STREAM-INF:"]) {
            NSInteger h = [self resolutionHeightInLine:line];
            if (effectiveMaxH > 0 && h > effectiveMaxH) {
                skipNextURI = YES;
                continue;
            }
            skipNextURI = NO;
            [outLines addObject:line];
            continue;
        }

        if ([line hasPrefix:@"#"]) {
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
            continue;
        }

        if (skipNextURI) {
            skipNextURI = NO;
            continue;
        }
        [outLines addObject:[self rewriteURI:line base:upstreamURL]];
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
