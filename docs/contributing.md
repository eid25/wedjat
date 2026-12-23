# Contributing to Wedjat

Read this before touching the project. It exists so several agents can work on
different features at the same time without breaking the build or each other.

## Packages and what owns what

```
com.eid.wedjat
├── WedjatApp.kt          Application; builds AppContainer in the main process only
├── AppContainer.kt       Manual DI. Every singleton is created here, in order.
├── BrowserPresenter.kt   State + actions. The ONLY bridge between engine and UI.
├── MainActivity.kt       Compose host, system permission + file-picker launchers
├── core/
│   ├── SearchEngine.kt   The four engines and their query templates
│   └── SettingsStore.kt  All persisted settings (SharedPreferences + StateFlows)
├── library/              History, bookmarks, suggestions — plain Kotlin, no Android
│                         imports, so it is covered by JVM unit tests (docs/library.md)
├── engine/               Everything that knows GeckoView
│   ├── EngineProvider.kt     One GeckoRuntime, content-blocking + privacy settings
│   ├── SessionFactory.kt     Creates sessions (contextId, JS, tracking protection)
│   ├── TabManager.kt         Tabs, delegates, scroll, downloads hook, LRU eviction
│   ├── ExtensionManager.kt   Built-in uBlock + user installs, enable/disable/remove
│   ├── AdBlockCounter.kt     uBO badge -> per-tab number
│   ├── DownloadManager.kt    onExternalResponse -> MediaStore + notification
│   ├── Notifications.kt      Channels + posting (downloads, web)
│   ├── NavigationPolicy.kt   Which URL schemes are allowed
│   ├── GeckoAwait.kt         GeckoResult -> coroutines
│   └── EngineSurface.kt      The only Compose file that imports GeckoView
└── ui/
    ├── model/BrowserUiState.kt   Pure data. NO GeckoView imports allowed.
    ├── BrowserActions.kt         The only calls a screen may make
    ├── BrowserHost.kt            Wires state + actions + engine slot
    ├── theme/                    Almarai, palette, Arabic-Indic digits
    └── skin/                     The design: WedjatSkin.kt, SettingsScreen.kt
```

Dependency direction: `ui/skin -> ui/model + ui/BrowserActions`, `engine -> core`,
`BrowserPresenter -> engine + core`. Nothing in `ui/` may import `org.mozilla.geckoview`.

## Rules

1. **A screen never touches GeckoView.** Read `BrowserUiState`, call `BrowserActions`,
   render the page through the `engine` slot.
2. **New behaviour goes through the presenter.** Add the method to `BrowserActions`,
   implement it in `BrowserPresenter`, and only then call it from a screen.
3. **New engine work goes in `engine/`** and is exposed as a StateFlow. Never let a
   screen hold a `GeckoSession`.
4. **Do not change** `EngineSurface.kt`, `BrowserHost.kt`, or `MainActivity`'s launcher
   wiring without saying so in the PR: every screen depends on them.
5. One feature = one file where possible. If two people would edit `WedjatSkin.kt`,
   the second one should add a new composable file and call it from the skin.

## Adding a setting

1. Add a key + a `MutableStateFlow` + a setter in `core/SettingsStore.kt`.
2. Add the field to `BrowserUiState` and map it in `BrowserPresenter` (see `Chrome`/`Extras`).
3. Add the action to `BrowserActions` and implement it in `BrowserPresenter`.
4. Add a row in `ui/skin/SettingsScreen.kt` using `SectionLabel`, `PillSwitch`, `SmallButton`.

## Adding a string (Arabic / English)

Strings are being moved to `ui/text/Strings.kt` (`Strings.of(lang).xxx`). Until a file is
converted, its strings are inline Arabic. When you touch a screen, move its strings to
`Strings` in the same change and add both languages.

## Adding a screen

1. New file under `ui/skin/`, taking `(state, actions, palette)`.
2. Add a value to `Screen` in `ui/model/BrowserUiState.kt`.
3. Route to it in `WedjatSkin` (one `if`), and back through an action.
4. Keep the visual language: `palette.ground` background, Almarai, radii 22/34,
   no dividers, separation by space and shadow.

## Tests

`com.eid.wedjat.library` has no Android imports on purpose: its rules (visit
merging, search folding, day grouping, suggestion ranking, the bookmark backup
format) run as ordinary JVM tests. Add a test beside the code you change:

```
./gradlew :app:testDebugUnitTest
```

`app/src/test/java/com/eid/wedjat/library/` also holds the in-memory DAOs the
tests use; they follow the same contract as the SQLite ones in
`engine/WedjatLibraryDb.kt`.

## Build

```
export JAVA_HOME=<jdk17>
export ANDROID_HOME=<android-sdk with platform 37.2 + build-tools 36>
./gradlew :app:assembleRelease
```

Toolchain: AGP 9.5.3 (Kotlin built in, do NOT add the kotlin.android plugin),
Gradle 9.9.4 (the wrapper is in the repo), compileSdk 37 + minor 2, minSdk 31,
targetSdk 35, GeckoView 162.0.20261218144139 (arm64-v8a only).
Signing, the emulator ABI and the test commands: `docs/build-and-test.md`.

## Release checklist (every version, no exceptions)

A release is not done until all of these are true:

1. `docs/releases/<version>.md` exists with **Arabic and English** notes written for the
   user ("what changed for me"), not a changelog of file names.
2. `README.md` (Arabic + English in the same file) is updated to match what the app does
   in this version. No stale README.
3. The GitHub repo description still describes the app accurately.
4. The tag is pushed, and the APK is attached as a release asset. If the APK is too big
   for the channel, put a download link and the SHA-256 checksum in the notes instead.
