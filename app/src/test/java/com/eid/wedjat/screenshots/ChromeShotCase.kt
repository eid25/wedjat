package com.eid.wedjat.screenshots

import android.graphics.Insets as AndroidInsets
import android.view.DisplayCutout
import android.view.WindowInsets
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.eid.wedjat.core.UiLang
import com.eid.wedjat.ui.BrowserHost
import com.eid.wedjat.ui.model.BrowserTab
import com.eid.wedjat.ui.model.BrowserUiState
import com.eid.wedjat.ui.model.EngineStatus
import com.eid.wedjat.ui.model.SheetUi
import com.eid.wedjat.ui.theme.WedjatTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import java.awt.Color as AwtColor
import java.io.File

/**
 * Draws the real skin over a stand-in page, on one [DeviceProfile], and measures
 * what the chrome covers. Nothing here is specific to one screen size: the
 * subclasses only pick the profile.
 */
abstract class ChromeShotCase {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    abstract val profile: DeviceProfile

    /** Compose allows one setContent per test, so the scenario is switched by state. */
    private var scenarioIndex by mutableStateOf(0)
    private var showChrome by mutableStateOf(true)
    private val actions = NoopActions()

    /** Every scenario is captured before anything is asserted, so one failure never hides the rest. */
    @Test
    fun chromeDoesNotSitOnThePage() {
        WindowCompat.setDecorFitsSystemWindows(compose.activity.window, false)
        compose.setContent {
            key(scenarioIndex) {
                val scenario = SCENARIOS[scenarioIndex]
                val direction = if (scenario.state.lang == UiLang.AR) LayoutDirection.Rtl else LayoutDirection.Ltr
                CompositionLocalProvider(LocalLayoutDirection provides direction) {
                    WedjatTheme {
                        if (showChrome) {
                            BrowserHost(
                                state = scenario.state,
                                actions = actions,
                                engine = { modifier -> PageFixture(scenario.page, modifier) },
                            )
                        } else {
                            PageFixture(scenario.page, Modifier.fillMaxSize())
                        }
                    }
                }
            }
        }
        settle()

        val problems = mutableListOf<String>()
        for (index in SCENARIOS.indices) problems += capture(index)
        writeReport()
        if (problems.isNotEmpty() && !System.getProperty("wedjat.shots.reportOnly").toBoolean()) {
            fail(problems.joinToString("\n\n"))
        }
    }

    private fun capture(index: Int): List<String> {
        val scenario = SCENARIOS[index]
        compose.runOnUiThread {
            scenarioIndex = index
            showChrome = true
        }
        dispatchInsets()
        settle()

        if (scenario.tapCapsule) {
            compose.onRoot().performTouchInput {
                click(Offset(width * 0.5f, height.toFloat() - profile.dp(64f)))
            }
            settle()
        }

        val dir = File("build/screenshots/${profile.id}/${scenario.id}").apply { mkdirs() }
        val fullFile = File(dir, "full.png")
        val pageFile = File(dir, "page.png")
        compose.onRoot().captureRoboImage(fullFile.path)

        compose.runOnUiThread { showChrome = false }
        settle()
        compose.onRoot().captureRoboImage(pageFile.path)

        return analyse(scenario, fullFile, pageFile, dir)
    }

    /** The insets the system would hand the window: status bar, navigation bar, and the notch. */
    private fun dispatchInsets() {
        val decor = compose.activity.window.decorView
        val status = AndroidInsets.of(0, profile.statusBarPx, 0, 0)
        val nav = AndroidInsets.of(0, 0, 0, profile.navBarPx)
        val builder = WindowInsets.Builder()
            .setInsets(WindowInsets.Type.statusBars(), status)
            .setInsets(WindowInsets.Type.navigationBars(), nav)
            .setInsets(WindowInsets.Type.systemGestures(), nav)
        if (profile.cutoutHeightPx > 0) {
            val left = (profile.widthPx - profile.cutoutWidthPx) / 2
            builder.setDisplayCutout(
                DisplayCutout(
                    AndroidInsets.of(left, profile.cutoutHeightPx, left, 0),
                    android.graphics.Rect(left, 0, left + profile.cutoutWidthPx, profile.cutoutHeightPx),
                    android.graphics.Rect(0, 0, 0, 0),
                    android.graphics.Rect(0, 0, 0, 0),
                    android.graphics.Rect(0, 0, 0, 0),
                ),
            )
        }
        val compat = WindowInsetsCompat.toWindowInsetsCompat(builder.build(), decor)
        val content = compose.activity.findViewById<android.view.ViewGroup>(android.R.id.content)
        ViewCompat.dispatchApplyWindowInsets(content?.getChildAt(0) ?: decor, compat)
        ViewCompat.dispatchApplyWindowInsets(decor, compat)
    }

    private fun settle() {
        compose.mainClock.advanceTimeBy(2_000)
        compose.waitForIdle()
    }

    private fun analyse(scenario: Scenario, fullFile: File, pageFile: File, dir: File): List<String> {
        val full = Pixels.load(fullFile)
        val page = Pixels.load(pageFile)
        val width = full.width
        val height = full.height
        val fullArgb = Pixels.argb(full)
        val pageArgb = Pixels.argb(page)

        val chrome = Pixels.diffMask(fullArgb, pageArgb, tolerance = 8)
        val solid = Pixels.diffMask(fullArgb, pageArgb, tolerance = 40)
        val islands = Pixels.components(chrome, width, height)

        val statusBand = Box(0, 0, width, profile.statusBarPx)
        val navBand = Box(0, height - profile.navBarPx, width, height)

        // Where the page really put its own furniture, read off the page-only render.
        val siteHeader = Pixels.components(
            Pixels.colourMask(pageArgb, PageColors.HEADER_ARGB, tolerance = 6), width, height, minPixels = 5_000,
        ).firstOrNull()
        val inputBox = Pixels.components(
            Pixels.colourMask(pageArgb, PageColors.FIELD_ARGB, tolerance = 4), width, height, minPixels = 5_000,
        ).firstOrNull()

        val chromeInStatus = Pixels.count(chrome, width, statusBand)
        val chromeInNav = Pixels.count(chrome, width, navBand)
        val inputCovered = inputBox?.let { Pixels.count(chrome, width, it) } ?: 0
        val inputCoveredSolid = inputBox?.let { Pixels.count(solid, width, it) } ?: 0
        val headerHidden = siteHeader?.let { h ->
            val band = Box(0, 0, width, profile.statusBarPx)
            Pixels.count(Pixels.colourMask(pageArgb, PageColors.HEADER_ARGB, 6), width, band)
        } ?: 0
        val headerArea = siteHeader?.area ?: 1

        val metrics = Metrics(
            profile = profile.id,
            scenario = scenario.id,
            scenarioTitle = scenario.title,
            width = width,
            height = height,
            statusBarPx = profile.statusBarPx,
            navBarPx = profile.navBarPx,
            chromePixels = chrome.count { it },
            chromeInStatusBar = chromeInStatus,
            chromeInNavBar = chromeInNav,
            inputBox = inputBox,
            inputCovered = inputCovered,
            inputCoveredPct = if (inputBox == null) 0.0 else 100.0 * inputCovered / inputBox.area,
            inputCoveredSolidPct = if (inputBox == null) 0.0 else 100.0 * inputCoveredSolid / inputBox.area,
            siteHeader = siteHeader,
            headerHiddenPct = 100.0 * headerHidden / headerArea,
            islands = islands,
        )
        metricsAll += metrics

        Pixels.overlay(
            full = full,
            mask = chrome,
            guides = buildList {
                add(statusBand to AwtColor(255, 140, 0))
                add(navBand to AwtColor(0, 170, 255))
                siteHeader?.let { add(it to AwtColor(0, 200, 120)) }
                inputBox?.let { add(it to AwtColor(0, 200, 120)) }
            },
            islands = islands,
            out = File(dir, "overlay.png"),
        )

        return if (scenario.expectPageClear) checks(scenario, metrics) else emptyList()
    }

    private fun checks(scenario: Scenario, m: Metrics): List<String> {
        val out = mutableListOf<String>()
        val where = "build/screenshots/${profile.id}/${scenario.id}/"
        if (m.chromeInStatusBar > 0) {
            out += "${m.profile}/${m.scenario}: chrome draws inside the status-bar inset " +
                "(${m.chromeInStatusBar}px of it). See ${where}overlay.png"
        }
        if (m.chromeInNavBar > 0) {
            out += "${m.profile}/${m.scenario}: chrome draws inside the navigation-bar inset " +
                "(${m.chromeInNavBar}px of it). See ${where}overlay.png"
        }
        if (m.inputCoveredPct > 2.0) {
            out += "${m.profile}/${m.scenario}: chrome covers ${"%.1f".format(m.inputCoveredPct)}% of the page's " +
                "text box (${"%.1f".format(m.inputCoveredSolidPct)}% solid). See ${where}overlay.png"
        }
        if (m.headerHiddenPct > 1.0) {
            out += "${m.profile}/${m.scenario}: ${"%.0f".format(m.headerHiddenPct)}% of the site header sits under " +
                "the status bar. See ${where}overlay.png"
        }
        return out
    }

    private fun writeReport() {
        Report.writeAll(metricsAll, profile)
    }

    private val metricsAll = mutableListOf<Metrics>()

    companion object {
        val SCENARIOS: List<Scenario> = listOf(
            Scenario(
                id = "loading-chat",
                title = "Page loading (60%) over a chat site: capsule + progress bar",
                page = PageKind.CHAT,
                state = browserState(progress = 60),
            ),
            Scenario(
                id = "idle-chat",
                title = "Settled page, chat site: capsule over the text box",
                page = PageKind.CHAT,
                state = browserState(progress = 0),
            ),
            Scenario(
                id = "idle-form",
                title = "Settled page, form site: text box in the middle",
                page = PageKind.FORM,
                state = browserState(progress = 0),
            ),
            Scenario(
                id = "address-editing",
                title = "Capsule in editing mode (address field + close button)",
                page = PageKind.CHAT,
                state = browserState(progress = 0),
                tapCapsule = true,
            ),
            Scenario(
                id = "tabs-sheet",
                title = "Tabs sheet open (a sheet may cover the page by design)",
                page = PageKind.CHAT,
                state = browserState(progress = 0).copy(sheet = SheetUi(history = false)),
                expectPageClear = false,
            ),
        )

        fun browserState(progress: Int): BrowserUiState = BrowserUiState(
            status = EngineStatus.READY,
            tabs = listOf(
                BrowserTab(
                    id = "t1",
                    url = "https://gemini.google.com/app/1a2b3c",
                    title = "Gemini",
                    progress = progress,
                    canGoBack = true,
                    canGoForward = false,
                    live = true,
                ),
                BrowserTab(
                    id = "t2",
                    url = "https://news.example.com/story",
                    title = "News",
                    progress = 100,
                    canGoBack = true,
                    canGoForward = false,
                    live = false,
                ),
                BrowserTab(
                    id = "t3",
                    url = "https://x.com/home",
                    title = "X",
                    progress = 100,
                    canGoBack = false,
                    canGoForward = false,
                    live = false,
                ),
            ),
            activeTabId = "t1",
            blockedInActiveTab = 128,
            blockedTotal = 4211,
            lang = UiLang.AR,
        )
    }
}

data class Scenario(
    val id: String,
    val title: String,
    val page: PageKind,
    val state: BrowserUiState,
    val tapCapsule: Boolean = false,
    val expectPageClear: Boolean = true,
)

data class Metrics(
    val profile: String,
    val scenario: String,
    val scenarioTitle: String,
    val width: Int,
    val height: Int,
    val statusBarPx: Int,
    val navBarPx: Int,
    val chromePixels: Int,
    val chromeInStatusBar: Int,
    val chromeInNavBar: Int,
    val inputBox: Box?,
    val inputCovered: Int,
    val inputCoveredPct: Double,
    val inputCoveredSolidPct: Double,
    val siteHeader: Box?,
    val headerHiddenPct: Double,
    val islands: List<Box>,
)
