# UI seam: how a new design plugs in without touching GeckoView

Everything a screen may use is in three files, and none of them imports GeckoView:

- `ui/model/BrowserUiState.kt` - the whole state: `status`, `engineDetail`, `tabs`, `activeTabId`, `blockedInActiveTab`, `blockedTotal`, plus helpers `activeTab`, `canGoBack`, `canGoForward`.
- `ui/BrowserActions.kt` - the only calls a screen may make: `navigate`, `back`, `forward`, `reload`, `newTab`, `selectTab`, `closeTab`.
- `ui/BrowserHost.kt` - wiring: takes state + actions + an `engine: @Composable (Modifier) -> Unit` slot, installs the system back handler, and renders the skin.

The design lives in `ui/skin/WedjatSkin.kt`. Replacing the design means replacing that one file (or pointing `BrowserHost` at a new skin). A new skin renders the page by calling the slot:

```kotlin
engine(Modifier.fillMaxSize())   // or inside a Box, with whatever chrome floats above it
```

The slot is supplied by `MainActivity` and implemented by `engine/EngineSurface.kt`, the only Compose file that knows `GeckoView` exists.

## Rules for a skin

- Read `BrowserUiState` only. Do not hold `GeckoSession`, `TabManager`, or `GeckoView` references.
- Call `BrowserActions` only. No direct session commands.
- Compose the page with the `engine` slot; put chrome above/below it as the design wants.
- Keep the blocked counter honest: it counts blocked network requests reported by uBlock's badge, not "ads".

## Where the engine lives

`engine/` owns Gecko: `EngineProvider` (one `GeckoRuntime`), `SessionFactory`, `TabManager` (sessions owned by the Application, 4 live sessions, background sessions closed on trim), `ExtensionManager` (built-in uBlock Origin plus user installs), `AdBlockCounter` (badge to per-tab number), `NavigationPolicy`, `EngineSurface`.
