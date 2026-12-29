#import <Foundation/Foundation.h>

@interface MVHLSRewriter : NSObject

+ (NSString *)b64urlEncode:(NSString *)str;
+ (NSString *)b64urlDecode:(NSString *)b64;

+ (NSString *)rewriteMaster:(NSString *)text
                   upstream:(NSURL *)upstreamURL
                 audioNames:(NSArray<NSString *> *)audioNames
                 audioIndex:(NSInteger)audioIndex
                  maxHeight:(NSInteger)maxHeight;

+ (NSString *)rewriteVariant:(NSString *)text base:(NSURL *)baseURL;

@end
