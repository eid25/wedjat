package com.eid.wedjat

import android.content.Context
import android.util.Log
import com.eid.wedjat.engine.AdBlockCounter
import com.eid.wedjat.engine.EngineProvider
import com.eid.wedjat.engine.ExtensionInstaller
import com.eid.wedjat.engine.SessionFactory
import com.eid.wedjat.engine.TabManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface Boot {
    data object Starting : Boot
    data class Ready(val ublockVersion: String) : Boot
    data class Failed(val message: String) : Boot
}

/**
 * Manual dependency container (no Hilt, per the architecture doc).
 */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _boot = MutableStateFlow<Boot>(Boot.Starting)
    val boot: StateFlow<Boot> = _boot.asStateFlow()

    val engine = EngineProvider(appContext)
    private val installer = ExtensionInstaller(engine)
    val counter = AdBlockCounter(appContext)
    val tabs = TabManager(SessionFactory(engine), counter)
    val presenter = BrowserPresenter(tabs, counter, boot, scope)

    private var started = false

    /** Install built-in extensions first, then open the first tab. */
    fun start() {
        if (started) return
        started = true
        scope.launch {
            try {
                Log.i(WedjatApp.TAG, "installing built-in extensions")
                val ublock = installer.installUblock()
                val version = ublock.metaData.version
                tabs.onExtensionReady(ublock)
                _boot.value = Boot.Ready(version)
                Log.i(WedjatApp.TAG, "uBlock Origin ready: $version")
                tabs.newTab(HOME_URL)
            } catch (t: Throwable) {
                Log.e(WedjatApp.TAG, "boot failed", t)
                _boot.value = Boot.Failed(t.message ?: t::class.java.simpleName)
                // Still open a tab so the engine itself can be exercised.
                runCatching { tabs.newTab(HOME_URL) }
            }
        }
    }

    companion object {
        const val HOME_URL = "https://example.com"
    }
}
