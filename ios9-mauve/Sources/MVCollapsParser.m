#import "MVCollapsParser.h"
#import "MVLog.h"

static BOOL MVCollapsBool(id obj) {
    if ([obj isKindOfClass:[NSNumber class]]) return [(NSNumber *)obj boolValue];
    if ([obj isKindOfClass:[NSString class]]) return [(NSString *)obj boolValue];
    return NO;
}

static NSInteger MVCollapsInt(id obj) {
    if ([obj isKindOfClass:[NSNumber class]]) return [(NSNumber *)obj integerValue];
    if ([obj isKindOfClass:[NSString class]]) return [(NSString *)obj integerValue];
    return 0;
}

static NSString *MVCollapsScalarStr(id obj) {
    if ([obj isKindOfClass:[NSString class]]) return (NSString *)obj;
    if ([obj isKindOfClass:[NSNumber class]]) return [(NSNumber *)obj stringValue];
    return @"";
}

@implementation MVCollapsParser

+ (NSString *)extractBalancedFrom:(NSString *)str start:(NSUInteger)startIdx open:(unichar)openCh close:(unichar)closeCh {
    NSUInteger len = str.length;
    if (startIdx >= len || [str characterAtIndex:startIdx] != openCh) return nil;

    NSInteger depth = 0;
    unichar inStr = 0;
    BOOL escaped = NO;

    for (NSUInteger i = startIdx; i < len; i++) {
        unichar ch = [str characterAtIndex:i];
        if (inStr != 0) {
            if (escaped) {
                escaped = NO;
            } else if (ch == '\\') {
                escaped = YES;
            } else if (ch == inStr) {
                inStr = 0;
            }
            continue;
        }
        if (ch == '"' || ch == '\'') {
            inStr = ch;
        } else if (ch == openCh) {
            depth++;
        } else if (ch == closeCh) {
            depth--;
            if (depth == 0) {
                return [str substringWithRange:NSMakeRange(startIdx, i - startIdx + 1)];
            }
        }
    }
    return nil;
}

+ (NSString *)normalizeURL:(NSString *)raw {
    NSString *s = [raw stringByTrimmingCharactersInSet:[NSCharacterSet whitespaceAndNewlineCharacterSet]];
    if (s.length == 0) return @"";
    if ([s hasPrefix:@"//"]) return [@"https:" stringByAppendingString:s];
    return s;
}

+ (NSString *)extractAppendToken:(NSString *)html {
    NSRegularExpression *re = [NSRegularExpression regularExpressionWithPattern:@"o\\[k\\]\\s*\\+=\\s*['\"]&['\"]\\s*\\+\\s*(\\w+)"
                                                                        options:0
                                                                          error:nil];
    NSTextCheckingResult *m = [re firstMatchInString:html options:0 range:NSMakeRange(0, html.length)];
    if (!m || m.numberOfRanges < 2) return @"";

    NSString *varName = [html substringWithRange:[m rangeAtIndex:1]];
    NSString *pattern = [NSString stringWithFormat:@"\\b%@\\s*=\\s*[\"']([^\"']*)[\"']", [NSRegularExpression escapedPatternForString:varName]];
    NSRegularExpression *defRe = [NSRegularExpression regularExpressionWithPattern:pattern options:0 error:nil];
    NSTextCheckingResult *dm = [defRe firstMatchInString:html options:0 range:NSMakeRange(0, html.length)];
    if (!dm || dm.numberOfRanges < 2) return @"";

    return [[html substringWithRange:[dm rangeAtIndex:1]] stringByTrimmingCharactersInSet:[NSCharacterSet whitespaceAndNewlineCharacterSet]];
}

+ (NSString *)appendToken:(NSString *)token toURL:(NSString *)url {
    if (url.length == 0 || token.length == 0) return url ?: @"";
    if ([url rangeOfString:[@"&" stringByAppendingString:token]].location != NSNotFound ||
        [url rangeOfString:[@"?" stringByAppendingString:token]].location != NSNotFound) {
        return url;
    }
    NSString *sep = ([url rangeOfString:@"?"].location != NSNotFound) ? @"&" : @"?";
    return [NSString stringWithFormat:@"%@%@%@", url, sep, token];
}

+ (NSString *)unescapeDoubleQuoted:(NSString *)raw {
    if (raw.length == 0) return @"";
    NSString *jsonStr = [NSString stringWithFormat:@"\"%@\"", raw];
    NSData *d = [jsonStr dataUsingEncoding:NSUTF8StringEncoding];
    id obj = [NSJSONSerialization JSONObjectWithData:d options:NSJSONReadingAllowFragments error:nil];
    if ([obj isKindOfClass:[NSString class]]) return (NSString *)obj;
    return [[raw stringByReplacingOccurrencesOfString:@"\\\"" withString:@"\""]
                 stringByReplacingOccurrencesOfString:@"\\\\" withString:@"\\"];
}

+ (MVSources *)parseHTML:(NSString *)html {
    if (html.length == 0) return nil;

    NSString *tokenVal = [self extractAppendToken:html];
    NSRegularExpression *mpRe = [NSRegularExpression regularExpressionWithPattern:@"makePlayer\\s*\\(\\s*\\{" options:0 error:nil];
    NSArray<NSTextCheckingResult *> *matches = [mpRe matchesInString:html options:0 range:NSMakeRange(0, html.length)];

    NSString *callBlock = nil;
    for (NSTextCheckingResult *m in matches) {
        NSUInteger braceIdx = NSMaxRange(m.range) - 1;
        NSString *candidate = [self extractBalancedFrom:html start:braceIdx open:'{' close:'}'];
        if (!candidate) continue;
        if ([candidate rangeOfString:@"source\\s*:" options:NSRegularExpressionSearch].location != NSNotFound ||
            [candidate rangeOfString:@"playlist\\s*:" options:NSRegularExpressionSearch].location != NSNotFound) {
            callBlock = candidate;
            break;
        }
    }

    if (!callBlock) {
        MVLog(@"CollapsParser: makePlayer({...}) block not found (html len=%lu)", (unsigned long)html.length);
        return nil;
    }

    NSString *title = @"";
    NSRegularExpression *titleDoubleRe = [NSRegularExpression regularExpressionWithPattern:@"\\btitle\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"" options:0 error:nil];
    NSTextCheckingResult *tm = [titleDoubleRe firstMatchInString:callBlock options:0 range:NSMakeRange(0, callBlock.length)];
    if (tm && tm.numberOfRanges >= 2) {
        title = [self unescapeDoubleQuoted:[callBlock substringWithRange:[tm rangeAtIndex:1]]];
    } else {
        NSRegularExpression *titleSingleRe = [NSRegularExpression regularExpressionWithPattern:@"\\btitle\\s*:\\s*'((?:[^'\\\\]|\\\\.)*)'" options:0 error:nil];
        NSTextCheckingResult *ts = [titleSingleRe firstMatchInString:callBlock options:0 range:NSMakeRange(0, callBlock.length)];
        if (ts && ts.numberOfRanges >= 2) {
            title = [[callBlock substringWithRange:[ts rangeAtIndex:1]] stringByReplacingOccurrencesOfString:@"\\'" withString:@"'"];
        }
    }

    // 1. Series playlist check
    NSRegularExpression *seasonsRe = [NSRegularExpression regularExpressionWithPattern:@"\\bseasons\\s*:\\s*\\[" options:0 error:nil];
    NSTextCheckingResult *sm = [seasonsRe firstMatchInString:callBlock options:0 range:NSMakeRange(0, callBlock.length)];
    if (sm) {
        NSUInteger arrIdx = NSMaxRange(sm.range) - 1;
        NSString *seasonsJson = [self extractBalancedFrom:callBlock start:arrIdx open:'[' close:']'];
        if (seasonsJson) {
            NSError *jsonErr = nil;
            id parsed = [NSJSONSerialization JSONObjectWithData:[seasonsJson dataUsingEncoding:NSUTF8StringEncoding]
                                                        options:0
                                                          error:&jsonErr];
            if (jsonErr) {
                MVLog(@"CollapsParser: seasons JSON error: %@", jsonErr.localizedDescription);
            } else if ([parsed isKindOfClass:[NSArray class]]) {
                NSMutableArray<MVSeason *> *seasons = [NSMutableArray array];
                for (id sObj in (NSArray *)parsed) {
                    if (![sObj isKindOfClass:[NSDictionary class]]) continue;
                    NSDictionary *sDict = (NSDictionary *)sObj;
                    if (MVCollapsBool(sDict[@"blocked"])) continue;
                    NSArray *rawEps = [sDict[@"episodes"] isKindOfClass:[NSArray class]] ? sDict[@"episodes"] : nil;
                    if (!rawEps) continue;

                    NSMutableArray<MVEpisode *> *episodes = [NSMutableArray array];
                    for (id epObj in rawEps) {
                        if (![epObj isKindOfClass:[NSDictionary class]]) continue;
                        NSDictionary *epDict = (NSDictionary *)epObj;
                        NSString *rawHls = [epDict[@"hls"] isKindOfClass:[NSString class]] ? epDict[@"hls"] : @"";
                        rawHls = [self normalizeURL:rawHls];
                        if (rawHls.length == 0) continue;
                        rawHls = [self appendToken:tokenVal toURL:rawHls];

                        NSMutableArray<NSString *> *audioNames = [NSMutableArray array];
                        NSDictionary *audioDict = [epDict[@"audio"] isKindOfClass:[NSDictionary class]] ? epDict[@"audio"] : nil;
                        NSArray *namesArr = [audioDict[@"names"] isKindOfClass:[NSArray class]] ? audioDict[@"names"] : nil;
                        for (id n in namesArr) {
                            NSString *nameStr = MVCollapsScalarStr(n);
                            if (nameStr.length > 0) [audioNames addObject:nameStr];
                        }

                        MVEpisode *ep = [[MVEpisode alloc] init];
                        NSString *epNumStr = MVCollapsScalarStr(epDict[@"episode"]);
                        ep.episode = epNumStr.length > 0 ? epNumStr : [NSString stringWithFormat:@"%lu", (unsigned long)(episodes.count + 1)];
                        ep.title = [epDict[@"title"] isKindOfClass:[NSString class]] ? epDict[@"title"] : @"";
                        ep.duration = MVCollapsInt(epDict[@"duration"]);
                        ep.rawHls = rawHls;
                        ep.audioNames = audioNames;
                        [episodes addObject:ep];
                    }

                    if (episodes.count > 0) {
                        [episodes sortUsingComparator:^NSComparisonResult(MVEpisode *a, MVEpisode *b) {
                            double da = [a.episode doubleValue];
                            double db = [b.episode doubleValue];
                            if (da < db) return NSOrderedAscending;
                            if (da > db) return NSOrderedDescending;
                            return NSOrderedSame;
                        }];
                        MVSeason *season = [[MVSeason alloc] init];
                        NSInteger sNum = MVCollapsInt(sDict[@"season"]);
                        season.season = sNum > 0 ? sNum : (NSInteger)(seasons.count + 1);
                        season.episodes = episodes;
                        [seasons addObject:season];
                    }
                }

                if (seasons.count > 0) {
                    [seasons sortUsingComparator:^NSComparisonResult(MVSeason *a, MVSeason *b) {
                        if (a.season < b.season) return NSOrderedAscending;
                        if (a.season > b.season) return NSOrderedDescending;
                        return NSOrderedSame;
                    }];
                    MVSources *res = [[MVSources alloc] init];
                    res.kind = @"series";
                    res.title = title;
                    res.blocked = NO;
                    res.seasons = seasons;
                    MVLog(@"CollapsParser: parsed SERIES '%@' (%lu seasons, token=%@)",
                          title, (unsigned long)seasons.count, tokenVal.length > 0 ? @"yes" : @"no");
                    return res;
                }
            }
        }
    }

    // 2. Movie source check
    NSRegularExpression *sourceRe = [NSRegularExpression regularExpressionWithPattern:@"\\bsource\\s*:\\s*\\{" options:0 error:nil];
    NSTextCheckingResult *srcM = [sourceRe firstMatchInString:callBlock options:0 range:NSMakeRange(0, callBlock.length)];
    if (srcM) {
        NSUInteger srcIdx = NSMaxRange(srcM.range) - 1;
        NSString *sourceBlock = [self extractBalancedFrom:callBlock start:srcIdx open:'{' close:'}'];
        if (sourceBlock) {
            NSString *prefix = [callBlock substringToIndex:srcM.range.location];
            NSRegularExpression *blkRe = [NSRegularExpression regularExpressionWithPattern:@"\\bblocked\\s*:\\s*(true|false)" options:0 error:nil];
            NSTextCheckingResult *bm = [blkRe firstMatchInString:prefix options:0 range:NSMakeRange(0, prefix.length)];
            BOOL blocked = bm && [[prefix substringWithRange:[bm rangeAtIndex:1]] isEqualToString:@"true"];

            NSRegularExpression *hlsRe = [NSRegularExpression regularExpressionWithPattern:@"\\bhls\\s*:\\s*[\"']([^\"']+)[\"']" options:0 error:nil];
            NSTextCheckingResult *hm = [hlsRe firstMatchInString:sourceBlock options:0 range:NSMakeRange(0, sourceBlock.length)];
            if (hm && hm.numberOfRanges >= 2) {
                NSString *rawHls = [self normalizeURL:[sourceBlock substringWithRange:[hm rangeAtIndex:1]]];
                rawHls = [self appendToken:tokenVal toURL:rawHls];

                NSMutableArray<NSString *> *audioNames = [NSMutableArray array];
                NSRegularExpression *audRe = [NSRegularExpression regularExpressionWithPattern:@"\\baudio\\s*:\\s*\\{" options:0 error:nil];
                NSTextCheckingResult *am = [audRe firstMatchInString:sourceBlock options:0 range:NSMakeRange(0, sourceBlock.length)];
                if (am) {
                    NSString *audioObjStr = [self extractBalancedFrom:sourceBlock start:NSMaxRange(am.range) - 1 open:'{' close:'}'];
                    if (audioObjStr) {
                        id aObj = [NSJSONSerialization JSONObjectWithData:[audioObjStr dataUsingEncoding:NSUTF8StringEncoding] options:0 error:nil];
                        NSArray *names = ([aObj isKindOfClass:[NSDictionary class]] && [aObj[@"names"] isKindOfClass:[NSArray class]]) ? aObj[@"names"] : nil;
                        if (!names) {
                            NSRegularExpression *nRe = [NSRegularExpression regularExpressionWithPattern:@"names\\s*:\\s*\\[" options:0 error:nil];
                            NSTextCheckingResult *nm = [nRe firstMatchInString:audioObjStr options:0 range:NSMakeRange(0, audioObjStr.length)];
                            if (nm) {
                                NSString *arrStr = [self extractBalancedFrom:audioObjStr start:NSMaxRange(nm.range) - 1 open:'[' close:']'];
                                if (arrStr) {
                                    id parsedArr = [NSJSONSerialization JSONObjectWithData:[arrStr dataUsingEncoding:NSUTF8StringEncoding] options:0 error:nil];
                                    if ([parsedArr isKindOfClass:[NSArray class]]) names = parsedArr;
                                }
                            }
                        }
                        for (id n in names) {
                            NSString *nameStr = MVCollapsScalarStr(n);
                            if (nameStr.length > 0) [audioNames addObject:nameStr];
                        }
                    }
                }

                MVSources *res = [[MVSources alloc] init];
                res.kind = @"movie";
                res.title = title;
                res.blocked = blocked;
                res.movieRawHls = rawHls;
                res.movieAudioNames = audioNames;
                MVLog(@"CollapsParser: parsed MOVIE '%@' (%lu dubs, blocked=%@, token=%@)",
                      title, (unsigned long)audioNames.count, blocked ? @"YES" : @"NO", tokenVal.length > 0 ? @"yes" : @"no");
                return res;
            }
        }
    }

    MVLog(@"CollapsParser: neither movie HLS nor series seasons found");
    return nil;
}

@end
