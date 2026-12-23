package com.eid.wedjat.engine

import android.content.Context
import android.net.Uri
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession

/**
 * GeckoView does not open external apps by itself; every scheme decision is ours.
 *
 * It is also where popups are stopped: a load that asks for a new window with no user gesture
 * behind it is a popup, and denying it here means the tab manager never turns it into a tab.
 */
object NavigationPolicy {

    private val allowed = setOf("http", "https", "about", "data", "blob", "moz-extension", "file")

    @Volatile
    private var appContext: Context? = null

    /** Called once by the engine, so the request-based overload can read the switch. */
    fun bind(context: Context) {
        appContext = context.applicationContext
    }

    /** Scheme policy, kept for the tab manager's existing call site. */
    fun decide(uri: String?, hasUserGesture: Boolean): GeckoResult<AllowOrDeny> {
        if (uri.isNullOrBlank()) return GeckoResult.allow()
        val parsed = runCatching { Uri.parse(uri) }.getOrNull() ?: return GeckoResult.deny()
        val scheme = parsed.scheme?.lowercase() ?: return GeckoResult.deny()
        if (scheme !in allowed) return GeckoResult.deny()
        if (parsed.host == "play.google.com" && !hasUserGesture) return GeckoResult.deny()
        return GeckoResult.allow()
    }

    /**
     * Full decision for a load request. Prefer this from the navigation delegate: it can see
     * [GeckoSession.NavigationDelegate.LoadRequest.target], the only place GeckoView says
     * "this wanted a new window".
     */
    fun decide(request: GeckoSession.NavigationDelegate.LoadRequest): GeckoResult<AllowOrDeny> {
        val context = appContext
        val blockPopups = context?.let { PrivacySettings.get(it).blockPopups.value } ?: true
        return decide(request, blockPopups)
    }

    fun decide(
        request: GeckoSession.NavigationDelegate.LoadRequest,
        blockPopups: Boolean,
    ): GeckoResult<AllowOrDeny> {
        if (blockPopups && isPopup(request)) return GeckoResult.deny()
        return decide(request.uri, request.hasUserGesture)
    }

    /** A new-window request with no user gesture behind it, and not just a redirect. */
    fun isPopup(request: GeckoSession.NavigationDelegate.LoadRequest): Boolean =
        request.target == GeckoSession.NavigationDelegate.TARGET_WINDOW_NEW &&
            !request.hasUserGesture &&
            !request.isRedirect
}
