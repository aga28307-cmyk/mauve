# Project Plan

An Android client/launcher for Kinopoisk (adaptive for both phones and tablets/large screens). The app will feature a Jetpack Compose UI with a WebView to let users browse kinopoisk.ru. When the user navigates to a movie or series page (URLs containing /film/ or /series/), the app will intercept the URL, replace 'kinopoisk.ru' with 'kinokino.red', and load the modified link to allow the user to watch the video for free. It should include basic browser controls (back, forward, home/search) and adapt its layout for both standard mobile and large-screen devices.

## Project Brief

# Project Brief: Kinopoisk Client

## Features
- **Integrated Web Browsing:** A seamless WebView experience allowing users to explore the standard `kinopoisk.ru` catalog.
- **Smart URL Interception & Redirection:** Automatically detects when a user navigates to a media page (URLs containing `/film/` or `/series/`) and rewrites the domain to `kinokino.red` to launch free video playback.
- **Core Browser Controls:** Essential navigation functions including Back, Forward, and Home/Search to ensure intuitive user web navigation.
- **Adaptive Screen Layout:** A responsive UI that dynamically adapts its interface between standard mobile phones and large-screen tablets.

## High-Level Tech Stack
- **Language:** Kotlin
- **UI Toolkit:** Jetpack Compose
- **Navigation:** Jetpack Navigation 3 (state-driven navigation)
- **Adaptive Strategy:** Compose Material Adaptive library
- **Web Rendering:** Android `WebView` (wrapped in Compose for seamless integration)
- **Core Architecture:** Kotlin Coroutines (for lightweight asynchronous task management and URL parsing logic)

## Implementation Steps

1. **Domain & URL Interception Engine (`domain/KinopoiskUrlInterceptor.kt`)**
   - Implement coroutine-backed URL inspection and domain rewriting (`*.kinopoisk.ru` paths containing `/film/` or `/series/` -> `https://kinokino.red/...`).
   - Support smart search query encoding and direct URL entry normalization.
2. **State & WebView Layer (`ui/browser/BrowserViewModel.kt`, `ui/webview/KinopoiskWebView.kt`)**
   - Wrap Android `WebView` in Compose with `AndroidView`, JavaScript/DOM storage/media playback configuration, HTML5 fullscreen video support (`WebChromeClient.onShowCustomView`), and `WebView.saveState`/`restoreState` preservation across configuration changes.
   - Intercept both standard navigations (`shouldOverrideUrlLoading`) and SPA history updates (`doUpdateVisitedHistory`) for `/film/` and `/series/` URLs.
   - Manage navigation commands, loading progress, active URL/title, search dialog state, and recently opened media items via `StateFlow` and Kotlin Coroutines.
3. **Navigation 3 & Adaptive UI (`navigation/KinopoiskRoutes.kt`, `ui/KinopoiskApp.kt`, `ui/components/`)**
   - Define `@Serializable` `NavKey` destinations (`CatalogRoute`, `PlayerRoute`) managed by `rememberNavBackStack`.
   - Use Compose Material Adaptive (`currentWindowAdaptiveInfo`, `ListDetailSceneStrategy`) to switch between a bottom control bar + single-pane flow on phones and a left `NavigationRail` + side-by-side Catalog/Player panes on tablets and large screens.
   - Provide core browser controls (Back, Forward, Home, Search, Refresh) and full-screen player expansion.
4. **Theme, Resources & Entry Point (`ui/theme/`, `res/values/strings.xml`, `MainActivity.kt`)**
   - Apply a Kinopoisk-inspired Material 3 theme (orange accent, dark cinema surfaces, dynamic color option) and edge-to-edge system bar handling.
5. **Unit Tests & Verification**
   - Add JUnit + Coroutines unit tests for URL interception, domain rewriting, search URL construction, and `BrowserViewModel` state transitions.
   - Build `:app`, run unit tests, and verify Compose previews across phone and tablet form factors.

