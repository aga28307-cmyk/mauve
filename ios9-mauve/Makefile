TARGET := iphone:clang:9.3:9.0
ARCHS := armv7
INSTALL_TARGET_PROCESSES = Mauve

include $(THEOS)/makefiles/common.mk

APPLICATION_NAME = Mauve

Mauve_FILES = $(wildcard Sources/*.m) $(wildcard Vendor/GCDWebServer/Core/*.m) $(wildcard Vendor/GCDWebServer/Requests/*.m) $(wildcard Vendor/GCDWebServer/Responses/*.m)
Mauve_CFLAGS = -fobjc-arc -IVendor/GCDWebServer/Core -IVendor/GCDWebServer/Requests -IVendor/GCDWebServer/Responses -Wno-deprecated-declarations -Wno-unused-function -D'API_AVAILABLE(...)=' -D'API_UNAVAILABLE(...)=' -D'API_DEPRECATED(...)=' -D'API_DEPRECATED_WITH_REPLACEMENT(...)='
Mauve_FRAMEWORKS = UIKit Foundation AVFoundation AVKit CoreGraphics CoreMedia ImageIO MobileCoreServices CFNetwork SystemConfiguration QuartzCore
Mauve_LIBRARIES = z

include $(THEOS_MAKE_PATH)/application.mk
