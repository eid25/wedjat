package com.eid.wedjat.engine

import android.content.Context
import com.eid.wedjat.BuildConfig
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings

/**
 * One GeckoRuntime for the whole process.
 */
class EngineProvider(
    private val context: Context,
    private val forceDark: () -> Boolean = { false },
) {

    val runtime: GeckoRuntime by lazy {
        val blocking = ContentBlocking.Settings.Builder()
            .enhancedTrackingProtectionLevel(ContentBlocking.EtpLevel.STRICT)
            .cookieBehavior(ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS)
            .strictSocialTrackingProtection(true)
            .cookiePurging(true)
            .queryParameterStrippingEnabled(true)
            .build()

        val settings = GeckoRuntimeSettings.Builder()
            .contentBlocking(blocking)
            .preferredColorScheme(
                if (forceDark()) GeckoRuntimeSettings.COLOR_SCHEME_DARK
                else GeckoRuntimeSettings.COLOR_SCHEME_SYSTEM,
            )
            .consoleOutput(BuildConfig.DEBUG)
            .remoteDebuggingEnabled(BuildConfig.DEBUG)
            .build()

        GeckoRuntime.create(context, settings)
    }
}
