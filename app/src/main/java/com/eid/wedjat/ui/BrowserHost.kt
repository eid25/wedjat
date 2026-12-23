package com.eid.wedjat.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.eid.wedjat.ui.model.BrowserUiState
import com.eid.wedjat.ui.model.Screen
import com.eid.wedjat.ui.skin.WedjatSkin

/**
 * Stable seam: state in, actions out, engine surface handed in as a slot.
 * Swapping the design means replacing [WedjatSkin] and nothing else.
 */
@Composable
fun BrowserHost(
    state: BrowserUiState,
    actions: BrowserActions,
    engine: @Composable (Modifier) -> Unit,
    splitEngine: (@Composable (Modifier) -> Unit)? = null,
    extensionPrompt: com.eid.wedjat.engine.ExtensionPermissionRequest? = null,
) {
    // Back belongs to whatever is on top. While a screen, the reader or a sheet is
    // open, the page's own history must not swallow the press.
    val pageOwnsBack = state.canGoBack &&
        state.screen == Screen.BROWSER &&
        !state.reader.visible &&
        state.sheet == null &&
        !state.showStartScreen
    BackHandler(enabled = pageOwnsBack) { actions.back() }
    WedjatSkin(
        state = state,
        actions = actions,
        engine = engine,
        splitEngine = splitEngine,
        extensionPrompt = extensionPrompt,
    )
}
