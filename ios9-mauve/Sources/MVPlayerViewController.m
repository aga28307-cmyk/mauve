#import "MVPlayerViewController.h"
#import <AVFoundation/AVFoundation.h>
#import <CoreMedia/CoreMedia.h>
#import "MVLocalProxy.h"
#import "MVStore.h"
#import "MVSourcesService.h"
#import "MVDownloadManager.h"
#import "MVLog.h"

static void *kMVPlayerItemStatusContext = &kMVPlayerItemStatusContext;

@implementation MVPlayContext
@end

@interface MVPlayerViewController ()
@property (nonatomic, strong) MVPlayContext *context;
@property (nonatomic, strong) AVPlayerItem *observedItem;
@property (nonatomic, assign) BOOL observingItem;
@property (nonatomic, assign) BOOL didInitialSeek;
@property (nonatomic, assign) BOOL cleanedUp;
@property (nonatomic, strong) id timeObserver;
// Non-modal Auto-Next Episode countdown & Night Sleep Timer (#73, #74)
@property (nonatomic, strong) UIView *nextEpisodeBanner;
@property (nonatomic, strong) UILabel *nextEpisodeLabel;
@property (nonatomic, strong) NSTimer *nextEpisodeTimer;
@property (nonatomic, assign) NSInteger nextEpisodeCountdown;
@property (nonatomic, assign) NSInteger pendingNextSeason;
@property (nonatomic, strong) MVEpisode *pendingNextEpisode;
@property (nonatomic, strong) UIButton *sleepTimerButton;
@property (nonatomic, strong) NSTimer *sleepTimer;
@property (nonatomic, assign) NSInteger sleepRemainingSeconds;
@end

@implementation MVPlayerViewController

- (void)dealloc {
    [self cleanupAllObservers];
}

- (void)viewDidLoad {
    [super viewDidLoad];
    self.view.backgroundColor = [UIColor blackColor];
    [self setupSleepTimerOverlayButton];
}

- (void)setupSleepTimerOverlayButton {
    if (self.sleepTimerButton || !self.contentOverlayView) return;
    UIButton *btn = [UIButton buttonWithType:UIButtonTypeSystem];
    btn.frame = CGRectMake(self.contentOverlayView.bounds.size.width - 116.0, 56.0, 102.0, 32.0);
    btn.autoresizingMask = UIViewAutoresizingFlexibleLeftMargin | UIViewAutoresizingFlexibleBottomMargin;
    btn.backgroundColor = [UIColor colorWithRed:0x16/255.0 green:0x0F/255.0 blue:0x13/255.0 alpha:0.62];
    btn.layer.cornerRadius = 16.0;
    btn.layer.borderWidth = 1.0;
    btn.layer.borderColor = [UIColor colorWithRed:0xC9/255.0 green:0xA6/255.0 blue:0xB6/255.0 alpha:0.45].CGColor;
    [btn setTitle:@"☾ Сон" forState:UIControlStateNormal];
    [btn setTitleColor:[UIColor colorWithRed:0xF2/255.0 green:0xEA/255.0 blue:0xEE/255.0 alpha:0.90] forState:UIControlStateNormal];
    btn.titleLabel.font = [UIFont systemFontOfSize:13.0 weight:UIFontWeightMedium];
    [btn addTarget:self action:@selector(sleepTimerButtonTapped:) forControlEvents:UIControlEventTouchUpInside];
    [self.contentOverlayView addSubview:btn];
    self.sleepTimerButton = btn;

    // Quick -15s / +30s skip buttons next to Sleep Timer
    UIButton *backBtn = [self makeOverlayPillButton:@"-15с"
                                              frame:CGRectMake(self.contentOverlayView.bounds.size.width - 244.0, 56.0, 58.0, 32.0)
                                             action:@selector(skipBack15Tapped)];
    UIButton *fwdBtn = [self makeOverlayPillButton:@"+30с"
                                             frame:CGRectMake(self.contentOverlayView.bounds.size.width - 180.0, 56.0, 58.0, 32.0)
                                            action:@selector(skipForward30Tapped)];
    [self.contentOverlayView addSubview:backBtn];
    [self.contentOverlayView addSubview:fwdBtn];
}

- (UIButton *)makeOverlayPillButton:(NSString *)title frame:(CGRect)frame action:(SEL)action {
    UIButton *b = [UIButton buttonWithType:UIButtonTypeSystem];
    b.frame = frame;
    b.autoresizingMask = UIViewAutoresizingFlexibleLeftMargin | UIViewAutoresizingFlexibleBottomMargin;
    b.backgroundColor = [UIColor colorWithRed:0x16/255.0 green:0x0F/255.0 blue:0x13/255.0 alpha:0.62];
    b.layer.cornerRadius = 16.0;
    b.layer.borderWidth = 1.0;
    b.layer.borderColor = [UIColor colorWithRed:0xC9/255.0 green:0xA6/255.0 blue:0xB6/255.0 alpha:0.45].CGColor;
    [b setTitle:title forState:UIControlStateNormal];
    [b setTitleColor:[UIColor colorWithRed:0xF2/255.0 green:0xEA/255.0 blue:0xEE/255.0 alpha:0.90] forState:UIControlStateNormal];
    b.titleLabel.font = [UIFont systemFontOfSize:12.0 weight:UIFontWeightMedium];
    [b addTarget:self action:action forControlEvents:UIControlEventTouchUpInside];
    return b;
}

- (void)seekByDeltaSeconds:(double)delta {
    if (!self.player) return;
    double cur = CMTimeGetSeconds(self.player.currentTime);
    if (!isfinite(cur) || cur < 0.0) cur = 0.0;
    double target = MAX(0.0, cur + delta);
    [self.player seekToTime:CMTimeMakeWithSeconds(target, 600)
            toleranceBefore:CMTimeMakeWithSeconds(1.0, 600)
             toleranceAfter:CMTimeMakeWithSeconds(1.0, 600)];
}

- (void)skipBack15Tapped {
    [self seekByDeltaSeconds:-15.0];
}

- (void)skipForward30Tapped {
    [self seekByDeltaSeconds:30.0];
}

- (void)sleepTimerButtonTapped:(UIButton *)sender {
    UIAlertController *ac = [UIAlertController alertControllerWithTitle:@"Ночной таймер сна"
                                                                message:@"Плавное затухание звука за 15 сек до паузы"
                                                         preferredStyle:UIAlertControllerStyleActionSheet];
    __weak typeof(self) weakSelf = self;
    NSArray<NSNumber *> *mins = @[@0, @15, @30, @45, @60];
    for (NSNumber *m in mins) {
        NSInteger v = m.integerValue;
        NSString *lbl = (v == 0) ? @"Выключить таймер" : [NSString stringWithFormat:@"%ld мин", (long)v];
        [ac addAction:[UIAlertAction actionWithTitle:lbl style:UIAlertActionStyleDefault handler:^(UIAlertAction *a) {
            (void)a;
            [weakSelf setSleepTimerMinutes:v];
        }]];
    }
    [ac addAction:[UIAlertAction actionWithTitle:@"Отмена" style:UIAlertActionStyleCancel handler:nil]];
    ac.popoverPresentationController.sourceView = sender;
    ac.popoverPresentationController.sourceRect = sender.bounds;
    [self presentViewController:ac animated:YES completion:nil];
}

- (void)setSleepTimerMinutes:(NSInteger)minutes {
    [self.sleepTimer invalidate];
    self.sleepTimer = nil;
    self.sleepRemainingSeconds = (minutes > 0) ? (minutes * 60) : 0;
    if (self.player) self.player.volume = 1.0f;
    if (self.sleepRemainingSeconds <= 0) {
        [self.sleepTimerButton setTitle:@"☾ Сон" forState:UIControlStateNormal];
        return;
    }
    [self updateSleepTimerButtonTitle];
    self.sleepTimer = [NSTimer scheduledTimerWithTimeInterval:1.0
                                                       target:self
                                                     selector:@selector(sleepTimerTick)
                                                     userInfo:nil
                                                      repeats:YES];
}

- (void)updateSleepTimerButtonTitle {
    if (self.sleepRemainingSeconds <= 0) {
        [self.sleepTimerButton setTitle:@"☾ Сон" forState:UIControlStateNormal];
        return;
    }
    NSInteger m = self.sleepRemainingSeconds / 60;
    NSInteger s = self.sleepRemainingSeconds % 60;
    NSString *txt = [NSString stringWithFormat:@"☾ %ld:%02ld", (long)m, (long)s];
    [self.sleepTimerButton setTitle:txt forState:UIControlStateNormal];
}

- (void)sleepTimerTick {
    if (self.sleepRemainingSeconds <= 0) {
        [self.sleepTimer invalidate];
        self.sleepTimer = nil;
        return;
    }
    self.sleepRemainingSeconds -= 1;
    // Smooth 15-second audio fade-out before pausing (#74)
    if (self.sleepRemainingSeconds <= 15 && self.player) {
        self.player.volume = MAX(0.0f, (float)self.sleepRemainingSeconds / 15.0f);
    }
    [self updateSleepTimerButtonTitle];
    if (self.sleepRemainingSeconds == 0) {
        [self.sleepTimer invalidate];
        self.sleepTimer = nil;
        [self.player pause];
        [self saveCurrentProgressForceWatched:NO];
        if (self.player) self.player.volume = 1.0f;
        [self.sleepTimerButton setTitle:@"☾ Пауза" forState:UIControlStateNormal];
    }
}

- (void)dismissNextEpisodeBanner {
    [self.nextEpisodeTimer invalidate];
    self.nextEpisodeTimer = nil;
    [self.nextEpisodeBanner removeFromSuperview];
    self.nextEpisodeBanner = nil;
    self.nextEpisodeLabel = nil;
    self.pendingNextEpisode = nil;
}

- (void)configureAudioSessionForPlayback {
    NSError *err = nil;
    AVAudioSession *session = [AVAudioSession sharedInstance];
    [session setCategory:AVAudioSessionCategoryPlayback error:&err];
    if (!err) {
        [session setActive:YES error:&err];
    }
    if (err) {
        MVLog(@"Player: AVAudioSession warning: %@", err.localizedDescription);
    }
}

- (void)playWithContext:(MVPlayContext *)context {
    self.context = context;
    self.cleanedUp = NO;
    [self configureAudioSessionForPlayback];

    BOOL hasLocalFile = (self.context.localFilePath.length > 0 &&
                         [[NSFileManager defaultManager] fileExistsAtPath:self.context.localFilePath]);
    if (!hasLocalFile) {
        MVLocalProxy *proxy = [MVLocalProxy shared];
        if (!proxy.running) {
            [proxy start];
        }
        if (!proxy.running) {
            NSString *msg = proxy.startErrorMessage ?: @"Локальный прокси не запущен.";
            MVLog(@"Player: aborting play, proxy not running: %@", msg);
            dispatch_async(dispatch_get_main_queue(), ^{
                UIAlertController *ac = [UIAlertController alertControllerWithTitle:@"Ошибка прокси"
                                                                            message:msg
                                                                     preferredStyle:UIAlertControllerStyleAlert];
                [ac addAction:[UIAlertAction actionWithTitle:@"Закрыть" style:UIAlertActionStyleCancel handler:^(UIAlertAction *a) {
                    (void)a;
                    [self dismissViewControllerAnimated:YES completion:nil];
                }]];
                [self presentViewController:ac animated:YES completion:nil];
            });
            return;
        }
    }

    [self loadCurrentContextIntoPlayer];
}

- (void)loadCurrentContextIntoPlayer {
    [self detachItemObservers];
    self.didInitialSeek = NO;

    NSURL *playURL = nil;
    NSString *modeLabel = @"HLS";
    if (self.context.localFilePath.length > 0 &&
        [[NSFileManager defaultManager] fileExistsAtPath:self.context.localFilePath]) {
        playURL = [NSURL fileURLWithPath:self.context.localFilePath];
        modeLabel = @"OFFLINE_FILE";
    } else if (self.context.rawMp4.length > 0) {
        playURL = [[MVLocalProxy shared] playURLForRawMp4:self.context.rawMp4];
        modeLabel = @"MP4";
    } else {
        playURL = [[MVLocalProxy shared] playURLForRawHls:self.context.rawHls
                                                    audio:self.context.audioIndex
                                                maxHeight:self.context.maxHeight];
    }
    if (!playURL) {
        MVLog(@"Player: failed to build play URL for kpId=%@", self.context.kpId);
        [self showPlaybackErrorAlert:@"Не удалось сформировать ссылку на поток."];
        return;
    }

    MVLog(@"Player [%@]: loading kpId=%@ s=%ld e=%@ a=%ld h=%ld url=%@",
          modeLabel, self.context.kpId, (long)self.context.season, self.context.episode ?: @"0",
          (long)self.context.audioIndex, (long)self.context.maxHeight, playURL.absoluteString);

    AVPlayerItem *item = [AVPlayerItem playerItemWithURL:playURL];
    if (!self.player) {
        self.player = [AVPlayer playerWithPlayerItem:item];
        [self attachPeriodicTimeObserver];
    } else {
        [self.player replaceCurrentItemWithPlayerItem:item];
    }

    self.observedItem = item;
    self.observingItem = YES;
    [item addObserver:self
           forKeyPath:@"status"
              options:NSKeyValueObservingOptionNew
              context:kMVPlayerItemStatusContext];

    [[NSNotificationCenter defaultCenter] addObserver:self
                                             selector:@selector(handleItemDidPlayToEnd:)
                                                 name:AVPlayerItemDidPlayToEndTimeNotification
                                               object:item];
}

- (void)attachPeriodicTimeObserver {
    if (!self.player || self.timeObserver) return;
    __weak typeof(self) weakSelf = self;
    self.timeObserver = [self.player addPeriodicTimeObserverForInterval:CMTimeMakeWithSeconds(5.0, NSEC_PER_SEC)
                                                                  queue:dispatch_get_main_queue()
                                                             usingBlock:^(CMTime time) {
        (void)time;
        __strong typeof(weakSelf) strongSelf = weakSelf;
        if (!strongSelf || strongSelf.player.rate <= 0.0f) return;
        [strongSelf saveCurrentProgressForceWatched:NO];
    }];
}

- (void)detachItemObservers {
    if (self.observingItem && self.observedItem) {
        @try {
            [self.observedItem removeObserver:self forKeyPath:@"status" context:kMVPlayerItemStatusContext];
        } @catch (NSException *ex) {
            (void)ex;
        }
        [[NSNotificationCenter defaultCenter] removeObserver:self
                                                        name:AVPlayerItemDidPlayToEndTimeNotification
                                                      object:self.observedItem];
    }
    self.observingItem = NO;
    self.observedItem = nil;
}

- (void)cleanupAllObservers {
    if (self.cleanedUp) return;
    self.cleanedUp = YES;

    [self dismissNextEpisodeBanner];
    [self.sleepTimer invalidate];
    self.sleepTimer = nil;
    [self detachItemObservers];

    if (self.timeObserver && self.player) {
        @try {
            [self.player removeTimeObserver:self.timeObserver];
        } @catch (NSException *ex) {
            (void)ex;
        }
    }
    self.timeObserver = nil;

    [self.player pause];
    [self.player replaceCurrentItemWithPlayerItem:nil];
}

- (void)viewDidDisappear:(BOOL)animated {
    [super viewDidDisappear:animated];
    if (self.isBeingDismissed || [self isMovingFromParentViewController]) {
        [self saveCurrentProgressForceWatched:NO];
        [self cleanupAllObservers];
    }
}

- (void)saveCurrentProgressForceWatched:(BOOL)forceWatched {
    if (!self.context || !self.player || !self.player.currentItem) return;
    double cur = CMTimeGetSeconds(self.player.currentTime);
    double dur = CMTimeGetSeconds(self.player.currentItem.duration);
    if (!isfinite(cur) || cur < 0) cur = 0;
    if (!isfinite(dur) || dur < 0) dur = 0;
    if (cur < 2.0 && !forceWatched) return;

    MVProgress *p = [[MVProgress alloc] init];
    p.kpId = self.context.kpId;
    p.season = self.context.season;
    p.episode = self.context.episode ?: @"0";
    p.position = floor(cur);
    p.duration = floor(dur);
    p.title = self.context.baseTitle ?: @"";
    p.posterUrl = self.context.posterUrl ?: @"";
    p.watched = forceWatched || (dur > 0 && (cur / dur) > 0.90);
    [[MVStore shared] saveProgress:p];
}

#pragma mark - KVO & Notifications

- (void)observeValueForKeyPath:(NSString *)keyPath
                      ofObject:(id)object
                        change:(NSDictionary<NSString *,id> *)change
                       context:(void *)context {
    if (context != kMVPlayerItemStatusContext) {
        [super observeValueForKeyPath:keyPath ofObject:object change:change context:context];
        return;
    }

    AVPlayerItem *item = (AVPlayerItem *)object;
    dispatch_async(dispatch_get_main_queue(), ^{
        if (item != self.observedItem) return;

        if (item.status == AVPlayerItemStatusReadyToPlay) {
            MVLog(@"Player: ReadyToPlay (kpId=%@)", self.context.kpId);
            if (!self.didInitialSeek) {
                self.didInitialSeek = YES;
                double resume = self.context.resumeSeconds;
                double dur = CMTimeGetSeconds(item.duration);
                if (resume > 10.0 && (!isfinite(dur) || dur <= 0 || resume < (dur - 30.0))) {
                    __weak typeof(self) weakSelf = self;
                    [self.player seekToTime:CMTimeMakeWithSeconds(resume, 600)
                            toleranceBefore:kCMTimeZero
                             toleranceAfter:kCMTimeZero
                          completionHandler:^(BOOL finished) {
                        (void)finished;
                        [weakSelf.player play];
                    }];
                    return;
                }
            }
            [self.player play];
        } else if (item.status == AVPlayerItemStatusFailed) {
            NSError *err = item.error;
            AVPlayerItemErrorLogEvent *ev = item.errorLog.events.lastObject;
            MVLog(@"Player FAILED: err=%@ | logEvent domain=%@ status=%ld comment=%@ uri=%@",
                  err.localizedDescription ?: @"unknown",
                  ev.errorDomain ?: @"-",
                  (long)(ev ? ev.errorStatusCode : 0),
                  ev.errorComment ?: @"-",
                  ev.URI ?: @"-");
            // Auto-fallback from MP4 -> HLS if MP4 stream failed on this device/network
            if (self.context.localFilePath.length == 0 &&
                self.context.rawMp4.length > 0 &&
                self.context.rawHls.length > 0) {
                MVLog(@"Player: auto-falling back from MP4 to HLS for kpId=%@", self.context.kpId);
                self.context.rawMp4 = nil;
                [self loadCurrentContextIntoPlayer];
                return;
            }
            NSString *msg = err.localizedDescription ?: @"Не удалось загрузить видеопоток.";
            [self showPlaybackErrorAlert:msg];
        }
    });
}

- (void)showPlaybackErrorAlert:(NSString *)message {
    if (self.presentedViewController) return;
    UIAlertController *ac = [UIAlertController alertControllerWithTitle:@"Ошибка воспроизведения"
                                                                message:message
                                                         preferredStyle:UIAlertControllerStyleAlert];
    __weak typeof(self) weakSelf = self;
    [ac addAction:[UIAlertAction actionWithTitle:@"Повторить" style:UIAlertActionStyleDefault handler:^(UIAlertAction *a) {
        (void)a;
        [weakSelf retryWithFreshSources];
    }]];
    [ac addAction:[UIAlertAction actionWithTitle:@"Закрыть" style:UIAlertActionStyleCancel handler:^(UIAlertAction *a) {
        (void)a;
        [weakSelf cleanupAllObservers];
        [weakSelf dismissViewControllerAnimated:YES completion:nil];
    }]];
    [self presentViewController:ac animated:YES completion:nil];
}

- (void)retryWithFreshSources {
    if (!self.context) return;
    MVLog(@"Player: refreshing sources for kpId=%@", self.context.kpId);
    __weak typeof(self) weakSelf = self;
    [[MVSourcesService shared] sourcesForKpId:self.context.kpId refresh:YES completion:^(MVSources *sources, NSError *error) {
        __strong typeof(weakSelf) strongSelf = weakSelf;
        if (!strongSelf || strongSelf.cleanedUp) return;
        if (error || !sources || [sources.kind isEqualToString:@"none"]) {
            [strongSelf showPlaybackErrorAlert:@"Не удалось обновить ссылку на видео."];
            return;
        }
        strongSelf.context.sources = sources;
        NSString *freshHls = nil;
        if ([sources.kind isEqualToString:@"movie"]) {
            freshHls = [sources movieHlsForAudioIndex:strongSelf.context.audioIndex];
        } else if ([sources.kind isEqualToString:@"series"]) {
            for (MVSeason *s in sources.seasons) {
                if (s.season == strongSelf.context.season) {
                    for (MVEpisode *ep in s.episodes) {
                        if ([ep.episode isEqualToString:strongSelf.context.episode]) {
                            freshHls = [ep hlsForAudioIndex:strongSelf.context.audioIndex];
                            break;
                        }
                    }
                    break;
                }
            }
        }
        if (freshHls.length == 0) {
            [strongSelf showPlaybackErrorAlert:@"Источник больше не найден."];
            return;
        }
        strongSelf.context.rawHls = freshHls;
        [strongSelf loadCurrentContextIntoPlayer];
    }];
}

- (BOOL)findNextSeason:(NSInteger *)outSeason episode:(MVEpisode **)outEp {
    MVSources *src = self.context.sources;
    if (!src || ![src.kind isEqualToString:@"series"]) return NO;
    for (NSUInteger si = 0; si < src.seasons.count; si++) {
        MVSeason *s = src.seasons[si];
        if (s.season != self.context.season) continue;
        for (NSUInteger ei = 0; ei < s.episodes.count; ei++) {
            MVEpisode *ep = s.episodes[ei];
            if ([ep.episode isEqualToString:self.context.episode]) {
                if (ei + 1 < s.episodes.count) {
                    if (outSeason) *outSeason = s.season;
                    if (outEp) *outEp = s.episodes[ei + 1];
                    return YES;
                }
                if (si + 1 < src.seasons.count && src.seasons[si + 1].episodes.count > 0) {
                    if (outSeason) *outSeason = src.seasons[si + 1].season;
                    if (outEp) *outEp = src.seasons[si + 1].episodes[0];
                    return YES;
                }
                return NO;
            }
        }
    }
    return NO;
}

- (void)handleItemDidPlayToEnd:(NSNotification *)note {
    (void)note;
    [self saveCurrentProgressForceWatched:YES];

    NSInteger nextSeason = 0;
    MVEpisode *nextEp = nil;
    if (![self findNextSeason:&nextSeason episode:&nextEp] || !nextEp) {
        return;
    }

    // Non-modal 5-second Auto-Next Episode countdown card inside contentOverlayView (#73)
    [self dismissNextEpisodeBanner];
    if (!self.contentOverlayView) return;

    self.pendingNextSeason = nextSeason;
    self.pendingNextEpisode = nextEp;
    self.nextEpisodeCountdown = 5;

    CGFloat w = MIN(340.0, self.contentOverlayView.bounds.size.width - 32.0);
    CGFloat h = 92.0;
    UIView *card = [[UIView alloc] initWithFrame:CGRectMake(self.contentOverlayView.bounds.size.width - w - 18.0,
                                                            self.contentOverlayView.bounds.size.height - h - 76.0,
                                                            w, h)];
    card.autoresizingMask = UIViewAutoresizingFlexibleLeftMargin | UIViewAutoresizingFlexibleTopMargin;
    card.backgroundColor = [UIColor colorWithRed:0x1C/255.0 green:0x14/255.0 blue:0x19/255.0 alpha:0.92];
    card.layer.cornerRadius = 14.0;
    card.layer.borderWidth = 1.0;
    card.layer.borderColor = [UIColor colorWithRed:0xC9/255.0 green:0xA6/255.0 blue:0xB6/255.0 alpha:0.50].CGColor;

    UILabel *lbl = [[UILabel alloc] initWithFrame:CGRectMake(14.0, 12.0, w - 28.0, 24.0)];
    lbl.textColor = [UIColor colorWithRed:0xF2/255.0 green:0xEA/255.0 blue:0xEE/255.0 alpha:1.0];
    lbl.font = [UIFont boldSystemFontOfSize:14.0];
    lbl.text = [NSString stringWithFormat:@"С%ld Е%@ · через 5 сек", (long)nextSeason, nextEp.episode];
    [card addSubview:lbl];

    UIButton *playNow = [UIButton buttonWithType:UIButtonTypeSystem];
    playNow.frame = CGRectMake(14.0, 44.0, (w - 38.0) * 0.62, 34.0);
    playNow.backgroundColor = [UIColor colorWithRed:0xC9/255.0 green:0xA6/255.0 blue:0xB6/255.0 alpha:1.0];
    playNow.layer.cornerRadius = 10.0;
    [playNow setTitle:@"▶ Смотреть сейчас" forState:UIControlStateNormal];
    [playNow setTitleColor:[UIColor colorWithRed:0x14/255.0 green:0x0E/255.0 blue:0x12/255.0 alpha:1.0] forState:UIControlStateNormal];
    playNow.titleLabel.font = [UIFont boldSystemFontOfSize:13.0];
    [playNow addTarget:self action:@selector(startPendingNextEpisodeNow) forControlEvents:UIControlEventTouchUpInside];
    [card addSubview:playNow];

    UIButton *cancelBtn = [UIButton buttonWithType:UIButtonTypeSystem];
    cancelBtn.frame = CGRectMake(CGRectGetMaxX(playNow.frame) + 10.0, 44.0, (w - 38.0) * 0.38, 34.0);
    cancelBtn.backgroundColor = [UIColor colorWithRed:0x2B/255.0 green:0x1F/255.0 blue:0x26/255.0 alpha:1.0];
    cancelBtn.layer.cornerRadius = 10.0;
    [cancelBtn setTitle:@"Отмена" forState:UIControlStateNormal];
    [cancelBtn setTitleColor:[UIColor colorWithRed:0xF2/255.0 green:0xEA/255.0 blue:0xEE/255.0 alpha:0.9] forState:UIControlStateNormal];
    cancelBtn.titleLabel.font = [UIFont systemFontOfSize:13.0];
    [cancelBtn addTarget:self action:@selector(dismissNextEpisodeBanner) forControlEvents:UIControlEventTouchUpInside];
    [card addSubview:cancelBtn];

    [self.contentOverlayView addSubview:card];
    self.nextEpisodeBanner = card;
    self.nextEpisodeLabel = lbl;
    self.nextEpisodeTimer = [NSTimer scheduledTimerWithTimeInterval:1.0
                                                             target:self
                                                           selector:@selector(nextEpisodeTimerTick)
                                                           userInfo:nil
                                                            repeats:YES];
}

- (void)nextEpisodeTimerTick {
    self.nextEpisodeCountdown -= 1;
    if (self.nextEpisodeCountdown <= 0) {
        [self startPendingNextEpisodeNow];
        return;
    }
    self.nextEpisodeLabel.text = [NSString stringWithFormat:@"С%ld Е%@ · через %ld сек",
                                  (long)self.pendingNextSeason,
                                  self.pendingNextEpisode.episode ?: @"",
                                  (long)self.nextEpisodeCountdown];
}

- (void)startPendingNextEpisodeNow {
    MVEpisode *ep = self.pendingNextEpisode;
    NSInteger season = self.pendingNextSeason;
    [self dismissNextEpisodeBanner];
    if (!ep) return;
    self.context.season = season;
    self.context.episode = ep.episode;
    self.context.localFilePath = [[MVDownloadManager shared] completedFilePathForKpId:self.context.kpId season:season episode:ep.episode];
    self.context.rawMp4 = [ep mp4ForAudioIndex:self.context.audioIndex maxHeight:self.context.maxHeight];
    self.context.rawHls = [ep hlsForAudioIndex:self.context.audioIndex];
    self.context.resumeSeconds = 0;
    [self loadCurrentContextIntoPlayer];
}

@end
