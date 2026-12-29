#import "MVPosterCell.h"
#import "MVImageLoader.h"
#import "MVStore.h"

@interface MVPosterCell ()
@property (nonatomic, strong) UIView *cardView;
@property (nonatomic, strong) UIImageView *posterView;
@property (nonatomic, strong) UILabel *ratingLabel;
@property (nonatomic, strong) UILabel *badgeLabel;
@property (nonatomic, strong) UIView *progressTrack;
@property (nonatomic, strong) UIView *progressFill;
@property (nonatomic, strong) UILabel *titleLabel;
@property (nonatomic, strong) UILabel *metaLabel;
@property (nonatomic, copy) NSString *currentImageURL;
@property (nonatomic, strong) NSURLSessionDataTask *imageTask;
@property (nonatomic, assign) CGFloat progressRatio;
@end

@implementation MVPosterCell

- (instancetype)initWithFrame:(CGRect)frame {
    self = [super initWithFrame:frame];
    if (self) {
        self.backgroundColor = [UIColor clearColor];

        _cardView = [[UIView alloc] initWithFrame:CGRectZero];
        _cardView.backgroundColor = [UIColor colorWithRed:0x21/255.0 green:0x1A/255.0 blue:0x1F/255.0 alpha:1.0];
        _cardView.layer.cornerRadius = 10.0;
        _cardView.layer.borderWidth = 1.0;
        _cardView.layer.borderColor = [UIColor colorWithRed:0x34/255.0 green:0x29/255.0 blue:0x31/255.0 alpha:1.0].CGColor;
        _cardView.clipsToBounds = YES;
        [self.contentView addSubview:_cardView];

        _posterView = [[UIImageView alloc] initWithFrame:CGRectZero];
        _posterView.backgroundColor = [UIColor colorWithRed:0x2B/255.0 green:0x22/255.0 blue:0x28/255.0 alpha:1.0];
        _posterView.contentMode = UIViewContentModeScaleAspectFill;
        _posterView.clipsToBounds = YES;
        [_cardView addSubview:_posterView];

        _ratingLabel = [[UILabel alloc] initWithFrame:CGRectZero];
        _ratingLabel.backgroundColor = [UIColor colorWithRed:0x14/255.0 green:0x0E/255.0 blue:0x12/255.0 alpha:0.86];
        _ratingLabel.textColor = [UIColor colorWithRed:0xE8/255.0 green:0xCC/255.0 blue:0x7A/255.0 alpha:1.0];
        _ratingLabel.font = [UIFont boldSystemFontOfSize:11.0];
        _ratingLabel.textAlignment = NSTextAlignmentCenter;
        _ratingLabel.layer.cornerRadius = 5.0;
        _ratingLabel.clipsToBounds = YES;
        [_cardView addSubview:_ratingLabel];

        _badgeLabel = [[UILabel alloc] initWithFrame:CGRectZero];
        _badgeLabel.backgroundColor = [UIColor colorWithRed:0x14/255.0 green:0x0E/255.0 blue:0x12/255.0 alpha:0.86];
        _badgeLabel.textColor = [UIColor colorWithRed:0xC9/255.0 green:0xA6/255.0 blue:0xB6/255.0 alpha:1.0];
        _badgeLabel.font = [UIFont boldSystemFontOfSize:10.5];
        _badgeLabel.textAlignment = NSTextAlignmentCenter;
        _badgeLabel.layer.cornerRadius = 5.0;
        _badgeLabel.clipsToBounds = YES;
        [_cardView addSubview:_badgeLabel];

        _progressTrack = [[UIView alloc] initWithFrame:CGRectZero];
        _progressTrack.backgroundColor = [UIColor colorWithWhite:1.0 alpha:0.22];
        _progressTrack.hidden = YES;
        [_cardView addSubview:_progressTrack];

        _progressFill = [[UIView alloc] initWithFrame:CGRectZero];
        _progressFill.backgroundColor = [UIColor colorWithRed:0xC9/255.0 green:0xA6/255.0 blue:0xB6/255.0 alpha:1.0];
        [_progressTrack addSubview:_progressFill];

        _titleLabel = [[UILabel alloc] initWithFrame:CGRectZero];
        _titleLabel.textColor = [UIColor colorWithRed:0xF2/255.0 green:0xEA/255.0 blue:0xEE/255.0 alpha:1.0];
        _titleLabel.font = [UIFont boldSystemFontOfSize:13.0];
        _titleLabel.numberOfLines = 2;
        [_cardView addSubview:_titleLabel];

        _metaLabel = [[UILabel alloc] initWithFrame:CGRectZero];
        _metaLabel.textColor = [UIColor colorWithRed:0xA8/255.0 green:0x99/255.0 blue:0xA2/255.0 alpha:1.0];
        _metaLabel.font = [UIFont systemFontOfSize:11.5];
        _metaLabel.numberOfLines = 1;
        [_cardView addSubview:_metaLabel];
    }
    return self;
}

- (void)prepareForReuse {
    [super prepareForReuse];
    [self.imageTask cancel];
    self.imageTask = nil;
    self.currentImageURL = nil;
    self.posterView.image = nil;
    self.progressTrack.hidden = YES;
    self.progressRatio = 0;
}

- (void)layoutSubviews {
    [super layoutSubviews];
    CGRect b = self.contentView.bounds;
    self.cardView.frame = b;

    CGFloat w = b.size.width;
    CGFloat posterH = 212.0;
    self.posterView.frame = CGRectMake(0, 0, w, posterH);

    if (!self.ratingLabel.hidden) {
        [self.ratingLabel sizeToFit];
        CGFloat rw = MAX(32.0, self.ratingLabel.bounds.size.width + 10.0);
        self.ratingLabel.frame = CGRectMake(w - rw - 6.0, 6.0, rw, 20.0);
    }

    if (!self.badgeLabel.hidden) {
        [self.badgeLabel sizeToFit];
        CGFloat bw = MIN(w - 48.0, self.badgeLabel.bounds.size.width + 10.0);
        self.badgeLabel.frame = CGRectMake(6.0, 6.0, bw, 20.0);
    }

    self.progressTrack.frame = CGRectMake(0, posterH - 4.0, w, 4.0);
    self.progressFill.frame = CGRectMake(0, 0, w * self.progressRatio, 4.0);

    self.titleLabel.frame = CGRectMake(8.0, posterH + 6.0, w - 16.0, 34.0);
    self.metaLabel.frame = CGRectMake(8.0, posterH + 42.0, w - 16.0, 18.0);
}

- (void)configureWithMovie:(MVMovie *)movie progress:(MVProgress *)progress {
    [self.imageTask cancel];
    self.imageTask = nil;
    self.posterView.image = nil;

    self.titleLabel.text = movie.title.length > 0 ? movie.title : [NSString stringWithFormat:@"Фильм #%@", movie.kpId ?: @""];

    if (movie.ratingKp > 0.0) {
        self.ratingLabel.hidden = NO;
        self.ratingLabel.text = [NSString stringWithFormat:@"%.1f", movie.ratingKp];
    } else {
        self.ratingLabel.hidden = YES;
    }

    NSString *badge = nil;
    if (progress && progress.season > 0) {
        badge = [NSString stringWithFormat:@"С%ld Е%@", (long)progress.season, progress.episode ?: @"1"];
    } else if ([movie isSeries]) {
        badge = @"Сериал";
    }
    self.badgeLabel.hidden = (badge.length == 0);
    self.badgeLabel.text = badge;

    if (progress && progress.duration > 0) {
        self.progressTrack.hidden = NO;
        CGFloat ratio = (CGFloat)(progress.position / progress.duration);
        self.progressRatio = MIN(1.0, MAX(0.03, ratio));
    } else {
        self.progressTrack.hidden = YES;
        self.progressRatio = 0;
    }

    NSMutableArray<NSString *> *parts = [NSMutableArray array];
    if (progress) {
        if (progress.watched) {
            [parts addObject:@"Просмотрено"];
        } else {
            NSString *tStr = [MVStore formatTime:progress.position];
            if (progress.duration > 0) {
                [parts addObject:[NSString stringWithFormat:@"%@ / %@", tStr, [MVStore formatTime:progress.duration]]];
            } else {
                [parts addObject:tStr];
            }
        }
    } else {
        if (movie.year > 0) [parts addObject:[NSString stringWithFormat:@"%ld", (long)movie.year]];
        if ([movie isSeries]) [parts addObject:@"Сериал"];
    }
    self.metaLabel.text = [parts componentsJoinedByString:@" · "];

    NSString *url = movie.posterUrl;
    if (url.length == 0 && movie.kpId.length > 0) {
        url = [NSString stringWithFormat:@"https://st.kp.yandex.net/images/film_big/%@.jpg", movie.kpId];
    }
    self.currentImageURL = url;

    __weak typeof(self) weakSelf = self;
    self.imageTask = [[MVImageLoader shared] loadImageURL:url targetSize:CGSizeMake(150.0, 212.0) completion:^(UIImage *image) {
        __strong typeof(weakSelf) strongSelf = weakSelf;
        if (!strongSelf) return;
        if (image && [strongSelf.currentImageURL isEqualToString:url]) {
            strongSelf.posterView.image = image;
        }
    }];

    [self setNeedsLayout];
}

@end
