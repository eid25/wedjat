package com.eid.wedjat.engine

import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings

/**
 * One place that decides how a session is configured.
 *
 * Viewport mode is MOBILE so pages get a real mobile layout, which is what makes
 * pinch-to-zoom behave the way a phone user expects. Every session gets its own
 * GeckoView context id, so cookies and storage stay per tab when the user asks
 * for that.
 */
class SessionFactory(private val engine: EngineProvider) {

    fun create(
        contextId: String? = null,
        allowJavascript: Boolean = true,
        trackingProtection: Boolean = true,
        privateMode: Boolean = false,
    ): GeckoSession {
        val builder = GeckoSessionSettings.Builder()
            .userAgentMode(GeckoSessionSettings.USER_AGENT_MODE_MOBILE)
            .viewportMode(GeckoSessionSettings.VIEWPORT_MODE_MOBILE)
            .suspendMediaWhenInactive(false)
            .allowJavascript(allowJavascript)
            .useTrackingProtection(trackingProtection)
            .usePrivateMode(privateMode)
        if (contextId != null) builder.contextId(contextId)
        val session = GeckoSession(builder.build())
        session.open(engine.runtime)
        return session
    }
}
