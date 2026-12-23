package com.eid.wedjat.engine

import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings

class SessionFactory(private val engine: EngineProvider) {

    fun create(
        contextId: String? = null,
        allowJavascript: Boolean = true,
        trackingProtection: Boolean = true,
    ): GeckoSession {
        val builder = GeckoSessionSettings.Builder()
            .userAgentMode(GeckoSessionSettings.USER_AGENT_MODE_MOBILE)
            .suspendMediaWhenInactive(false)
            .allowJavascript(allowJavascript)
            .useTrackingProtection(trackingProtection)
        if (contextId != null) builder.contextId(contextId)
        val session = GeckoSession(builder.build())
        session.open(engine.runtime)
        return session
    }
}
