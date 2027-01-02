#import "MVHomeViewController.h"
#import "MVModels.h"
#import "MVStore.h"
#import "MVDownloadManager.h"
#import "MVCatalogService.h"
#import "MVPosterCell.h"
#import "MVSectionHeaderView.h"
#import "MVSearchViewController.h"
#import "MVTitleViewController.h"
#import "MVLogViewController.h"

static NSString *const kMVHomeCellId = @"MVPosterCell";
static NSString *const kMVHomeHeaderId = @"MVSectionHeaderView";

typedef NS_ENUM(NSInteger, MVHomeSectionKind) {
    MVHomeSectionDownloads = 0,
    MVHomeSectionContinue = 1,
    MVHomeSectionFavorites = 2,
    MVHomeSectionCurated = 3
};

@interface MVHomeViewController () <UICollectionViewDataSource, UICollectionViewDelegateFlowLayout, UISearchBarDelegate>
@property (nonatomic, strong) UISearchBar *searchBar;
@property (nonatomic, strong) UICollectionView *collectionView;
@property (nonatomic, strong) NSArray<NSNumber *> *activeSections;
@property (nonatomic, strong) NSArray<MVDownloadItem *> *downloadItems;
@property (nonatomic, strong) NSArray<MVProgress *> *continueItems;
@property (nonatomic, strong) NSArray<MVMovie *> *favoriteItems;
@property (nonatomic, strong) NSArray<MVMovie *> *curatedItems;
@end

@implementation MVHomeViewController

- (void)viewDidLoad {
    [super viewDidLoad];
    self.view.backgroundColor = [UIColor colorWithRed:0x14/255.0 green:0x0E/255.0 blue:0x12/255.0 alpha:1.0];

    UILabel *brandLbl = [[UILabel alloc] initWithFrame:CGRectMake(0, 0, 88.0, 32.0)];
    brandLbl.text = @"Mauve";
    brandLbl.textColor = [UIColor colorWithRed:0xF2/255.0 green:0xEA/255.0 blue:0xEE/255.0 alpha:1.0];
    brandLbl.font = [UIFont boldSystemFontOfSize:20.0];
    self.navigationItem.leftBarButtonItem = [[UIBarButtonItem alloc] initWithCustomView:brandLbl];

    self.searchBar = [[UISearchBar alloc] initWithFrame:CGRectMake(0, 0, 440.0, 36.0)];
    self.searchBar.searchBarStyle = UISearchBarStyleMinimal;
    self.searchBar.barStyle = UIBarStyleBlack;
    self.searchBar.placeholder = @"Поиск фильмов, сериалов или ID...";
    self.searchBar.tintColor = [UIColor colorWithRed:0xC9/255.0 green:0xA6/255.0 blue:0xB6/255.0 alpha:1.0];
    self.searchBar.delegate = self;
    self.navigationItem.titleView = self.searchBar;

    self.navigationItem.rightBarButtonItem = [[UIBarButtonItem alloc] initWithTitle:@"Журнал"
                                                                              style:UIBarButtonItemStylePlain
                                                                             target:self
                                                                             action:@selector(openLogTapped)];

    UICollectionViewFlowLayout *layout = [[UICollectionViewFlowLayout alloc] init];
    layout.itemSize = CGSizeMake(150.0, 280.0);
    layout.minimumInteritemSpacing = 14.0;
    layout.minimumLineSpacing = 16.0;
    layout.sectionInset = UIEdgeInsetsMake(8.0, 16.0, 22.0, 16.0);
    layout.headerReferenceSize = CGSizeMake(0, 42.0);

    self.collectionView = [[UICollectionView alloc] initWithFrame:self.view.bounds collectionViewLayout:layout];
    self.collectionView.backgroundColor = [UIColor colorWithRed:0x14/255.0 green:0x0E/255.0 blue:0x12/255.0 alpha:1.0];
    self.collectionView.alwaysBounceVertical = YES;
    self.collectionView.keyboardDismissMode = UIScrollViewKeyboardDismissModeOnDrag;
    self.collectionView.dataSource = self;
    self.collectionView.delegate = self;
    [self.collectionView registerClass:[MVPosterCell class] forCellWithReuseIdentifier:kMVHomeCellId];
    [self.collectionView registerClass:[MVSectionHeaderView class]
            forSupplementaryViewOfKind:UICollectionElementKindSectionHeader
                   withReuseIdentifier:kMVHomeHeaderId];
    [self.view addSubview:self.collectionView];
    [[NSNotificationCenter defaultCenter] addObserver:self
                                             selector:@selector(reloadSections)
                                                 name:kMVDownloadsDidChangeNotification
                                               object:nil];
}

- (void)dealloc {
    [[NSNotificationCenter defaultCenter] removeObserver:self];
}

- (void)viewWillAppear:(BOOL)animated {
    [super viewWillAppear:animated];
    [self reloadSections];
}

- (void)viewDidLayoutSubviews {
    [super viewDidLayoutSubviews];
    self.collectionView.frame = self.view.bounds;
    [self.collectionView.collectionViewLayout invalidateLayout];
}

- (void)viewWillTransitionToSize:(CGSize)size withTransitionCoordinator:(id<UIViewControllerTransitionCoordinator>)coordinator {
    [super viewWillTransitionToSize:size withTransitionCoordinator:coordinator];
    __weak typeof(self) weakSelf = self;
    [coordinator animateAlongsideTransition:^(id<UIViewControllerTransitionCoordinatorContext> ctx) {
        (void)ctx;
        [weakSelf.collectionView.collectionViewLayout invalidateLayout];
    } completion:nil];
}

// Adaptive column grid for Landscape (5-6 cols), Portrait (4 cols), and Split View (2 cols) (#76)
- (CGSize)collectionView:(UICollectionView *)collectionView
                  layout:(UICollectionViewLayout *)collectionViewLayout
  sizeForItemAtIndexPath:(NSIndexPath *)indexPath {
    (void)indexPath;
    UICollectionViewFlowLayout *flow = (UICollectionViewFlowLayout *)collectionViewLayout;
    CGFloat totalW = CGRectGetWidth(collectionView.bounds);
    if (totalW <= 0) totalW = CGRectGetWidth(self.view.bounds);
    UIEdgeInsets inset = flow.sectionInset;
    CGFloat spacing = flow.minimumInteritemSpacing;
    NSInteger cols = 4;
    if (totalW >= 1100.0) cols = 6;
    else if (totalW >= 900.0) cols = 5;
    else if (totalW >= 640.0) cols = 4;
    else if (totalW >= 460.0) cols = 3;
    else cols = 2;

    CGFloat availW = MAX(120.0, totalW - inset.left - inset.right - spacing * (cols - 1));
    CGFloat itemW = floor(availW / (CGFloat)cols);
    CGFloat itemH = floor(itemW * 1.48) + 64.0;
    return CGSizeMake(itemW, itemH);
}

- (void)reloadSections {
    self.downloadItems = [[MVDownloadManager shared] completedDownloads];
    self.continueItems = [[MVStore shared] continueWatchingList];
    self.favoriteItems = [[MVStore shared] favoritesList];
    self.curatedItems = [[MVCatalogService shared] curatedMovies];

    NSMutableArray<NSNumber *> *secs = [NSMutableArray array];
    if (self.downloadItems.count > 0) [secs addObject:@(MVHomeSectionDownloads)];
    if (self.continueItems.count > 0) [secs addObject:@(MVHomeSectionContinue)];
    if (self.favoriteItems.count > 0) [secs addObject:@(MVHomeSectionFavorites)];
    if (self.curatedItems.count > 0) [secs addObject:@(MVHomeSectionCurated)];
    self.activeSections = secs;
    [self.collectionView reloadData];
}

- (void)openLogTapped {
    [self.searchBar resignFirstResponder];
    MVLogViewController *vc = [[MVLogViewController alloc] init];
    [self.navigationController pushViewController:vc animated:YES];
}

#pragma mark - UISearchBarDelegate

- (void)searchBarSearchButtonClicked:(UISearchBar *)searchBar {
    [searchBar resignFirstResponder];
    NSString *q = [searchBar.text stringByTrimmingCharactersInSet:[NSCharacterSet whitespaceAndNewlineCharacterSet]];
    if (q.length < 2) return;
    MVSearchViewController *vc = [[MVSearchViewController alloc] initWithQuery:q];
    [self.navigationController pushViewController:vc animated:YES];
}

#pragma mark - UICollectionViewDataSource & Delegate

- (NSInteger)numberOfSectionsInCollectionView:(UICollectionView *)collectionView {
    (void)collectionView;
    return (NSInteger)self.activeSections.count;
}

- (NSInteger)collectionView:(UICollectionView *)collectionView numberOfItemsInSection:(NSInteger)section {
    (void)collectionView;
    MVHomeSectionKind kind = (MVHomeSectionKind)[self.activeSections[(NSUInteger)section] integerValue];
    switch (kind) {
        case MVHomeSectionDownloads: return (NSInteger)self.downloadItems.count;
        case MVHomeSectionContinue: return (NSInteger)self.continueItems.count;
        case MVHomeSectionFavorites: return (NSInteger)self.favoriteItems.count;
        case MVHomeSectionCurated: return (NSInteger)self.curatedItems.count;
    }
    return 0;
}

- (UICollectionReusableView *)collectionView:(UICollectionView *)collectionView
           viewForSupplementaryElementOfKind:(NSString *)kind
                                 atIndexPath:(NSIndexPath *)indexPath {
    MVSectionHeaderView *hdr = [collectionView dequeueReusableSupplementaryViewOfKind:kind
                                                                  withReuseIdentifier:kMVHomeHeaderId
                                                                         forIndexPath:indexPath];
    MVHomeSectionKind secKind = (MVHomeSectionKind)[self.activeSections[(NSUInteger)indexPath.section] integerValue];
    switch (secKind) {
        case MVHomeSectionDownloads:
            [hdr configureWithTitle:@"Загрузки (Офлайн)" count:self.downloadItems.count];
            break;
        case MVHomeSectionContinue:
            [hdr configureWithTitle:@"Продолжить просмотр" count:self.continueItems.count];
            break;
        case MVHomeSectionFavorites:
            [hdr configureWithTitle:@"Избранное" count:self.favoriteItems.count];
            break;
        case MVHomeSectionCurated:
            [hdr configureWithTitle:@"Подборка" count:self.curatedItems.count];
            break;
    }
    return hdr;
}

- (MVMovie *)movieForProgress:(MVProgress *)prog {
    MVMovie *cur = [[MVCatalogService shared] findCuratedByKpId:prog.kpId];
    MVMovie *meta = cur ?: [[MVStore shared] metaForKpId:prog.kpId];
    MVMovie *m = meta ? [[MVMovie alloc] initWithDictionary:[meta toDictionary]] : [[MVMovie alloc] init];
    m.kpId = prog.kpId;
    if (m.title.length == 0) m.title = prog.title;
    if (m.posterUrl.length == 0) m.posterUrl = prog.posterUrl;
    if (prog.season > 0) m.mediaType = @"SERIES";
    return m;
}

- (MVMovie *)movieForDownload:(MVDownloadItem *)dl {
    MVMovie *cur = [[MVCatalogService shared] findCuratedByKpId:dl.kpId];
    MVMovie *meta = cur ?: [[MVStore shared] metaForKpId:dl.kpId];
    MVMovie *m = meta ? [[MVMovie alloc] initWithDictionary:[meta toDictionary]] : [[MVMovie alloc] init];
    m.kpId = dl.kpId;
    if (m.title.length == 0) m.title = dl.title;
    if (m.posterUrl.length == 0) m.posterUrl = dl.posterUrl;
    if (dl.season > 0) m.mediaType = @"SERIES";
    return m;
}

- (UICollectionViewCell *)collectionView:(UICollectionView *)collectionView cellForItemAtIndexPath:(NSIndexPath *)indexPath {
    MVPosterCell *cell = [collectionView dequeueReusableCellWithReuseIdentifier:kMVHomeCellId forIndexPath:indexPath];
    MVHomeSectionKind kind = (MVHomeSectionKind)[self.activeSections[(NSUInteger)indexPath.section] integerValue];
    if (kind == MVHomeSectionDownloads) {
        MVDownloadItem *dl = self.downloadItems[(NSUInteger)indexPath.item];
        [cell configureWithMovie:[self movieForDownload:dl] progress:nil];
    } else if (kind == MVHomeSectionContinue) {
        MVProgress *prog = self.continueItems[(NSUInteger)indexPath.item];
        [cell configureWithMovie:[self movieForProgress:prog] progress:prog];
    } else if (kind == MVHomeSectionFavorites) {
        [cell configureWithMovie:self.favoriteItems[(NSUInteger)indexPath.item] progress:nil];
    } else {
        [cell configureWithMovie:self.curatedItems[(NSUInteger)indexPath.item] progress:nil];
    }
    return cell;
}

- (void)collectionView:(UICollectionView *)collectionView didSelectItemAtIndexPath:(NSIndexPath *)indexPath {
    (void)collectionView;
    [self.searchBar resignFirstResponder];
    MVHomeSectionKind kind = (MVHomeSectionKind)[self.activeSections[(NSUInteger)indexPath.section] integerValue];
    MVMovie *movie = nil;
    if (kind == MVHomeSectionDownloads) {
        movie = [self movieForDownload:self.downloadItems[(NSUInteger)indexPath.item]];
    } else if (kind == MVHomeSectionContinue) {
        movie = [self movieForProgress:self.continueItems[(NSUInteger)indexPath.item]];
    } else if (kind == MVHomeSectionFavorites) {
        movie = self.favoriteItems[(NSUInteger)indexPath.item];
    } else {
        movie = self.curatedItems[(NSUInteger)indexPath.item];
    }
    if (!movie) return;
    MVTitleViewController *vc = [[MVTitleViewController alloc] initWithMovie:movie];
    [self.navigationController pushViewController:vc animated:YES];
}

@end
