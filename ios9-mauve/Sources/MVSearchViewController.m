#import "MVSearchViewController.h"
#import "MVModels.h"
#import "MVStore.h"
#import "MVCatalogService.h"
#import "MVPosterCell.h"
#import "MVTitleViewController.h"

static NSString *const kMVSearchCellId = @"MVPosterCell";

@interface MVSearchViewController () <UICollectionViewDataSource, UICollectionViewDelegateFlowLayout, UISearchBarDelegate>
@property (nonatomic, copy) NSString *query;
@property (nonatomic, strong) UISearchBar *searchBar;
@property (nonatomic, strong) UICollectionView *collectionView;
@property (nonatomic, strong) UIActivityIndicatorView *spinner;
@property (nonatomic, strong) UILabel *statusLabel;
@property (nonatomic, strong) NSArray<MVMovie *> *results;
@property (nonatomic, assign) NSUInteger searchSeq;
@end

@implementation MVSearchViewController

- (instancetype)initWithQuery:(NSString *)query {
    self = [super init];
    if (self) {
        _query = [query copy] ?: @"";
        _results = @[];
    }
    return self;
}

- (void)viewDidLoad {
    [super viewDidLoad];
    self.view.backgroundColor = [UIColor colorWithRed:0x14/255.0 green:0x0E/255.0 blue:0x12/255.0 alpha:1.0];

    self.searchBar = [[UISearchBar alloc] initWithFrame:CGRectMake(0, 0, 420.0, 36.0)];
    self.searchBar.searchBarStyle = UISearchBarStyleMinimal;
    self.searchBar.barStyle = UIBarStyleBlack;
    self.searchBar.placeholder = @"Поиск фильмов, сериалов или ID...";
    self.searchBar.text = self.query;
    self.searchBar.tintColor = [UIColor colorWithRed:0xC9/255.0 green:0xA6/255.0 blue:0xB6/255.0 alpha:1.0];
    self.searchBar.delegate = self;
    self.navigationItem.titleView = self.searchBar;

    UICollectionViewFlowLayout *layout = [[UICollectionViewFlowLayout alloc] init];
    layout.itemSize = CGSizeMake(150.0, 280.0);
    layout.minimumInteritemSpacing = 14.0;
    layout.minimumLineSpacing = 16.0;
    layout.sectionInset = UIEdgeInsetsMake(18.0, 16.0, 28.0, 16.0);

    self.collectionView = [[UICollectionView alloc] initWithFrame:self.view.bounds collectionViewLayout:layout];
    self.collectionView.backgroundColor = [UIColor colorWithRed:0x14/255.0 green:0x0E/255.0 blue:0x12/255.0 alpha:1.0];
    self.collectionView.alwaysBounceVertical = YES;
    self.collectionView.keyboardDismissMode = UIScrollViewKeyboardDismissModeOnDrag;
    self.collectionView.dataSource = self;
    self.collectionView.delegate = self;
    [self.collectionView registerClass:[MVPosterCell class] forCellWithReuseIdentifier:kMVSearchCellId];
    [self.view addSubview:self.collectionView];

    self.spinner = [[UIActivityIndicatorView alloc] initWithActivityIndicatorStyle:UIActivityIndicatorViewStyleWhiteLarge];
    self.spinner.hidesWhenStopped = YES;
    [self.view addSubview:self.spinner];

    self.statusLabel = [[UILabel alloc] initWithFrame:CGRectZero];
    self.statusLabel.textColor = [UIColor colorWithRed:0xA8/255.0 green:0x99/255.0 blue:0xA2/255.0 alpha:1.0];
    self.statusLabel.font = [UIFont systemFontOfSize:17.0];
    self.statusLabel.textAlignment = NSTextAlignmentCenter;
    self.statusLabel.numberOfLines = 0;
    self.statusLabel.hidden = YES;
    [self.view addSubview:self.statusLabel];

    [self performSearch:self.query];
}

- (void)viewDidLayoutSubviews {
    [super viewDidLayoutSubviews];
    self.collectionView.frame = self.view.bounds;
    CGFloat w = self.view.bounds.size.width;
    CGFloat h = self.view.bounds.size.height;
    self.spinner.center = CGPointMake(w * 0.5, h * 0.45);
    self.statusLabel.frame = CGRectMake(32.0, h * 0.4 - 30.0, w - 64.0, 90.0);
    [self.collectionView.collectionViewLayout invalidateLayout];
}

- (void)dealloc {
    [NSObject cancelPreviousPerformRequestsWithTarget:self];
}

- (void)performSearch:(NSString *)q {
    [NSObject cancelPreviousPerformRequestsWithTarget:self selector:@selector(performDebouncedSearch:) object:nil];
    NSString *trimmed = [(q ?: @"") stringByTrimmingCharactersInSet:[NSCharacterSet whitespaceAndNewlineCharacterSet]];
    self.query = trimmed;
    self.searchSeq += 1;
    NSUInteger mySeq = self.searchSeq;
    if (trimmed.length < 2) {
        self.results = @[];
        [self.spinner stopAnimating];
        [self.collectionView reloadData];
        self.statusLabel.text = @"Введите минимум 2 символа или ID Кинопоиска.";
        self.statusLabel.hidden = NO;
        return;
    }

    self.results = @[];
    [self.collectionView reloadData];
    self.statusLabel.hidden = YES;
    [self.spinner startAnimating];

    __weak typeof(self) weakSelf = self;
    [[MVCatalogService shared] search:trimmed completion:^(NSArray<MVMovie *> *items, NSError *error) {
        __strong typeof(weakSelf) strongSelf = weakSelf;
        if (!strongSelf || strongSelf.searchSeq != mySeq) return;
        [strongSelf.spinner stopAnimating];

        if (items.count > 0) {
            for (MVMovie *m in items) {
                [[MVStore shared] saveMeta:m];
            }
            strongSelf.results = items;
            strongSelf.statusLabel.hidden = YES;
            [strongSelf.collectionView reloadData];
        } else if (error) {
            strongSelf.statusLabel.text = [NSString stringWithFormat:@"Ошибка поиска: %@", error.localizedDescription];
            strongSelf.statusLabel.hidden = NO;
        } else {
            strongSelf.statusLabel.text = [NSString stringWithFormat:@"По запросу «%@» ничего не найдено.", trimmed];
            strongSelf.statusLabel.hidden = NO;
        }
    }];
}

- (void)performDebouncedSearch:(NSString *)text {
    [self performSearch:text];
}

#pragma mark - UISearchBarDelegate

- (void)searchBar:(UISearchBar *)searchBar textDidChange:(NSString *)searchText {
    (void)searchBar;
    [NSObject cancelPreviousPerformRequestsWithTarget:self selector:@selector(performDebouncedSearch:) object:nil];
    NSString *trimmed = [(searchText ?: @"") stringByTrimmingCharactersInSet:[NSCharacterSet whitespaceAndNewlineCharacterSet]];
    if (trimmed.length >= 2) {
        [self performSelector:@selector(performDebouncedSearch:) withObject:trimmed afterDelay:0.35];
    }
}

- (void)searchBarSearchButtonClicked:(UISearchBar *)searchBar {
    [searchBar resignFirstResponder];
    [self performSearch:searchBar.text];
}

#pragma mark - UICollectionViewDataSource & Delegate

- (NSInteger)collectionView:(UICollectionView *)collectionView numberOfItemsInSection:(NSInteger)section {
    (void)collectionView;
    (void)section;
    return (NSInteger)self.results.count;
}

- (UICollectionViewCell *)collectionView:(UICollectionView *)collectionView cellForItemAtIndexPath:(NSIndexPath *)indexPath {
    MVPosterCell *cell = [collectionView dequeueReusableCellWithReuseIdentifier:kMVSearchCellId forIndexPath:indexPath];
    MVMovie *m = self.results[(NSUInteger)indexPath.item];
    [cell configureWithMovie:m progress:nil];
    return cell;
}

- (void)collectionView:(UICollectionView *)collectionView didSelectItemAtIndexPath:(NSIndexPath *)indexPath {
    (void)collectionView;
    [self.searchBar resignFirstResponder];
    if ((NSUInteger)indexPath.item >= self.results.count) return;
    MVMovie *m = self.results[(NSUInteger)indexPath.item];
    [[MVStore shared] saveMeta:m];
    MVTitleViewController *vc = [[MVTitleViewController alloc] initWithMovie:m];
    [self.navigationController pushViewController:vc animated:YES];
}

@end
