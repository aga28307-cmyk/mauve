#import "MVLogViewController.h"
#import "MVLog.h"
#import "MVNetwork.h"
#import "MVLocalProxy.h"
#import "MVStore.h"

@interface MVLogViewController ()
@property (nonatomic, strong) UITextView *textView;
@property (nonatomic, assign) BOOL runningDiagnostics;
@end

@implementation MVLogViewController

- (void)viewDidLoad {
    [super viewDidLoad];
    self.title = @"Журнал и диагностика";
    self.view.backgroundColor = [UIColor colorWithRed:0x14/255.0 green:0x0E/255.0 blue:0x12/255.0 alpha:1.0];

    UIBarButtonItem *diagBtn = [[UIBarButtonItem alloc] initWithTitle:@"Диагностика"
                                                                style:UIBarButtonItemStylePlain
                                                               target:self
                                                               action:@selector(runDiagnosticsTapped)];
    UIBarButtonItem *copyBtn = [[UIBarButtonItem alloc] initWithTitle:@"Копировать"
                                                                style:UIBarButtonItemStylePlain
                                                               target:self
                                                               action:@selector(copyLogTapped)];
    UIBarButtonItem *clearBtn = [[UIBarButtonItem alloc] initWithTitle:@"Очистить"
                                                                 style:UIBarButtonItemStylePlain
                                                                target:self
                                                                action:@selector(clearLogTapped)];
    self.navigationItem.rightBarButtonItems = @[diagBtn, copyBtn, clearBtn];

    self.textView = [[UITextView alloc] initWithFrame:self.view.bounds];
    self.textView.backgroundColor = [UIColor colorWithRed:0x14/255.0 green:0x0E/255.0 blue:0x12/255.0 alpha:1.0];
    self.textView.textColor = [UIColor colorWithRed:0xE2/255.0 green:0xD5/255.0 blue:0xDC/255.0 alpha:1.0];
    self.textView.font = [UIFont fontWithName:@"Menlo-Regular" size:12.0] ?: [UIFont systemFontOfSize:12.0];
    self.textView.editable = NO;
    self.textView.alwaysBounceVertical = YES;
    self.textView.textContainerInset = UIEdgeInsetsMake(12.0, 12.0, 12.0, 12.0);
    [self.view addSubview:self.textView];
}

- (void)viewDidLayoutSubviews {
    [super viewDidLayoutSubviews];
    self.textView.frame = self.view.bounds;
}

- (void)viewWillAppear:(BOOL)animated {
    [super viewWillAppear:animated];
    [self reloadLog];
}

- (void)reloadLog {
    __weak typeof(self) weakSelf = self;
    [MVLogger readLogTextWithCompletion:^(NSString *txt) {
        __strong typeof(weakSelf) strongSelf = weakSelf;
        if (!strongSelf) return;
        if (txt.length == 0) {
            strongSelf.textView.text = [NSString stringWithFormat:@"Журнал пока пуст.\nНажмите «Диагностика» сверху, чтобы проверить сеть, зеркала, Cydia и Handoff.\n\nФайл: %@", [MVLogger logFilePath]];
        } else {
            strongSelf.textView.text = txt;
            if (txt.length > 1) {
                [strongSelf.textView scrollRangeToVisible:NSMakeRange(txt.length - 1, 1)];
            }
        }
    }];
}

- (void)runDiagnosticsTapped {
    if (self.runningDiagnostics) return;
    self.runningDiagnostics = YES;
    NSString *appVer = [[NSBundle mainBundle] objectForInfoDictionaryKey:@"CFBundleShortVersionString"] ?: @"1.9.0";
    MVLog(@"=== ДИАГНОСТИКА СЕТИ Mauve v%@ ===", appVer);

    MVLocalProxy *proxy = [MVLocalProxy shared];
    MVLog(@"1) Локальный HLS-прокси: %@ (порт %lu)",
          proxy.running ? @"OK" : @"НЕ ЗАПУЩЕН",
          (unsigned long)proxy.port);

    dispatch_group_t group = dispatch_group_create();

    NSArray<NSDictionary *> *targets = @[
        @{ @"name": @"2) Зеркало kinokino.red", @"url": @"https://kinokino.red/film/258687/" },
        @{ @"name": @"3) Каталог Кинопоиск", @"url": @"https://www.kinopoisk.ru/api/suggest/v2/?query=matrix&type=ALL" },
        @{ @"name": @"4) Репозиторий Cydia (GitHub Pages)", @"url": @"https://aga28307-cmyk.github.io/mauve/Release" }
    ];

    for (NSDictionary *t in targets) {
        dispatch_group_enter(group);
        NSTimeInterval t0 = [[NSDate date] timeIntervalSince1970];
        NSString *name = t[@"name"];
        NSString *url = t[@"url"];
        [[MVNetwork shared] GET:url headers:@{} timeout:8.0 completion:^(NSData *data, NSHTTPURLResponse *resp, NSError *err) {
            long ms = (long)llround(([[NSDate date] timeIntervalSince1970] - t0) * 1000.0);
            if (!err && resp && resp.statusCode < 400) {
                NSString *extra = @"";
                if ([url hasSuffix:@"/Release"] && data.length > 0) {
                    NSString *rel = [[NSString alloc] initWithData:data encoding:NSUTF8StringEncoding] ?: @"";
                    for (NSString *line in [rel componentsSeparatedByString:@"\n"]) {
                        if ([line hasPrefix:@"Version:"]) {
                            extra = [NSString stringWithFormat:@" · Cydia %@", [line stringByTrimmingCharactersInSet:[NSCharacterSet whitespaceAndNewlineCharacterSet]]];
                            break;
                        }
                    }
                }
                MVLog(@"%@ -> OK (HTTP %ld · %ld мс%@)", name, (long)resp.statusCode, ms, extra);
            } else {
                MVLog(@"%@ -> ОШИБКА (HTTP %ld · %ld мс · %@)",
                      name,
                      (long)(resp ? resp.statusCode : 0),
                      ms,
                      err.localizedDescription ?: @"нет ответа");
            }
            dispatch_group_leave(group);
        }];
    }

    NSString *handoffHost = [[MVStore shared] handoffHost];
    NSString *handoffPin = [[MVStore shared] handoffPin];
    if (handoffHost.length > 0 && handoffPin.length > 0) {
        dispatch_group_enter(group);
        NSString *h = handoffHost;
        if (![h hasPrefix:@"http://"] && ![h hasPrefix:@"https://"]) {
            if ([h rangeOfString:@":"].location == NSNotFound) h = [h stringByAppendingString:@":4177"];
            h = [@"http://" stringByAppendingString:h];
        }
        while ([h hasSuffix:@"/"]) h = [h substringToIndex:h.length - 1];
        NSURL *pingUrl = [NSURL URLWithString:[h stringByAppendingString:@"/api/handoff/ping"]];
        if (pingUrl) {
            NSTimeInterval t0 = [[NSDate date] timeIntervalSince1970];
            NSMutableURLRequest *req = [NSMutableURLRequest requestWithURL:pingUrl];
            req.timeoutInterval = 5.0;
            [req setValue:handoffPin forHTTPHeaderField:@"X-Mauve-Pin"];
            [[[NSURLSession sharedSession] dataTaskWithRequest:req completionHandler:^(NSData *data, NSURLResponse *resp, NSError *err) {
                (void)data;
                long ms = (long)llround(([[NSDate date] timeIntervalSince1970] - t0) * 1000.0);
                NSInteger code = [resp isKindOfClass:[NSHTTPURLResponse class]] ? ((NSHTTPURLResponse *)resp).statusCode : 0;
                if (!err && code >= 200 && code < 300) {
                    MVLog(@"5) Handoff ПК (%@) -> OK (%ld мс)", handoffHost, ms);
                } else {
                    MVLog(@"5) Handoff ПК (%@) -> ОШИБКА (HTTP %ld · %@)", handoffHost, (long)code, err.localizedDescription ?: @"недоступен");
                }
                dispatch_group_leave(group);
            }] resume];
        } else {
            MVLog(@"5) Handoff ПК -> Некорректный адрес (%@)", handoffHost);
            dispatch_group_leave(group);
        }
    } else {
        MVLog(@"5) Handoff ПК -> не настроен (укажите IP и PIN кнопкой «На ПК»)");
    }

    __weak typeof(self) weakSelf = self;
    dispatch_group_notify(group, dispatch_get_main_queue(), ^{
        MVLog(@"=== ДИАГНОСТИКА ЗАВЕРШЕНА ===");
        if (!weakSelf) return;
        weakSelf.runningDiagnostics = NO;
        [weakSelf reloadLog];
    });
}

- (void)copyLogTapped {
    __weak typeof(self) weakSelf = self;
    [MVLogger readLogTextWithCompletion:^(NSString *txt) {
        __strong typeof(weakSelf) strongSelf = weakSelf;
        if (!strongSelf) return;
        [UIPasteboard generalPasteboard].string = txt ?: @"";
        UIAlertController *ac = [UIAlertController alertControllerWithTitle:@"Скопировано"
                                                                    message:@"Журнал скопирован в буфер обмена."
                                                             preferredStyle:UIAlertControllerStyleAlert];
        [ac addAction:[UIAlertAction actionWithTitle:@"OK" style:UIAlertActionStyleDefault handler:nil]];
        [strongSelf presentViewController:ac animated:YES completion:nil];
    }];
}

- (void)clearLogTapped {
    __weak typeof(self) weakSelf = self;
    [MVLogger clearLogWithCompletion:^{
        __strong typeof(weakSelf) strongSelf = weakSelf;
        if (!strongSelf) return;
        [strongSelf reloadLog];
    }];
}

@end
