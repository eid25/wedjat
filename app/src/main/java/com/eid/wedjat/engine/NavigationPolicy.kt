package com.eid.wedjat.engine

import android.net.Uri
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult

/**
 * GeckoView does not open external apps by itself; every scheme decision is ours.
 */
object NavigationPolicy {

    private val allowed = setOf("http", "https", "about", "data", "blob", "moz-extension", "file")

    fun decide(uri: String?, hasUserGesture: Boolean): GeckoResult<AllowOrDeny> {
        if (uri.isNullOrBlank()) return GeckoResult.allow()
        val parsed = runCatching { Uri.parse(uri) }.getOrNull() ?: return GeckoResult.deny()
        val scheme = parsed.scheme?.lowercase() ?: return GeckoResult.deny()
        if (scheme !in allowed) return GeckoResult.deny()
        if (parsed.host == "play.google.com" && !hasUserGesture) return GeckoResult.deny()
        return GeckoResult.allow()
    }
}
