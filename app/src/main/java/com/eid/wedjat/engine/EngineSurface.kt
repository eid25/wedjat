package com.eid.wedjat.engine

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import org.mozilla.geckoview.GeckoView

/**
 * The only Compose surface that knows GeckoView exists.
 * A skin receives this as a slot: `engine: @Composable (Modifier) -> Unit`.
 */
@Composable
fun EngineSurface(
    tabId: String?,
    tabs: TabManager,
    modifier: Modifier = Modifier,
) {
    AndroidView(
        modifier = modifier,
        factory = { context -> GeckoView(context) },
        update = { view ->
            val session = tabId?.let { tabs.session(it) }
            if (session != null && view.session !== session) {
                view.releaseSession()
                view.setSession(session)
            }
        },
    )
}
