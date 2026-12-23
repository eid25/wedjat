# Screenshot tests (JVM, no device, no emulator)

The skin is drawn on the JVM and written to PNG, so a UI change can be looked at
before it reaches a phone. GeckoView cannot run here: the tests draw a stand-in
page where the engine would be, and check what the chrome does to it.

**Roborazzi, not Paparazzi.** Paparazzi renders through a layoutlib pinned to one
AGP version (this repo is on AGP 9.5.3 with compileSdk 37.2), and it cannot host a
window whose insets we drive. Roborazzi runs the real Compose on Robolectric with
native Skia, so the skin is measured inside a real window with a status bar, a
navigation bar and a display cutout that we set.

## Run

The repo ships a Gradle wrapper (9.9.4), so `./gradlew` works from a clean checkout.
The harness lives on the `test/screenshots` branch; it is not on `release-0.5.0`.

```
export JAVA_HOME=<jdk17>
export ANDROID_HOME=<android-sdk with platform 37.2 + build-tools 36>
./gradlew testDebugUnitTest --tests 'com.eid.wedjat.screenshots.*'
```

Only the screenshots:

```
./gradlew testDebugUnitTest --tests 'com.eid.wedjat.screenshots.Shots1080x2400'
```

Report without failing the build (numbers and PNGs, no assertions):

```
./gradlew testDebugUnitTest --tests 'com.eid.wedjat.screenshots.*' -Dwedjat.shots.reportOnly=true
```

The first run downloads Robolectric's `android-all` jar for API 35 (~120 MB).

## What is drawn

Every scenario is drawn on three phones, one test class each, because Robolectric
takes the screen size from the class annotation:

| class | pixels | dp grid | status bar | nav bar | cutout |
|---|---|---|---|---|---|
| `Shots1080x2400` | 1080x2400 | 432x960dp @400dpi | 72px | 60px (gesture) | none |
| `Shots1080x2340` | 1080x2340 | 432x936dp @400dpi | 72px | 60px (gesture) | none |
| `Shots1080x2400Notch` | 1080x2400 | 432x960dp @400dpi | 102px | 60px (gesture) | 160x78px, centred |

Density is 2.5 on purpose: 432dp x 2.5 is exactly 1080px, so the capture is the
real pixel grid and not a rounded one.

Five scenarios per phone:

1. `loading-chat` - page loading (progress 60%), chat site: the capsule floats over
   the page and the progress line is at the top edge.
2. `idle-chat` - settled page, chat site: the text box sits at the bottom of the
   screen, where the capsule floats.
3. `idle-form` - settled page, form site: the text box sits around 40% height.
4. `address-editing` - the capsule is tapped into editing mode (address field and
   the close button appear).
5. `tabs-sheet` - the tabs sheet is open. A sheet may cover the page by design, so
   this one only checks the insets.

The stand-in page (`PageFixture.kt`) has a site header pinned to y=0 - the thing
that ends up under the status bar - a body, and a text box, the thing the capsule
lands on.

## What is measured

Each scenario is captured twice: with the skin, and with the page alone. The pixels
that differ are the chrome - no colour guessing, so shadows and translucency count
as chrome. The page's own header and text box are found in the page-only capture by
colour, so the measurements follow the page wherever a fix moves it.

Then, per scenario:

- `chromeInStatusBarPx` - chrome pixels inside the status-bar inset. Must be 0.
- `chromeInNavBarPx` - chrome pixels inside the navigation-bar inset. Must be 0.
- `inputCoveredPct` - share of the page's text box covered by chrome, plus the
  solid share. Must be under 2%.
- `headerUnderStatusPct` - share of the site header hidden under the status bar.
  Must be 0.

Every measurement comes with the PNG it came from, and the failure message names
the file.

## Artifacts

```
app/build/screenshots/<profile>/<scenario>/full.png     the screen as the user sees it
app/build/screenshots/<profile>/<scenario>/page.png     the page alone, same frame
app/build/screenshots/<profile>/<scenario>/overlay.png  chrome painted red, the rects under test outlined
app/build/screenshots/report-<profile>.md               the table and the chrome islands, in dp
app/build/screenshots/metrics-<profile>.json            the same numbers, machine readable
app/build/screenshots/report.md                         every profile appended
```

`overlay.png` is the one to look at: red is the chrome, green is the site's header
and text box, orange is the status-bar band, blue is the navigation-bar band.

## The harness checks itself

`HarnessSelfCheck.statusBarInsetReachesCompose` draws a box with
`Modifier.statusBarsPadding()` and asserts it lands exactly at the 72px status bar
the harness dispatched. If the insets ever stop reaching Compose, that test fails
first, so a green run of the screenshot tests means the inset numbers are real.

## Limits

- The engine is not rendered. A real page can be taller, scroll, or draw its own
  fixed bars; this harness sees the chrome, which is where the reported bug was.
- Insets are dispatched by the harness, not by a system window. Values are chosen
  to match common phones; they are not read from a device.
- The Android-indic digits and Almarai come from `res/font` through Robolectric, so
  the text is the real font, but glyph rasterisation can differ by a pixel from a
  phone.
