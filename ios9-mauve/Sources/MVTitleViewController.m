#import "MVTitleViewController.h"
#import "MVStore.h"
#import "MVDownloadManager.h"
#import "MVCatalogService.h"
#import "MVSourcesService.h"
#import "MVImageLoader.h"
#import "MVPlayerViewController.h"
#import "MVWebPlayerViewController.h"

@interface MVTitleViewController () <UITableViewDataSource, UITableViewDelegate>
@property (nonatomic, strong) MVMovie *movie;
@property (nonatomic, strong) MVSources *sources;
@property (nonatomic, assign) BOOL loadingSources;
@property (nonatomic, copy) NSString *sourcesErrorText;
@property (nonatomic, assign) NSInteger selectedSeason;
@property (nonatomic, assign) NSInteger selectedAudioIndex;
@property (nonatomic, assign) NSInteger selectedQuality;
@property (nonatomic, assign) CGFloat lastHeaderWidth;

@property (nonatomic, strong) UITableView *tableView;
@property (nonatomic, strong) UIImage *loadedPoster;
@end

@implementation MVTitleViewController

- (instancetype)initWithMovie:(MVMovie *)movie {
    self = [super init];
    if (self) {
        MVMovie *curated = [[MVCatalogService shared] findCuratedByKpId:movie.kpId];
        MVMovie *stored = [[MVStore shared] metaForKpId:movie.kpId];
        MVMovie *base = curated ?: stored ?: movie;
        _movie = [[MVMovie alloc] initWithDictionary:[base toDictionary]];
        if (_movie.title.length == 0 && movie.title.length > 0) _movie.title = movie.title;
        if (_movie.posterUrl.length == 0 && movie.posterUrl.length > 0) _movie.posterUrl = movie.posterUrl;
        _selectedQuality = [[MVStore shared] savedQuality];
        _selectedAudioIndex = [[MVStore shared] savedAudioIndex];
    }
    return self;
}

- (void)viewDidLoad {
    [super viewDidLoad];
    self.title = self.movie.title.length > 0 ? self.movie.title : @"Фильм";
    self.view.backgroundColor = [UIColor colorWithRed:0x14/255.0 green:0x0E/255.0 blue:0x12/255.0 alpha:1.0];

    self.tableView = [[UITableView alloc] initWithFrame:self.view.bounds style:UITableViewStylePlain];
    self.tableView.backgroundColor = [UIColor colorWithRed:0x14/255.0 green:0x0E/255.0 blue:0x12/255.0 alpha:1.0];
    self.tableView.separatorColor = [UIColor colorWithRed:0x34/255.0 green:0x29/255.0 blue:0x31/255.0 alpha:1.0];
    self.tableView.dataSource = self;
    self.tableView.delegate = self;
    self.tableView.rowHeight = 62.0;
    self.tableView.tableFooterView = [[UIView alloc] initWithFrame:CGRectMake(0, 0, 1, 24)];
    [self.view addSubview:self.tableView];

    [self loadPoster];
    if ([self isPlaceholderSynopsis:self.movie.synopsis] &&
        self.movie.title.length > 0 &&
        ![self.movie.title hasPrefix:@"Фильм #"] &&
        ![self.movie.title hasPrefix:@"Сериал #"]) {
        [self fetchSynopsis];
    }
    [[NSNotificationCenter defaultCenter] addObserver:self
                                             selector:@selector(downloadsDidChange)
                                                 name:kMVDownloadsDidChangeNotification
                                               object:nil];
    [self loadSourcesRefresh:NO];
}

- (void)dealloc {
    [[NSNotificationCenter defaultCenter] removeObserver:self];
}

- (void)downloadsDidChange {
    [self rebuildHeader];
    [self.tableView reloadData];
}

- (void)viewWillAppear:(BOOL)animated {
    [super viewWillAppear:animated];
    [self rebuildHeader];
    [self.tableView reloadData];
}

- (void)viewDidLayoutSubviews {
    [super viewDidLayoutSubviews];
    self.tableView.frame = self.view.bounds;
    CGFloat w = self.view.bounds.size.width;
    if (w > 0 && fabs(w - self.lastHeaderWidth) > 1.0) {
        self.lastHeaderWidth = w;
        [self rebuildHeader];
    }
}

#pragma mark - Data Loading

- (BOOL)isPlaceholderSynopsis:(NSString *)s {
    if (s.length < 25) return YES;
    return [s hasPrefix:@"Найдено в каталоге"] || [s hasPrefix:@"Прямой запуск"] || [s hasPrefix:@"Открытие по прямой ссылке"];
}

- (void)loadPoster {
    NSString *url = self.movie.posterUrl;
    if (url.length == 0 && self.movie.kpId.length > 0) {
        url = [NSString stringWithFormat:@"https://st.kp.yandex.net/images/film_big/%@.jpg", self.movie.kpId];
    }
    __weak typeof(self) weakSelf = self;
    [[MVImageLoader shared] loadImageURL:url targetSize:CGSizeMake(160.0, 240.0) completion:^(UIImage *image) {
        if (!weakSelf || !image) return;
        weakSelf.loadedPoster = image;
        [weakSelf rebuildHeader];
    }];
}

- (void)fetchSynopsis {
    __weak typeof(self) weakSelf = self;
    [[MVCatalogService shared] synopsisForMovie:self.movie completion:^(NSString *synopsis) {
        if (!weakSelf || synopsis.length == 0) return;
        weakSelf.movie.synopsis = synopsis;
        [[MVStore shared] saveMeta:weakSelf.movie];
        [weakSelf rebuildHeader];
    }];
}

- (void)loadSourcesRefresh:(BOOL)refresh {
    self.loadingSources = YES;
    self.sourcesErrorText = nil;
    [self rebuildHeader];

    __weak typeof(self) weakSelf = self;
    [[MVSourcesService shared] sourcesForKpId:self.movie.kpId refresh:refresh completion:^(MVSources *sources, NSError *error) {
        __strong typeof(weakSelf) strongSelf = weakSelf;
        if (!strongSelf) return;
        strongSelf.loadingSources = NO;
        strongSelf.sources = sources;
        if (error && (!sources || [sources.kind isEqualToString:@"none"])) {
            strongSelf.sourcesErrorText = error.localizedDescription ?: @"Не удалось загрузить источники";
        } else {
            strongSelf.sourcesErrorText = nil;
        }

        if (sources.title.length > 0 &&
            (strongSelf.movie.title.length == 0 ||
             [strongSelf.movie.title hasPrefix:@"Фильм #"] ||
             [strongSelf.movie.title hasPrefix:@"Сериал #"])) {
            strongSelf.movie.title = sources.title;
            if ([sources.kind isEqualToString:@"series"]) {
                strongSelf.movie.mediaType = @"SERIES";
            }
            strongSelf.title = sources.title;
            [[MVStore shared] saveMeta:strongSelf.movie];
            if ([strongSelf isPlaceholderSynopsis:strongSelf.movie.synopsis]) {
                [strongSelf fetchSynopsis];
            }
        }

        if ([sources.kind isEqualToString:@"series"] && sources.seasons.count > 0) {
            MVProgress *latest = [[MVStore shared] latestSeriesProgressForKpId:strongSelf.movie.kpId];
            NSInteger defSeason = sources.seasons.firstObject.season;
            if (latest && latest.season > 0) {
                for (MVSeason *s in sources.seasons) {
                    if (s.season == latest.season) {
                        defSeason = s.season;
                        break;
                    }
                }
            }
            if (strongSelf.selectedSeason <= 0) {
                strongSelf.selectedSeason = defSeason;
            }
        }

        NSArray<NSString *> *audio = [strongSelf currentAudioNames];
        strongSelf.selectedAudioIndex = [strongSelf resolvePreferredAudioIndexForNames:audio];

        [strongSelf rebuildHeader];
        [strongSelf.tableView reloadData];
    }];
}

#pragma mark - Helpers

- (MVSeason *)currentSeasonObject {
    if (!self.sources || ![self.sources.kind isEqualToString:@"series"]) return nil;
    for (MVSeason *s in self.sources.seasons) {
        if (s.season == self.selectedSeason) return s;
    }
    return self.sources.seasons.firstObject;
}

- (NSArray<NSString *> *)currentAudioNames {
    if (!self.sources) return @[];
    if ([self.sources.kind isEqualToString:@"movie"]) {
        return self.sources.movieAudioNames ?: @[];
    }
    MVSeason *s = [self currentSeasonObject];
    if (s.episodes.count > 0) {
        return s.episodes.firstObject.audioNames ?: @[];
    }
    return @[];
}

- (UIButton *)makeButtonWithTitle:(NSString *)title primary:(BOOL)primary target:(id)target action:(SEL)action {
    UIButton *btn = [UIButton buttonWithType:UIButtonTypeSystem];
    [btn setTitle:title forState:UIControlStateNormal];
    btn.titleLabel.font = [UIFont boldSystemFontOfSize:15.0];
    btn.titleLabel.lineBreakMode = NSLineBreakByTruncatingTail;
    btn.contentEdgeInsets = UIEdgeInsetsMake(0, 14.0, 0, 14.0);
    btn.layer.cornerRadius = 9.0;
    if (primary) {
        btn.backgroundColor = [UIColor colorWithRed:0xC9/255.0 green:0xA6/255.0 blue:0xB6/255.0 alpha:1.0];
        [btn setTitleColor:[UIColor colorWithRed:0x14/255.0 green:0x0E/255.0 blue:0x12/255.0 alpha:1.0] forState:UIControlStateNormal];
    } else {
        btn.backgroundColor = [UIColor colorWithRed:0x2A/255.0 green:0x20/255.0 blue:0x27/255.0 alpha:1.0];
        [btn setTitleColor:[UIColor colorWithRed:0xF2/255.0 green:0xEA/255.0 blue:0xEE/255.0 alpha:1.0] forState:UIControlStateNormal];
        btn.layer.borderWidth = 1.0;
        btn.layer.borderColor = [UIColor colorWithRed:0x3F/255.0 green:0x31/255.0 blue:0x3A/255.0 alpha:1.0].CGColor;
    }
    [btn addTarget:target action:action forControlEvents:UIControlEventTouchUpInside];
    return btn;
}

- (CGFloat)layoutButtonFlow:(NSArray<UIButton *> *)buttons inContainer:(UIView *)container startY:(CGFloat)startY maxWidth:(CGFloat)maxW leftX:(CGFloat)leftX {
    CGFloat x = leftX;
    CGFloat y = startY;
    CGFloat rowH = 44.0;
    CGFloat gap = 10.0;

    for (UIButton *btn in buttons) {
        [btn sizeToFit];
        CGFloat bw = MIN(maxW, MAX(90.0, btn.bounds.size.width + 6.0));
        if (x > leftX && (x - leftX + bw) > maxW) {
            x = leftX;
            y += rowH + gap;
        }
        btn.frame = CGRectMake(x, y, bw, rowH);
        [container addSubview:btn];
        x += bw + gap;
    }
    return buttons.count > 0 ? (y + rowH) : startY;
}

#pragma mark - Header Layout

- (void)rebuildHeader {
    CGFloat width = self.tableView.bounds.size.width;
    if (width < 320.0) width = 768.0;
    CGFloat pad = 18.0;
    CGFloat contentW = width - pad * 2.0;

    UIView *header = [[UIView alloc] initWithFrame:CGRectMake(0, 0, width, 400.0)];
    header.backgroundColor = [UIColor colorWithRed:0x14/255.0 green:0x0E/255.0 blue:0x12/255.0 alpha:1.0];

    // Hero card
    UIView *heroCard = [[UIView alloc] initWithFrame:CGRectZero];
    heroCard.backgroundColor = [UIColor colorWithRed:0x21/255.0 green:0x1A/255.0 blue:0x1F/255.0 alpha:1.0];
    heroCard.layer.cornerRadius = 12.0;
    heroCard.layer.borderWidth = 1.0;
    heroCard.layer.borderColor = [UIColor colorWithRed:0x34/255.0 green:0x29/255.0 blue:0x31/255.0 alpha:1.0].CGColor;
    [header addSubview:heroCard];

    CGFloat innerPad = 16.0;
    CGFloat posterW = 160.0;
    CGFloat posterH = 240.0;
    UIImageView *posterIV = [[UIImageView alloc] initWithFrame:CGRectMake(innerPad, innerPad, posterW, posterH)];
    posterIV.backgroundColor = [UIColor colorWithRed:0x2B/255.0 green:0x22/255.0 blue:0x28/255.0 alpha:1.0];
    posterIV.contentMode = UIViewContentModeScaleAspectFill;
    posterIV.clipsToBounds = YES;
    posterIV.layer.cornerRadius = 8.0;
    posterIV.image = self.loadedPoster;
    [heroCard addSubview:posterIV];

    CGFloat textX = innerPad + posterW + 18.0;
    CGFloat textW = contentW - textX - innerPad;
    CGFloat curY = innerPad;

    UILabel *titleLbl = [[UILabel alloc] initWithFrame:CGRectZero];
    titleLbl.text = self.movie.title.length > 0 ? self.movie.title : [NSString stringWithFormat:@"Фильм #%@", self.movie.kpId];
    titleLbl.textColor = [UIColor colorWithRed:0xF2/255.0 green:0xEA/255.0 blue:0xEE/255.0 alpha:1.0];
    titleLbl.font = [UIFont boldSystemFontOfSize:24.0];
    titleLbl.numberOfLines = 0;
    CGSize titleSz = [titleLbl.text boundingRectWithSize:CGSizeMake(textW, 200.0)
                                                 options:NSStringDrawingUsesLineFragmentOrigin
                                              attributes:@{ NSFontAttributeName: titleLbl.font }
                                                 context:nil].size;
    titleLbl.frame = CGRectMake(textX, curY, textW, ceil(titleSz.height));
    [heroCard addSubview:titleLbl];
    curY = CGRectGetMaxY(titleLbl.frame) + 4.0;

    if (self.movie.originalTitle.length > 0) {
        UILabel *origLbl = [[UILabel alloc] initWithFrame:CGRectMake(textX, curY, textW, 20.0)];
        origLbl.text = self.movie.originalTitle;
        origLbl.textColor = [UIColor colorWithRed:0xA8/255.0 green:0x99/255.0 blue:0xA2/255.0 alpha:1.0];
        origLbl.font = [UIFont systemFontOfSize:15.0];
        [heroCard addSubview:origLbl];
        curY = CGRectGetMaxY(origLbl.frame) + 6.0;
    }

    NSMutableArray<NSString *> *metaParts = [NSMutableArray array];
    if (self.movie.ratingKp > 0.0) [metaParts addObject:[NSString stringWithFormat:@"★ %.1f", self.movie.ratingKp]];
    if (self.movie.year > 0) [metaParts addObject:[NSString stringWithFormat:@"%ld", (long)self.movie.year]];
    if ([self.movie isSeries] || [self.sources.kind isEqualToString:@"series"]) [metaParts addObject:@"Сериал"];
    if (self.movie.duration.length > 0) [metaParts addObject:self.movie.duration];
    if (metaParts.count > 0) {
        UILabel *metaLbl = [[UILabel alloc] initWithFrame:CGRectMake(textX, curY, textW, 22.0)];
        metaLbl.text = [metaParts componentsJoinedByString:@" · "];
        metaLbl.textColor = [UIColor colorWithRed:0xE8/255.0 green:0xCC/255.0 blue:0x7A/255.0 alpha:1.0];
        metaLbl.font = [UIFont boldSystemFontOfSize:14.0];
        [heroCard addSubview:metaLbl];
        curY = CGRectGetMaxY(metaLbl.frame) + 10.0;
    }

    if (![self isPlaceholderSynopsis:self.movie.synopsis]) {
        UILabel *synLbl = [[UILabel alloc] initWithFrame:CGRectZero];
        synLbl.text = self.movie.synopsis;
        synLbl.textColor = [UIColor colorWithRed:0xD8/255.0 green:0xCB/255.0 blue:0xD2/255.0 alpha:1.0];
        synLbl.font = [UIFont systemFontOfSize:15.0];
        synLbl.numberOfLines = 0;
        CGSize synSz = [synLbl.text boundingRectWithSize:CGSizeMake(textW, 1000.0)
                                                 options:NSStringDrawingUsesLineFragmentOrigin
                                              attributes:@{ NSFontAttributeName: synLbl.font }
                                                 context:nil].size;
        synLbl.frame = CGRectMake(textX, curY, textW, ceil(synSz.height) + 2.0);
        [heroCard addSubview:synLbl];
        curY = CGRectGetMaxY(synLbl.frame) + 12.0;
    }

    CGFloat heroH = MAX(innerPad + posterH + innerPad, curY + innerPad);
    heroCard.frame = CGRectMake(pad, pad, contentW, heroH);

    // Controls card
    CGFloat ctrlTop = CGRectGetMaxY(heroCard.frame) + 14.0;
    UIView *ctrlCard = [[UIView alloc] initWithFrame:CGRectZero];
    ctrlCard.backgroundColor = [UIColor colorWithRed:0x21/255.0 green:0x1A/255.0 blue:0x1F/255.0 alpha:1.0];
    ctrlCard.layer.cornerRadius = 12.0;
    ctrlCard.layer.borderWidth = 1.0;
    ctrlCard.layer.borderColor = [UIColor colorWithRed:0x34/255.0 green:0x29/255.0 blue:0x31/255.0 alpha:1.0].CGColor;
    [header addSubview:ctrlCard];

    CGFloat cy = 14.0;
    CGFloat innerW = contentW - innerPad * 2.0;

    // Status message when loading / unavailable
    NSString *statusMsg = nil;
    if (self.loadingSources) {
        statusMsg = @"Загружаем источники видео...";
    } else if (self.sourcesErrorText.length > 0) {
        statusMsg = [NSString stringWithFormat:@"Ошибка: %@", self.sourcesErrorText];
    } else if (self.sources && [self.sources.kind isEqualToString:@"none"]) {
        if (self.sources.blocked) {
            statusMsg = @"Видео заблокировано правообладателем.";
        } else if (self.sources.fallbacks.count > 0) {
            NSMutableArray<NSString *> *names = [NSMutableArray array];
            for (MVFallbackLink *fb in self.sources.fallbacks) {
                NSString *name = fb.label.length > 0 ? fb.label : (fb.type.length > 0 ? fb.type : @"Веб-плеер");
                [names addObject:name];
            }
            statusMsg = [NSString stringWithFormat:@"Нет совместимого источника HLS (найдены только веб-плееры: %@).", [names componentsJoinedByString:@", "]];
        } else {
            statusMsg = @"Нет совместимого источника для iOS 9.";
        }
    }

    if (statusMsg.length > 0) {
        UILabel *stLbl = [[UILabel alloc] initWithFrame:CGRectZero];
        stLbl.text = statusMsg;
        stLbl.textColor = [UIColor colorWithRed:0xD2/255.0 green:0xC4/255.0 blue:0xCC/255.0 alpha:1.0];
        stLbl.font = [UIFont systemFontOfSize:15.0];
        stLbl.numberOfLines = 0;
        CGSize sz = [stLbl.text boundingRectWithSize:CGSizeMake(innerW, 200.0)
                                             options:NSStringDrawingUsesLineFragmentOrigin
                                          attributes:@{ NSFontAttributeName: stLbl.font }
                                             context:nil].size;
        stLbl.frame = CGRectMake(innerPad, cy, innerW, ceil(sz.height) + 2.0);
        [ctrlCard addSubview:stLbl];
        cy = CGRectGetMaxY(stLbl.frame) + 12.0;
    }

    // Build action buttons
    NSMutableArray<UIButton *> *buttons = [NSMutableArray array];
    BOOL isMovieReady = (!self.loadingSources && [self.sources.kind isEqualToString:@"movie"] &&
                         (self.sources.movieRawHls.length > 0 || [self.sources movieMp4ForAudioIndex:self.selectedAudioIndex maxHeight:self.selectedQuality].length > 0));
    BOOL isSeriesReady = (!self.loadingSources && [self.sources.kind isEqualToString:@"series"] && self.sources.seasons.count > 0);

    // 1. Offline file check (works even with Wi-Fi off!)
    MVDownloadItem *movieDl = [[MVDownloadManager shared] downloadForKpId:self.movie.kpId season:0 episode:@"0"];
    NSString *offlineMoviePath = [[MVDownloadManager shared] completedFilePathForKpId:self.movie.kpId season:0 episode:@"0"];
    if (offlineMoviePath.length > 0) {
        NSString *offTitle = [NSString stringWithFormat:@"▶ Смотреть офлайн (%@)",
                              [MVDownloadManager formatBytes:movieDl.totalBytes]];
        [buttons addObject:[self makeButtonWithTitle:offTitle primary:YES target:self action:@selector(playOfflineMovieTapped)]];
    }

    // 2. Active source (Auto-selected live working source OR user's Manual choice)
    MVSourceCandidate *activeCand = [self activeSourceCandidate];
    if (activeCand) {
        BOOL primaryPlay = (offlineMoviePath.length == 0);
        if ([activeCand.mode isEqualToString:@"web"]) {
            NSString *webTitle = [NSString stringWithFormat:@"▶ Смотреть (%@)", activeCand.label ?: @"Веб-плеер"];
            [buttons addObject:[self makeButtonWithTitle:webTitle primary:primaryPlay target:self action:@selector(playActiveSourceTapped)]];
        } else if (isMovieReady) {
            MVProgress *prog = [[MVStore shared] progressForKpId:self.movie.kpId season:0 episode:@"0"];
            BOOL canResume = (prog && prog.position > 10.0 && !prog.watched);
            NSString *playTitle = canResume
                ? [NSString stringWithFormat:@"▶ Продолжить с %@", [MVStore formatTime:prog.position]]
                : @"▶ Смотреть";
            [buttons addObject:[self makeButtonWithTitle:playTitle primary:primaryPlay target:self action:@selector(playActiveSourceTapped)]];
            if (canResume) {
                [buttons addObject:[self makeButtonWithTitle:@"С начала" primary:NO target:self action:@selector(playMovieFromStartTapped)]];
            }
        } else if (isSeriesReady) {
            MVProgress *latest = [[MVStore shared] latestSeriesProgressForKpId:self.movie.kpId];
            if (latest && latest.season > 0) {
                NSString *contTitle = latest.watched
                    ? [NSString stringWithFormat:@"▶ Продолжить (С%ld)", (long)latest.season]
                    : [NSString stringWithFormat:@"▶ Продолжить С%ld Е%@ (%@)", (long)latest.season, latest.episode, [MVStore formatTime:latest.position]];
                [buttons addObject:[self makeButtonWithTitle:contTitle primary:primaryPlay target:self action:@selector(continueSeriesTapped)]];
            } else {
                [buttons addObject:[self makeButtonWithTitle:@"▶ Смотреть 1 серию" primary:primaryPlay target:self action:@selector(playFirstEpisodeTapped)]];
            }
        }
    }

    // 3. Auto / Manual Source Picker button
    if (!self.loadingSources && self.sources.candidates.count > 0) {
        BOOL isAuto = [[[MVStore shared] sourceSelectionMode] isEqualToString:@"auto"];
        NSString *shortName = [self shortLabelForCandidate:activeCand];
        NSString *srcBtnTitle = isAuto
            ? [NSString stringWithFormat:@"Авто: %@ ▾", shortName]
            : [NSString stringWithFormat:@"Ручной: %@ ▾", shortName];
        [buttons addObject:[self makeButtonWithTitle:srcBtnTitle primary:NO target:self action:@selector(pickSourceModeTapped:)]];
    }

    // 4. Offline Download button for movies
    if (![self.sources.kind isEqualToString:@"series"]) {
        NSString *dlMp4 = [self.sources movieMp4ForAudioIndex:self.selectedAudioIndex maxHeight:self.selectedQuality];
        if (movieDl && [movieDl.status isEqualToString:@"downloading"]) {
            NSInteger pct = (NSInteger)llround(movieDl.progress * 100.0);
            NSString *dlTitle = [NSString stringWithFormat:@"↓ %ld%% (Отмена)", (long)pct];
            [buttons addObject:[self makeButtonWithTitle:dlTitle primary:NO target:self action:@selector(downloadButtonTapped:)]];
        } else if (offlineMoviePath.length > 0) {
            [buttons addObject:[self makeButtonWithTitle:@"Удалить офлайн" primary:NO target:self action:@selector(downloadButtonTapped:)]];
        } else if (dlMp4.length > 0) {
            [buttons addObject:[self makeButtonWithTitle:@"↓ Скачать" primary:NO target:self action:@selector(downloadButtonTapped:)]];
        }
    }

    BOOL fav = [[MVStore shared] isFavorite:self.movie.kpId];
    [buttons addObject:[self makeButtonWithTitle:(fav ? @"♥ В избранном" : @"♡ В избранное")
                                         primary:NO
                                          target:self
                                          action:@selector(toggleFavoriteTapped)]];

    if (isMovieReady || isSeriesReady) {
        NSArray<NSString *> *audioNames = [self currentAudioNames];
        NSString *dubName = (audioNames.count > 0 && (NSUInteger)self.selectedAudioIndex < audioNames.count)
            ? audioNames[self.selectedAudioIndex]
            : @"По умолчанию";
        NSString *dubBtnTitle = [NSString stringWithFormat:@"Озвучка: %@", dubName];
        [buttons addObject:[self makeButtonWithTitle:dubBtnTitle primary:NO target:self action:@selector(pickAudioTapped:)]];

        NSString *qBtnTitle = [NSString stringWithFormat:@"Качество: %ldp", (long)self.selectedQuality];
        [buttons addObject:[self makeButtonWithTitle:qBtnTitle primary:NO target:self action:@selector(pickQualityTapped:)]];
    }

    if (isSeriesReady) {
        MVSeason *curSeason = [self currentSeasonObject];
        NSString *sBtnTitle = [NSString stringWithFormat:@"Сезон %ld ▾", (long)(curSeason ? curSeason.season : 1)];
        [buttons addObject:[self makeButtonWithTitle:sBtnTitle primary:NO target:self action:@selector(pickSeasonTapped:)]];
    }

    [buttons addObject:[self makeButtonWithTitle:@"На ПК" primary:NO target:self action:@selector(sendToPcTapped)]];
    [buttons addObject:[self makeButtonWithTitle:@"Обновить" primary:NO target:self action:@selector(refreshTapped)]];

    cy = [self layoutButtonFlow:buttons inContainer:ctrlCard startY:cy maxWidth:innerW leftX:innerPad];
    cy += 14.0;

    ctrlCard.frame = CGRectMake(pad, ctrlTop, contentW, cy);
    CGFloat totalH = CGRectGetMaxY(ctrlCard.frame) + 14.0;

    if (isSeriesReady) {
        UILabel *epHdr = [[UILabel alloc] initWithFrame:CGRectMake(pad + 4.0, totalH, contentW - 8.0, 26.0)];
        MVSeason *curSeason = [self currentSeasonObject];
        NSInteger watchedCnt = [[MVStore shared] watchedCountForKpId:self.movie.kpId season:curSeason.season];
        epHdr.text = [NSString stringWithFormat:@"Сезон %ld — просмотрено %ld из %lu (свайп: отметка / скачать)",
                      (long)curSeason.season, (long)watchedCnt, (unsigned long)curSeason.episodes.count];
        epHdr.textColor = [UIColor colorWithRed:0xF2/255.0 green:0xEA/255.0 blue:0xEE/255.0 alpha:1.0];
        epHdr.font = [UIFont boldSystemFontOfSize:16.0];
        [header addSubview:epHdr];
        totalH = CGRectGetMaxY(epHdr.frame) + 8.0;
    }

    header.frame = CGRectMake(0, 0, width, totalH);
    self.tableView.tableHeaderView = header;
}

#pragma mark - Source Selection (Auto / Manual) & Downloads

- (MVSourceCandidate *)activeSourceCandidate {
    if (!self.sources || self.sources.candidates.count == 0) return nil;
    NSString *mode = [[MVStore shared] sourceSelectionMode];
    if ([mode isEqualToString:@"manual"]) {
        NSString *wanted = [[MVStore shared] manualSourceId];
        for (MVSourceCandidate *c in self.sources.candidates) {
            if ([c.sourceId isEqualToString:wanted]) return c;
        }
    }
    return self.sources.autoSelectedCandidate ?: self.sources.candidates.firstObject;
}

- (NSString *)shortLabelForCandidate:(MVSourceCandidate *)c {
    if (!c) return @"Источник";
    if ([c.sourceId isEqualToString:@"TURBO_MP4"]) return @"Turbo MP4";
    if ([c.sourceId isEqualToString:@"TURBO_HLS"]) return @"Turbo HLS";
    if ([c.sourceId isEqualToString:@"COLLAPS_HLS"]) return @"Collaps HLS";
    if ([c.sourceId isEqualToString:@"TURBO_WEB"]) return @"Turbo Веб";
    return c.label.length > 18 ? [[c.label substringToIndex:18] stringByAppendingString:@"…"] : (c.label ?: c.sourceId);
}

- (void)pickSourceModeTapped:(UIButton *)sender {
    if (self.sources.candidates.count == 0) return;
    BOOL isAuto = [[[MVStore shared] sourceSelectionMode] isEqualToString:@"auto"];
    NSString *curManual = [[MVStore shared] manualSourceId];
    UIAlertController *ac = [UIAlertController alertControllerWithTitle:@"Источник видео"
                                                                message:@"Автоподбор проверяет источники и выбирает рабочий. Можно переключить на ручной режим."
                                                         preferredStyle:UIAlertControllerStyleActionSheet];
    __weak typeof(self) weakSelf = self;
    NSString *autoTitle = isAuto ? @"✓ Автоподбор рабочего источника" : @"Автоподбор рабочего источника";
    [ac addAction:[UIAlertAction actionWithTitle:autoTitle style:UIAlertActionStyleDefault handler:^(UIAlertAction *a) {
        (void)a;
        [[MVStore shared] setSourceSelectionMode:@"auto"];
        [weakSelf rebuildHeader];
    }]];

    for (MVSourceCandidate *c in self.sources.candidates) {
        NSString *badge = c.healthy
            ? [NSString stringWithFormat:@"✓ %ld мс", (long)c.latencyMs]
            : @"✕ сбой";
        BOOL sel = (!isAuto && [curManual isEqualToString:c.sourceId]);
        NSString *title = [NSString stringWithFormat:@"%@%@ (%@)",
                           sel ? @"● " : @"",
                           c.label ?: c.sourceId,
                           badge];
        [ac addAction:[UIAlertAction actionWithTitle:title style:UIAlertActionStyleDefault handler:^(UIAlertAction *a) {
            (void)a;
            [[MVStore shared] setSourceSelectionMode:@"manual"];
            [[MVStore shared] setManualSourceId:c.sourceId];
            [weakSelf rebuildHeader];
        }]];
    }
    [ac addAction:[UIAlertAction actionWithTitle:@"Отмена" style:UIAlertActionStyleCancel handler:nil]];
    ac.popoverPresentationController.sourceView = sender;
    ac.popoverPresentationController.sourceRect = sender.bounds;
    [self presentViewController:ac animated:YES completion:nil];
}

- (void)playActiveSourceTapped {
    MVSourceCandidate *cand = [self activeSourceCandidate];
    if (!cand) return;
    if ([cand.mode isEqualToString:@"web"]) {
        [self openWebPlayerForCandidate:cand];
        return;
    }
    if ([self.sources.kind isEqualToString:@"series"]) {
        MVProgress *latest = [[MVStore shared] latestSeriesProgressForKpId:self.movie.kpId];
        if (latest && latest.season > 0) {
            [self continueSeriesTapped];
        } else {
            [self playFirstEpisodeTapped];
        }
        return;
    }
    [self playMovieTapped];
}

- (void)openWebPlayerForCandidate:(MVSourceCandidate *)cand {
    if (self.sources.fallbacks.count == 0) return;
    NSInteger idx = 0;
    for (NSUInteger i = 0; i < self.sources.fallbacks.count; i++) {
        if ([self.sources.fallbacks[i].url isEqualToString:cand.url]) {
            idx = (NSInteger)i;
            break;
        }
    }
    MVWebPlayerViewController *webVC = [[MVWebPlayerViewController alloc] initWithMovie:self.movie
                                                                              fallbacks:self.sources.fallbacks
                                                                           initialIndex:idx];
    [self presentViewController:webVC animated:YES completion:nil];
}

- (void)playOfflineMovieTapped {
    NSString *path = [[MVDownloadManager shared] completedFilePathForKpId:self.movie.kpId season:0 episode:@"0"];
    if (path.length == 0) return;
    MVProgress *prog = [[MVStore shared] progressForKpId:self.movie.kpId season:0 episode:@"0"];
    double resume = (prog && prog.position > 10.0 && !prog.watched) ? prog.position : 0.0;
    [self presentPlayerWithSeason:0 episode:@"0" rawHls:nil rawMp4:nil localFilePath:path resumeSec:resume];
}

- (void)downloadButtonTapped:(UIButton *)sender {
    NSString *key = [MVDownloadManager keyForKpId:self.movie.kpId season:0 episode:@"0"];
    MVDownloadItem *dl = [[MVDownloadManager shared] downloadForKpId:self.movie.kpId season:0 episode:@"0"];
    if (dl && [dl.status isEqualToString:@"downloading"]) {
        [[MVDownloadManager shared] cancelDownloadForKey:key];
        return;
    }
    if (dl && [dl.status isEqualToString:@"completed"]) {
        UIAlertController *ac = [UIAlertController alertControllerWithTitle:@"Офлайн-файл"
                                                                    message:[NSString stringWithFormat:@"%@ · %ldp (%@)",
                                                                             self.movie.title, (long)dl.quality,
                                                                             [MVDownloadManager formatBytes:dl.totalBytes]]
                                                             preferredStyle:UIAlertControllerStyleActionSheet];
        [ac addAction:[UIAlertAction actionWithTitle:@"▶ Смотреть офлайн" style:UIAlertActionStyleDefault handler:^(UIAlertAction *a) {
            (void)a;
            [self playOfflineMovieTapped];
        }]];
        [ac addAction:[UIAlertAction actionWithTitle:@"Удалить с iPad" style:UIAlertActionStyleDestructive handler:^(UIAlertAction *a) {
            (void)a;
            [[MVDownloadManager shared] deleteDownloadForKey:key];
        }]];
        [ac addAction:[UIAlertAction actionWithTitle:@"Отмена" style:UIAlertActionStyleCancel handler:nil]];
        ac.popoverPresentationController.sourceView = sender;
        ac.popoverPresentationController.sourceRect = sender.bounds;
        [self presentViewController:ac animated:YES completion:nil];
        return;
    }

    // Pick quality to download
    UIAlertController *ac = [UIAlertController alertControllerWithTitle:@"Скачать для офлайн-просмотра"
                                                                message:@"Выберите качество MP4 (рекомендуем 480p или 720p для iPad)"
                                                         preferredStyle:UIAlertControllerStyleActionSheet];
    NSArray<NSString *> *audioNames = [self currentAudioNames];
    NSString *dubName = (audioNames.count > 0 && (NSUInteger)self.selectedAudioIndex < audioNames.count)
        ? audioNames[self.selectedAudioIndex] : @"Основная";
    __weak typeof(self) weakSelf = self;
    NSArray<NSNumber *> *quals = @[@360, @480, @720, @1080];
    for (NSNumber *qNum in quals) {
        NSInteger q = qNum.integerValue;
        NSString *u = [self.sources movieMp4ForAudioIndex:self.selectedAudioIndex maxHeight:q];
        if (u.length == 0) continue;
        NSString *lbl = (q == 720) ? @"720p HD (рекомендуется)" : [NSString stringWithFormat:@"%ldp MP4", (long)q];
        [ac addAction:[UIAlertAction actionWithTitle:lbl style:UIAlertActionStyleDefault handler:^(UIAlertAction *a) {
            (void)a;
            [[MVStore shared] saveMeta:weakSelf.movie];
            [[MVDownloadManager shared] startDownloadForMovie:weakSelf.movie
                                                       season:0
                                                      episode:@"0"
                                                          url:u
                                                      quality:q
                                                    audioName:dubName];
        }]];
    }
    [ac addAction:[UIAlertAction actionWithTitle:@"Отмена" style:UIAlertActionStyleCancel handler:nil]];
    ac.popoverPresentationController.sourceView = sender;
    ac.popoverPresentationController.sourceRect = sender.bounds;
    [self presentViewController:ac animated:YES completion:nil];
}

#pragma mark - Actions

- (void)toggleFavoriteTapped {
    [[MVStore shared] toggleFavorite:self.movie];
    [self rebuildHeader];
}

- (void)refreshTapped {
    [self loadSourcesRefresh:YES];
}

- (void)openWebPlayerTapped {
    if (self.sources.fallbacks.count == 0) return;
    MVWebPlayerViewController *webVC = [[MVWebPlayerViewController alloc] initWithMovie:self.movie
                                                                              fallbacks:self.sources.fallbacks
                                                                           initialIndex:0];
    [self presentViewController:webVC animated:YES completion:nil];
}

- (void)sendToPcTapped {
    NSString *savedHost = [[MVStore shared] handoffHost];
    NSString *savedPin = [[MVStore shared] handoffPin];
    if (savedHost.length == 0 || savedPin.length == 0) {
        [self promptHandoffConfigAndSend:YES];
        return;
    }
    [self pushMovieToPcHost:savedHost pin:savedPin];
}

- (void)promptHandoffConfigAndSend:(BOOL)sendAfter {
    UIAlertController *ac = [UIAlertController alertControllerWithTitle:@"Handoff на Mauve PC"
                                                                message:@"Введите IP компьютера (из Mauve PC → Handoff) и 6-значный PIN:"
                                                         preferredStyle:UIAlertControllerStyleAlert];
    [ac addTextFieldWithConfigurationHandler:^(UITextField *tf) {
        tf.placeholder = @"192.168.1.15:4177";
        tf.text = [[MVStore shared] handoffHost];
        tf.keyboardType = UIKeyboardTypeNumbersAndPunctuation;
    }];
    [ac addTextFieldWithConfigurationHandler:^(UITextField *tf) {
        tf.placeholder = @"6-значный PIN";
        tf.text = [[MVStore shared] handoffPin];
        tf.keyboardType = UIKeyboardTypeNumberPad;
    }];
    __weak typeof(self) weakSelf = self;
    [ac addAction:[UIAlertAction actionWithTitle:@"Отправить" style:UIAlertActionStyleDefault handler:^(UIAlertAction *a) {
        (void)a;
        NSString *h = [ac.textFields[0].text stringByTrimmingCharactersInSet:[NSCharacterSet whitespaceAndNewlineCharacterSet]];
        NSString *p = [ac.textFields[1].text stringByTrimmingCharactersInSet:[NSCharacterSet whitespaceAndNewlineCharacterSet]];
        [[MVStore shared] setHandoffHost:h];
        [[MVStore shared] setHandoffPin:p];
        if (sendAfter && h.length > 0 && p.length > 0) {
            [weakSelf pushMovieToPcHost:h pin:p];
        }
    }]];
    [ac addAction:[UIAlertAction actionWithTitle:@"Отмена" style:UIAlertActionStyleCancel handler:nil]];
    [self presentViewController:ac animated:YES completion:nil];
}

- (void)pushMovieToPcHost:(NSString *)rawHost pin:(NSString *)pin {
    NSString *host = [rawHost stringByTrimmingCharactersInSet:[NSCharacterSet whitespaceAndNewlineCharacterSet]];
    if (![host hasPrefix:@"http://"] && ![host hasPrefix:@"https://"]) {
        if ([host rangeOfString:@":"].location == NSNotFound) {
            host = [host stringByAppendingString:@":4177"];
        }
        host = [@"http://" stringByAppendingString:host];
    }
    while ([host hasSuffix:@"/"]) host = [host substringToIndex:host.length - 1];
    NSURL *url = [NSURL URLWithString:[host stringByAppendingString:@"/api/handoff/push"]];
    if (!url) {
        [self showHandoffAlert:@"Некорректный адрес ПК" allowEdit:YES];
        return;
    }

    MVProgress *prog = [self.movie isSeries]
        ? [[MVStore shared] latestSeriesProgressForKpId:self.movie.kpId]
        : [[MVStore shared] progressForKpId:self.movie.kpId season:0 episode:@"0"];
    NSDictionary *body = @{
        @"kpId": self.movie.kpId ?: @"",
        @"title": self.movie.title ?: @"Фильм",
        @"mediaType": [self.movie isSeries] ? @"SERIES" : @"FILM",
        @"positionSeconds": @((long)MAX(0.0, prog ? prog.position : 0.0)),
        @"posterUrl": self.movie.posterUrl ?: @"",
        @"fromDevice": @"iPad (iOS 9)"
    };
    NSData *jsonData = [NSJSONSerialization dataWithJSONObject:body options:0 error:nil];
    NSMutableURLRequest *req = [NSMutableURLRequest requestWithURL:url];
    req.HTTPMethod = @"POST";
    req.timeoutInterval = 6.0;
    [req setValue:@"application/json; charset=utf-8" forHTTPHeaderField:@"Content-Type"];
    [req setValue:pin forHTTPHeaderField:@"X-Mauve-Pin"];
    req.HTTPBody = jsonData;

    __weak typeof(self) weakSelf = self;
    [[[NSURLSession sharedSession] dataTaskWithRequest:req completionHandler:^(NSData *data, NSURLResponse *resp, NSError *err) {
        (void)data;
        NSInteger code = [resp isKindOfClass:[NSHTTPURLResponse class]] ? ((NSHTTPURLResponse *)resp).statusCode : 0;
        dispatch_async(dispatch_get_main_queue(), ^{
            if (!weakSelf) return;
            if (err || code < 200 || code >= 300) {
                NSString *msg = (code == 401 || code == 403)
                    ? @"Неверный PIN-код сопряжения"
                    : @"Не удалось отправить на ПК. Проверьте Wi-Fi и адрес.";
                [weakSelf showHandoffAlert:msg allowEdit:YES];
            } else {
                [weakSelf showHandoffAlert:[NSString stringWithFormat:@"Отправлено на ПК: «%@»", weakSelf.movie.title] allowEdit:NO];
            }
        });
    }] resume];
}

- (void)showHandoffAlert:(NSString *)msg allowEdit:(BOOL)allowEdit {
    UIAlertController *ac = [UIAlertController alertControllerWithTitle:@"Handoff"
                                                                message:msg
                                                         preferredStyle:UIAlertControllerStyleAlert];
    __weak typeof(self) weakSelf = self;
    if (allowEdit) {
        [ac addAction:[UIAlertAction actionWithTitle:@"Настроить IP/PIN" style:UIAlertActionStyleDefault handler:^(UIAlertAction *a) {
            (void)a;
            [weakSelf promptHandoffConfigAndSend:YES];
        }]];
    }
    [ac addAction:[UIAlertAction actionWithTitle:@"OK" style:UIAlertActionStyleCancel handler:nil]];
    [self presentViewController:ac animated:YES completion:nil];
}

- (NSInteger)resolvePreferredAudioIndexForNames:(NSArray<NSString *> *)audioNames {
    if (audioNames.count == 0) return 0;
    NSString *preferred = [[MVStore shared] preferredAudioNameForKpId:self.movie.kpId];
    if (preferred.length > 0) {
        NSString *prefLow = [[preferred lowercaseString] stringByTrimmingCharactersInSet:[NSCharacterSet whitespaceAndNewlineCharacterSet]];
        for (NSUInteger i = 0; i < audioNames.count; i++) {
            NSString *cand = [[audioNames[i] lowercaseString] stringByTrimmingCharactersInSet:[NSCharacterSet whitespaceAndNewlineCharacterSet]];
            if ([cand isEqualToString:prefLow]) return (NSInteger)i;
        }
        for (NSUInteger i = 0; i < audioNames.count; i++) {
            NSString *cand = [audioNames[i] lowercaseString];
            if ([cand rangeOfString:prefLow].location != NSNotFound || [prefLow rangeOfString:cand].location != NSNotFound) {
                return (NSInteger)i;
            }
        }
    }
    if (self.selectedAudioIndex >= 0 && (NSUInteger)self.selectedAudioIndex < audioNames.count) {
        return self.selectedAudioIndex;
    }
    return 0;
}

- (void)pickAudioTapped:(UIButton *)sender {
    NSArray<NSString *> *audioNames = [self currentAudioNames];
    if (audioNames.count == 0) return;

    UIAlertController *ac = [UIAlertController alertControllerWithTitle:@"Выберите озвучку"
                                                                message:nil
                                                         preferredStyle:UIAlertControllerStyleActionSheet];
    __weak typeof(self) weakSelf = self;
    for (NSUInteger i = 0; i < audioNames.count; i++) {
        NSString *name = audioNames[i];
        NSString *label = ((NSInteger)i == self.selectedAudioIndex) ? [@"✓ " stringByAppendingString:name] : name;
        [ac addAction:[UIAlertAction actionWithTitle:label style:UIAlertActionStyleDefault handler:^(UIAlertAction *a) {
            (void)a;
            weakSelf.selectedAudioIndex = (NSInteger)i;
            [[MVStore shared] setSavedAudioIndex:(NSInteger)i];
            [[MVStore shared] setPreferredAudioName:name forKpId:weakSelf.movie.kpId];
            [weakSelf rebuildHeader];
        }]];
    }
    [ac addAction:[UIAlertAction actionWithTitle:@"Отмена" style:UIAlertActionStyleCancel handler:nil]];
    ac.popoverPresentationController.sourceView = sender;
    ac.popoverPresentationController.sourceRect = sender.bounds;
    [self presentViewController:ac animated:YES completion:nil];
}

- (void)pickQualityTapped:(UIButton *)sender {
    UIAlertController *ac = [UIAlertController alertControllerWithTitle:@"Максимальное качество"
                                                                message:nil
                                                         preferredStyle:UIAlertControllerStyleActionSheet];
    NSArray<NSDictionary *> *opts = @[
        @{ @"q": @720, @"t": @"720p (оптимально для iPad)" },
        @{ @"q": @1080, @"t": @"1080p (высокое)" },
        @{ @"q": @360, @"t": @"360p (экономия)" }
    ];
    __weak typeof(self) weakSelf = self;
    for (NSDictionary *o in opts) {
        NSInteger q = [o[@"q"] integerValue];
        NSString *t = (q == self.selectedQuality) ? [@"✓ " stringByAppendingString:o[@"t"]] : o[@"t"];
        [ac addAction:[UIAlertAction actionWithTitle:t style:UIAlertActionStyleDefault handler:^(UIAlertAction *a) {
            (void)a;
            weakSelf.selectedQuality = q;
            [[MVStore shared] setSavedQuality:q];
            [weakSelf rebuildHeader];
        }]];
    }
    [ac addAction:[UIAlertAction actionWithTitle:@"Отмена" style:UIAlertActionStyleCancel handler:nil]];
    ac.popoverPresentationController.sourceView = sender;
    ac.popoverPresentationController.sourceRect = sender.bounds;
    [self presentViewController:ac animated:YES completion:nil];
}

- (void)pickSeasonTapped:(UIButton *)sender {
    if (!self.sources || self.sources.seasons.count == 0) return;
    UIAlertController *ac = [UIAlertController alertControllerWithTitle:@"Выберите сезон"
                                                                message:nil
                                                         preferredStyle:UIAlertControllerStyleActionSheet];
    __weak typeof(self) weakSelf = self;
    for (MVSeason *s in self.sources.seasons) {
        NSString *title = [NSString stringWithFormat:@"%@Сезон %ld (%lu серий)",
                           (s.season == self.selectedSeason) ? @"✓ " : @"",
                           (long)s.season, (unsigned long)s.episodes.count];
        [ac addAction:[UIAlertAction actionWithTitle:title style:UIAlertActionStyleDefault handler:^(UIAlertAction *a) {
            (void)a;
            weakSelf.selectedSeason = s.season;
            NSArray<NSString *> *audio = [weakSelf currentAudioNames];
            weakSelf.selectedAudioIndex = [weakSelf resolvePreferredAudioIndexForNames:audio];
            [weakSelf rebuildHeader];
            [weakSelf.tableView reloadData];
        }]];
    }
    [ac addAction:[UIAlertAction actionWithTitle:@"Отмена" style:UIAlertActionStyleCancel handler:nil]];
    ac.popoverPresentationController.sourceView = sender;
    ac.popoverPresentationController.sourceRect = sender.bounds;
    [self presentViewController:ac animated:YES completion:nil];
}

- (void)presentPlayerWithSeason:(NSInteger)season
                        episode:(NSString *)episode
                         rawHls:(NSString *)rawHls
                         rawMp4:(NSString *)rawMp4
                  localFilePath:(NSString *)localFilePath
                      resumeSec:(double)resumeSec {
    MVPlayContext *ctx = [[MVPlayContext alloc] init];
    ctx.kpId = self.movie.kpId;
    ctx.baseTitle = self.movie.title;
    ctx.posterUrl = self.movie.posterUrl;
    ctx.season = season;
    ctx.episode = episode ?: @"0";
    ctx.rawHls = rawHls;
    ctx.rawMp4 = rawMp4;
    ctx.localFilePath = localFilePath;
    ctx.audioIndex = self.selectedAudioIndex;
    ctx.maxHeight = self.selectedQuality;
    ctx.resumeSeconds = resumeSec;
    ctx.sources = self.sources;

    MVPlayerViewController *playerVC = [[MVPlayerViewController alloc] init];
    [self presentViewController:playerVC animated:YES completion:^{
        [playerVC playWithContext:ctx];
    }];
}

- (void)playMovieWithResume:(double)resume {
    if (!self.sources) return;
    MVSourceCandidate *cand = [self activeSourceCandidate];
    NSString *mp4 = nil;
    NSString *hls = nil;
    if ([cand.sourceId isEqualToString:@"COLLAPS_HLS"]) {
        hls = self.sources.collapsMovieRawHls.length > 0 ? self.sources.collapsMovieRawHls : self.sources.movieRawHls;
    } else if ([cand.sourceId isEqualToString:@"TURBO_HLS"]) {
        hls = [self.sources movieHlsForAudioIndex:self.selectedAudioIndex];
    } else {
        // Default / TURBO_MP4: prefer direct MP4 with HLS auto-fallback
        mp4 = [self.sources movieMp4ForAudioIndex:self.selectedAudioIndex maxHeight:self.selectedQuality];
        hls = [self.sources movieHlsForAudioIndex:self.selectedAudioIndex];
    }
    if (mp4.length == 0 && hls.length == 0) return;
    [self presentPlayerWithSeason:0 episode:@"0" rawHls:hls rawMp4:mp4 localFilePath:nil resumeSec:resume];
}

- (void)playMovieTapped {
    MVProgress *prog = [[MVStore shared] progressForKpId:self.movie.kpId season:0 episode:@"0"];
    double resume = (prog && prog.position > 10.0 && !prog.watched) ? prog.position : 0.0;
    [self playMovieWithResume:resume];
}

- (void)playMovieFromStartTapped {
    [self playMovieWithResume:0.0];
}

- (void)playEpisode:(MVEpisode *)ep season:(NSInteger)season resumeSec:(double)resumeSec {
    if (!ep) return;
    NSString *localPath = [[MVDownloadManager shared] completedFilePathForKpId:self.movie.kpId season:season episode:ep.episode];
    MVSourceCandidate *cand = [self activeSourceCandidate];
    NSString *mp4 = ([cand.sourceId isEqualToString:@"TURBO_HLS"] || [cand.sourceId isEqualToString:@"COLLAPS_HLS"])
        ? nil
        : [ep mp4ForAudioIndex:self.selectedAudioIndex maxHeight:self.selectedQuality];
    NSString *hls = [ep hlsForAudioIndex:self.selectedAudioIndex];
    [self presentPlayerWithSeason:season episode:ep.episode rawHls:hls rawMp4:mp4 localFilePath:localPath resumeSec:resumeSec];
}

- (void)playFirstEpisodeTapped {
    MVSeason *s = [self currentSeasonObject];
    if (!s || s.episodes.count == 0) return;
    MVEpisode *ep = s.episodes[0];
    MVProgress *prog = [[MVStore shared] progressForKpId:self.movie.kpId season:s.season episode:ep.episode];
    double resume = (prog && !prog.watched && prog.position > 10.0) ? prog.position : 0.0;
    [self playEpisode:ep season:s.season resumeSec:resume];
}

- (void)continueSeriesTapped {
    MVProgress *latest = [[MVStore shared] latestSeriesProgressForKpId:self.movie.kpId];
    if (!latest || !self.sources) return;
    for (NSUInteger si = 0; si < self.sources.seasons.count; si++) {
        MVSeason *s = self.sources.seasons[si];
        if (s.season != latest.season) continue;
        for (NSUInteger ei = 0; ei < s.episodes.count; ei++) {
            MVEpisode *ep = s.episodes[ei];
            if ([ep.episode isEqualToString:latest.episode]) {
                if (latest.watched) {
                    if (ei + 1 < s.episodes.count) {
                        [self playEpisode:s.episodes[ei + 1] season:s.season resumeSec:0.0];
                        return;
                    } else if (si + 1 < self.sources.seasons.count && self.sources.seasons[si + 1].episodes.count > 0) {
                        MVSeason *ns = self.sources.seasons[si + 1];
                        [self playEpisode:ns.episodes[0] season:ns.season resumeSec:0.0];
                        return;
                    }
                }
                [self playEpisode:ep season:s.season resumeSec:(latest.watched ? 0.0 : latest.position)];
                return;
            }
        }
    }
}

#pragma mark - UITableViewDataSource & Delegate

- (NSInteger)tableView:(UITableView *)tableView numberOfRowsInSection:(NSInteger)section {
    (void)tableView;
    (void)section;
    if (self.loadingSources || ![self.sources.kind isEqualToString:@"series"]) return 0;
    return (NSInteger)[self currentSeasonObject].episodes.count;
}

- (UITableViewCell *)tableView:(UITableView *)tableView cellForRowAtIndexPath:(NSIndexPath *)indexPath {
    static NSString *const kCellId = @"MVEpisodeCell";
    UITableViewCell *cell = [tableView dequeueReusableCellWithIdentifier:kCellId];
    if (!cell) {
        cell = [[UITableViewCell alloc] initWithStyle:UITableViewCellStyleSubtitle reuseIdentifier:kCellId];
        cell.backgroundColor = [UIColor colorWithRed:0x21/255.0 green:0x1A/255.0 blue:0x1F/255.0 alpha:1.0];
        cell.textLabel.textColor = [UIColor colorWithRed:0xF2/255.0 green:0xEA/255.0 blue:0xEE/255.0 alpha:1.0];
        cell.textLabel.font = [UIFont boldSystemFontOfSize:16.0];
        cell.detailTextLabel.textColor = [UIColor colorWithRed:0xA8/255.0 green:0x99/255.0 blue:0xA2/255.0 alpha:1.0];
        cell.detailTextLabel.font = [UIFont systemFontOfSize:13.0];

        UILabel *accLbl = [[UILabel alloc] initWithFrame:CGRectMake(0, 0, 140.0, 24.0)];
        accLbl.textAlignment = NSTextAlignmentRight;
        accLbl.font = [UIFont boldSystemFontOfSize:13.0];
        cell.accessoryView = accLbl;

        UIView *selBg = [[UIView alloc] init];
        selBg.backgroundColor = [UIColor colorWithRed:0x34/255.0 green:0x28/255.0 blue:0x30/255.0 alpha:1.0];
        cell.selectedBackgroundView = selBg;
    }

    MVSeason *s = [self currentSeasonObject];
    MVEpisode *ep = s.episodes[(NSUInteger)indexPath.row];
    MVDownloadItem *dl = [[MVDownloadManager shared] downloadForKpId:self.movie.kpId season:s.season episode:ep.episode];
    cell.textLabel.text = [NSString stringWithFormat:@"Серия %@", ep.episode];

    NSMutableArray<NSString *> *subParts = [NSMutableArray array];
    if (ep.title.length > 0) [subParts addObject:ep.title];
    NSString *durStr = [MVStore formatDurationMinutes:ep.duration];
    if (durStr.length > 0) [subParts addObject:durStr];
    if (dl && [dl.status isEqualToString:@"completed"]) {
        [subParts addObject:[NSString stringWithFormat:@"Офлайн %@", [MVDownloadManager formatBytes:dl.totalBytes]]];
    } else if (dl && [dl.status isEqualToString:@"downloading"]) {
        [subParts addObject:[NSString stringWithFormat:@"Скачивание %ld%%", (long)llround(dl.progress * 100.0)]];
    }
    cell.detailTextLabel.text = [subParts componentsJoinedByString:@" · "];

    UILabel *accLbl = (UILabel *)cell.accessoryView;
    MVProgress *prog = [[MVStore shared] progressForKpId:self.movie.kpId season:s.season episode:ep.episode];
    if (prog && prog.watched) {
        accLbl.text = @"✓ Просмотрено";
        accLbl.textColor = [UIColor colorWithRed:0x79/255.0 green:0xD4/255.0 blue:0x9B/255.0 alpha:1.0];
    } else if (prog && prog.position > 10.0) {
        accLbl.text = prog.duration > 0
            ? [NSString stringWithFormat:@"%@ / %@", [MVStore formatTime:prog.position], [MVStore formatTime:prog.duration]]
            : [MVStore formatTime:prog.position];
        accLbl.textColor = [UIColor colorWithRed:0xC9/255.0 green:0xA6/255.0 blue:0xB6/255.0 alpha:1.0];
    } else {
        accLbl.text = (dl && [dl.status isEqualToString:@"completed"]) ? @"▶ Офлайн" : @"▶";
        accLbl.textColor = [UIColor colorWithRed:0xC9/255.0 green:0xA6/255.0 blue:0xB6/255.0 alpha:1.0];
    }

    return cell;
}

- (void)tableView:(UITableView *)tableView didSelectRowAtIndexPath:(NSIndexPath *)indexPath {
    [tableView deselectRowAtIndexPath:indexPath animated:YES];
    MVSeason *s = [self currentSeasonObject];
    if (!s || (NSUInteger)indexPath.row >= s.episodes.count) return;
    MVEpisode *ep = s.episodes[(NSUInteger)indexPath.row];
    MVProgress *prog = [[MVStore shared] progressForKpId:self.movie.kpId season:s.season episode:ep.episode];
    double resume = (prog && !prog.watched && prog.position > 10.0) ? prog.position : 0.0;
    [self playEpisode:ep season:s.season resumeSec:resume];
}

- (BOOL)tableView:(UITableView *)tableView canEditRowAtIndexPath:(NSIndexPath *)indexPath {
    (void)tableView;
    (void)indexPath;
    return [self.sources.kind isEqualToString:@"series"];
}

- (NSArray<UITableViewRowAction *> *)tableView:(UITableView *)tableView editActionsForRowAtIndexPath:(NSIndexPath *)indexPath {
    (void)tableView;
    MVSeason *s = [self currentSeasonObject];
    if (!s || (NSUInteger)indexPath.row >= s.episodes.count) return @[];
    MVEpisode *ep = s.episodes[(NSUInteger)indexPath.row];
    MVProgress *prog = [[MVStore shared] progressForKpId:self.movie.kpId season:s.season episode:ep.episode];
    BOOL isWatched = (prog && prog.watched);
    NSString *title = isWatched ? @"Не просмотрено" : @"✓ Просмотрено";
    __weak typeof(self) weakSelf = self;
    UITableViewRowAction *toggle = [UITableViewRowAction rowActionWithStyle:UITableViewRowActionStyleNormal
                                                                      title:title
                                                                    handler:^(UITableViewRowAction *action, NSIndexPath *ip) {
        (void)action;
        (void)ip;
        [[MVStore shared] toggleEpisodeWatchedForKpId:weakSelf.movie.kpId season:s.season episode:ep.episode];
        [weakSelf rebuildHeader];
        [weakSelf.tableView reloadData];
    }];
    toggle.backgroundColor = isWatched
        ? [UIColor colorWithRed:0x5A/255.0 green:0x46/255.0 blue:0x52/255.0 alpha:1.0]
        : [UIColor colorWithRed:0x4B/255.0 green:0x8B/255.0 blue:0x66/255.0 alpha:1.0];

    NSString *dlKey = [MVDownloadManager keyForKpId:self.movie.kpId season:s.season episode:ep.episode];
    MVDownloadItem *dl = [[MVDownloadManager shared] downloadForKpId:self.movie.kpId season:s.season episode:ep.episode];
    NSString *epMp4 = [ep mp4ForAudioIndex:self.selectedAudioIndex maxHeight:self.selectedQuality];
    if (dl && ([dl.status isEqualToString:@"completed"] || [dl.status isEqualToString:@"downloading"])) {
        UITableViewRowAction *delAct = [UITableViewRowAction rowActionWithStyle:UITableViewRowActionStyleDestructive
                                                                          title:([dl.status isEqualToString:@"downloading"] ? @"Отмена" : @"Удалить")
                                                                        handler:^(UITableViewRowAction *action, NSIndexPath *ip) {
            (void)action; (void)ip;
            [[MVDownloadManager shared] deleteDownloadForKey:dlKey];
        }];
        return @[toggle, delAct];
    } else if (epMp4.length > 0) {
        NSArray<NSString *> *audioNames = [self currentAudioNames];
        NSString *dubName = (audioNames.count > 0 && (NSUInteger)self.selectedAudioIndex < audioNames.count)
            ? audioNames[self.selectedAudioIndex] : @"Основная";
        UITableViewRowAction *dlAct = [UITableViewRowAction rowActionWithStyle:UITableViewRowActionStyleNormal
                                                                         title:@"↓ Скачать"
                                                                       handler:^(UITableViewRowAction *action, NSIndexPath *ip) {
            (void)action; (void)ip;
            [[MVStore shared] saveMeta:weakSelf.movie];
            [[MVDownloadManager shared] startDownloadForMovie:weakSelf.movie
                                                       season:s.season
                                                      episode:ep.episode
                                                          url:epMp4
                                                      quality:weakSelf.selectedQuality
                                                    audioName:dubName];
        }];
        dlAct.backgroundColor = [UIColor colorWithRed:0x7B/255.0 green:0x5A/255.0 blue:0x6B/255.0 alpha:1.0];
        return @[toggle, dlAct];
    }
    return @[toggle];
}

@end
