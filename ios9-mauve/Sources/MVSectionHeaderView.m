#import "MVSectionHeaderView.h"

@interface MVSectionHeaderView ()
@property (nonatomic, strong) UILabel *titleLabel;
@property (nonatomic, strong) UILabel *countLabel;
@end

@implementation MVSectionHeaderView

- (instancetype)initWithFrame:(CGRect)frame {
    self = [super initWithFrame:frame];
    if (self) {
        self.backgroundColor = [UIColor clearColor];

        _titleLabel = [[UILabel alloc] initWithFrame:CGRectZero];
        _titleLabel.textColor = [UIColor colorWithRed:0xF2/255.0 green:0xEA/255.0 blue:0xEE/255.0 alpha:1.0];
        _titleLabel.font = [UIFont boldSystemFontOfSize:20.0];
        [self addSubview:_titleLabel];

        _countLabel = [[UILabel alloc] initWithFrame:CGRectZero];
        _countLabel.textColor = [UIColor colorWithRed:0xA8/255.0 green:0x99/255.0 blue:0xA2/255.0 alpha:1.0];
        _countLabel.font = [UIFont systemFontOfSize:14.0];
        _countLabel.textAlignment = NSTextAlignmentRight;
        [self addSubview:_countLabel];
    }
    return self;
}

- (void)layoutSubviews {
    [super layoutSubviews];
    CGFloat w = self.bounds.size.width;
    CGFloat h = self.bounds.size.height;
    self.titleLabel.frame = CGRectMake(16.0, 6.0, w - 92.0, h - 8.0);
    self.countLabel.frame = CGRectMake(w - 72.0, 6.0, 56.0, h - 8.0);
}

- (void)configureWithTitle:(NSString *)title count:(NSUInteger)count {
    self.titleLabel.text = title ?: @"";
    self.countLabel.text = [NSString stringWithFormat:@"%lu", (unsigned long)count];
}

@end
