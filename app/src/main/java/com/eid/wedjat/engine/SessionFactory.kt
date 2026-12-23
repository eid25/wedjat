package com.eid.wedjat.engine

import com.eid.wedjat.library.SiteContainers
import com.eid.wedjat.library.UrlTools
import com.eid.wedjat.library.ProfileModel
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
class SessionFactory(
    private val engine: EngineProvider,
    private val containersEnabled: () -> Boolean = { false },
) {

    /**
     * The cookie jar a page for [url] belongs in. With containers off, or for a host
     * that cannot own one, this is the shared jar every ordinary tab uses.
     */
    fun containerFor(url: String?, profileId: String = ProfileModel.DEFAULT_PROFILE_ID): String {
        val base = if (!containersEnabled()) {
            SiteContainers.SHARED
        } else {
            val host = if (url.isNullOrBlank()) null else UrlTools.host(url)
            SiteContainers.containerFor(host, enabled = true)
        }
        return if (profileId == ProfileModel.DEFAULT_PROFILE_ID) {
            base
        } else {
            "${ProfileModel.contextPrefix(profileId, false)}-$base"
        }
    }

    /**
     * True when going from [fromUrl] to [toUrl] means another site's jar.
     *
     * A blank [fromUrl] is a new tab: it starts in the shared jar, so the first
     * site it opens has to move into that site's own jar like any other move.
     */
    fun crossesContainer(
        fromUrl: String?,
        toUrl: String?,
        profileId: String = ProfileModel.DEFAULT_PROFILE_ID,
    ): Boolean {
        if (!containersEnabled()) return false
        if (toUrl.isNullOrBlank()) return false
        return containerFor(fromUrl, profileId) != containerFor(toUrl, profileId)
    }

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
