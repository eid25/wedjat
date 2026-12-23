package com.eid.wedjat.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.eid.wedjat.ui.model.BrowserUiState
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
) {
    BackHandler(enabled = state.canGoBack) { actions.back() }
    WedjatSkin(state = state, actions = actions, engine = engine)
}
