#import "MVPlayerViewController.h"
#import <AVFoundation/AVFoundation.h>
#import <CoreMedia/CoreMedia.h>
#import "MVLocalProxy.h"
#import "MVStore.h"
#import "MVSourcesService.h"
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
@end

@implementation MVPlayerViewController

- (void)dealloc {
    [self cleanupAllObservers];
}

- (void)viewDidLoad {
    [super viewDidLoad];
    self.view.backgroundColor = [UIColor blackColor];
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

    MVLocalProxy *proxy = [MVLocalProxy shared];
    if (!proxy.running) {
        [proxy start];
    }
    if (!proxy.running) {
        NSString *msg = proxy.startErrorMessage ?: @"Локальный HLS-прокси не запущен.";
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

    [self loadCurrentContextIntoPlayer];
}

- (void)loadCurrentContextIntoPlayer {
    [self detachItemObservers];
    self.didInitialSeek = NO;

    NSURL *playURL = [[MVLocalProxy shared] playURLForRawHls:self.context.rawHls
                                                       audio:self.context.audioIndex
                                                   maxHeight:self.context.maxHeight];
    if (!playURL) {
        MVLog(@"Player: failed to build local play URL for kpId=%@", self.context.kpId);
        [self showPlaybackErrorAlert:@"Не удалось сформировать ссылку на поток."];
        return;
    }

    MVLog(@"Player: loading kpId=%@ s=%ld e=%@ a=%ld h=%ld url=%@",
          self.context.kpId, (long)self.context.season, self.context.episode ?: @"0",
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
            freshHls = sources.movieRawHls;
        } else if ([sources.kind isEqualToString:@"series"]) {
            for (MVSeason *s in sources.seasons) {
                if (s.season == strongSelf.context.season) {
                    for (MVEpisode *ep in s.episodes) {
                        if ([ep.episode isEqualToString:strongSelf.context.episode]) {
                            freshHls = ep.rawHls;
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

    if (self.presentedViewController) return;
    NSString *msg = [NSString stringWithFormat:@"Включить Сезон %ld, серию %@?", (long)nextSeason, nextEp.episode];
    UIAlertController *ac = [UIAlertController alertControllerWithTitle:@"Следующая серия?"
                                                                message:msg
                                                         preferredStyle:UIAlertControllerStyleAlert];
    __weak typeof(self) weakSelf = self;
    [ac addAction:[UIAlertAction actionWithTitle:@"Следующая серия" style:UIAlertActionStyleDefault handler:^(UIAlertAction *a) {
        (void)a;
        weakSelf.context.season = nextSeason;
        weakSelf.context.episode = nextEp.episode;
        weakSelf.context.rawHls = nextEp.rawHls;
        weakSelf.context.resumeSeconds = 0;
        [weakSelf loadCurrentContextIntoPlayer];
    }]];
    [ac addAction:[UIAlertAction actionWithTitle:@"Закрыть" style:UIAlertActionStyleCancel handler:^(UIAlertAction *a) {
        (void)a;
        [weakSelf cleanupAllObservers];
        [weakSelf dismissViewControllerAnimated:YES completion:nil];
    }]];
    [self presentViewController:ac animated:YES completion:nil];
}

@end
