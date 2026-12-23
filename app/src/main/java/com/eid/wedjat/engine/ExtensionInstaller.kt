package com.eid.wedjat.engine

import android.util.Log
import org.mozilla.geckoview.WebExtension

/**
 * Installs the built-in extensions from assets.
 * uBlock Origin is shipped unmodified from the AMO XPI (MV2, id uBlock0@raymondhill.net).
 */
class ExtensionInstaller(private val engine: EngineProvider) {

    private val controller get() = engine.runtime.webExtensionController

    suspend fun installUblock(): WebExtension = install(UBLOCK_URI, UBLOCK_ID)

    private suspend fun install(uri: String, id: String): WebExtension {
        Log.i(TAG, "ensureBuiltIn $id from $uri")
        val ext = controller.ensureBuiltIn(uri, id).await()
            ?: throw IllegalStateException("ensureBuiltIn returned null for $id")
        controller.setAllowedInPrivateBrowsing(ext, true).await()
        Log.i(TAG, "built-in ready: id=${ext.id} version=${ext.metaData.version} builtIn=${ext.isBuiltIn}")
        return ext
    }

    companion object {
        private const val TAG = "Wedjat"
        // Trailing slash is required.
        const val UBLOCK_URI = "resource://android/assets/extensions/ublock/"
        const val UBLOCK_ID = "uBlock0@raymondhill.net"
    }
}
