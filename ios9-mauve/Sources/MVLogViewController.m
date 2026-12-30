#import "MVLogViewController.h"
#import "MVLog.h"

@interface MVLogViewController ()
@property (nonatomic, strong) UITextView *textView;
@end

@implementation MVLogViewController

- (void)viewDidLoad {
    [super viewDidLoad];
    self.title = @"Журнал";
    self.view.backgroundColor = [UIColor colorWithRed:0x14/255.0 green:0x0E/255.0 blue:0x12/255.0 alpha:1.0];

    UIBarButtonItem *copyBtn = [[UIBarButtonItem alloc] initWithTitle:@"Копировать"
                                                                style:UIBarButtonItemStylePlain
                                                               target:self
                                                               action:@selector(copyLogTapped)];
    UIBarButtonItem *clearBtn = [[UIBarButtonItem alloc] initWithTitle:@"Очистить"
                                                                 style:UIBarButtonItemStylePlain
                                                                target:self
                                                                action:@selector(clearLogTapped)];
    self.navigationItem.rightBarButtonItems = @[copyBtn, clearBtn];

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
            strongSelf.textView.text = [NSString stringWithFormat:@"Журнал пока пуст.\n\nФайл: %@", [MVLogger logFilePath]];
        } else {
            strongSelf.textView.text = txt;
            if (txt.length > 1) {
                [strongSelf.textView scrollRangeToVisible:NSMakeRange(txt.length - 1, 1)];
            }
        }
    }];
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
