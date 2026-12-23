package com.eid.wedjat.library

/**
 * The address a link from another app carries.
 *
 * The manifest declares Wedjat as a browser for http and https, so other apps hand it
 * an `ACTION_VIEW` intent. Only those two schemes are taken: a `file:`, `content:` or
 * `javascript:` intent is not a web address and must not reach the engine.
 */
object IntentUrl {

    fun from(action: String?, scheme: String?, data: String?): String? {
        if (action != ACTION_VIEW) return null
        val raw = data?.trim().orEmpty()
        if (raw.isEmpty()) return null
        val cleanScheme = scheme?.trim()?.lowercase().orEmpty()
        if (cleanScheme != "http" && cleanScheme != "https") return null
        return raw
    }

    const val ACTION_VIEW = "android.intent.action.VIEW"
}
