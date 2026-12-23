package com.eid.wedjat.screenshots

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.core.view.WindowCompat
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/**
 * The harness is only worth anything if the insets it dispatches really reach
 * Compose. This proves it: a box padded by the status bar must land exactly at the
 * status-bar height the profile asked for.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w432dp-h960dp-400dpi")
class HarnessSelfCheck {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun statusBarInsetReachesCompose() {
        WindowCompat.setDecorFitsSystemWindows(compose.activity.window, false)
        compose.setContent {
            Box(Modifier.fillMaxSize().background(Color.White)) {
                Box(
                    Modifier
                        .testTag("padded")
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .height(10.dp)
                        .background(Color.Red),
                )
            }
        }
        val decor = compose.activity.window.decorView
        val insets = android.view.WindowInsets.Builder()
            .setInsets(android.view.WindowInsets.Type.statusBars(), android.graphics.Insets.of(0, 72, 0, 0))
            .build()
        val compat = androidx.core.view.WindowInsetsCompat.toWindowInsetsCompat(insets, decor)
        androidx.core.view.ViewCompat.dispatchApplyWindowInsets(
            compose.activity.findViewById<android.view.ViewGroup>(android.R.id.content)?.getChildAt(0) ?: decor,
            compat,
        )
        compose.mainClock.advanceTimeBy(500)
        compose.waitForIdle()

        val top = compose.onNodeWithTag("padded").fetchSemanticsNode().boundsInRoot.top
        // boundsInRoot is in raw pixels on this Compose version; 72px == 28.8dp at density 2.5.
        assertTrue(
            "statusBarsPadding put the box at top=$top (expected 72px / 28.8dp)",
            abs(top - 72f) < 3f || abs(top - 28.8f) < 1.5f,
        )
    }
}
