#import "MVAppDelegate.h"
#import <AVFoundation/AVFoundation.h>
#import "MVLog.h"
#import "MVLocalProxy.h"
#import "MVHomeViewController.h"

@implementation MVAppDelegate

- (BOOL)application:(UIApplication *)application didFinishLaunchingWithOptions:(NSDictionary *)launchOptions {
    (void)application;
    (void)launchOptions;

    MVLog(@"=== Mauve iOS 9 starting (iOS %@) ===", [UIDevice currentDevice].systemVersion);

    // Enable hardware audio playback even when hardware silent switch is on / in background
    NSError *audioErr = nil;
    AVAudioSession *audioSession = [AVAudioSession sharedInstance];
    [audioSession setCategory:AVAudioSessionCategoryPlayback error:&audioErr];
    if (audioErr) {
        MVLog(@"AudioSession setCategory error: %@", audioErr.localizedDescription);
    }
    audioErr = nil;
    [audioSession setActive:YES error:&audioErr];
    if (audioErr) {
        MVLog(@"AudioSession setActive error: %@", audioErr.localizedDescription);
    }

    // Start in-app localhost HLS proxy (GCDWebServer)
    [[MVLocalProxy shared] start];

    // Configure Mauve Dark Navigation Bar appearance
    UINavigationBar *navBar = [UINavigationBar appearance];
    navBar.barStyle = UIBarStyleBlack;
    navBar.translucent = NO;
    navBar.barTintColor = [UIColor colorWithRed:0x1C/255.0 green:0x14/255.0 blue:0x19/255.0 alpha:1.0];
    navBar.tintColor = [UIColor colorWithRed:0xC9/255.0 green:0xA6/255.0 blue:0xB6/255.0 alpha:1.0];
    navBar.titleTextAttributes = @{
        NSForegroundColorAttributeName: [UIColor colorWithRed:0xF2/255.0 green:0xEA/255.0 blue:0xEE/255.0 alpha:1.0]
    };

    self.window = [[UIWindow alloc] initWithFrame:[UIScreen mainScreen].bounds];
    self.window.backgroundColor = [UIColor colorWithRed:0x14/255.0 green:0x0E/255.0 blue:0x12/255.0 alpha:1.0];

    MVHomeViewController *home = [[MVHomeViewController alloc] init];
    UINavigationController *nav = [[UINavigationController alloc] initWithRootViewController:home];
    nav.navigationBar.barStyle = UIBarStyleBlack;
    nav.navigationBar.translucent = NO;
    self.window.rootViewController = nav;
    [self.window makeKeyAndVisible];

    return YES;
}

- (void)applicationWillEnterForeground:(UIApplication *)application {
    (void)application;
    if (![MVLocalProxy shared].running) {
        MVLog(@"Foreground: restarting LocalProxy...");
        [[MVLocalProxy shared] start];
    }
}

@end
