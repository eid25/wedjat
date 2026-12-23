package com.eid.wedjat

import android.content.Context
import android.util.Log
import com.eid.wedjat.core.SettingsStore
import com.eid.wedjat.engine.AdBlockCounter
import com.eid.wedjat.engine.DownloadManager
import com.eid.wedjat.engine.EngineProvider
import com.eid.wedjat.engine.ExtensionManager
import com.eid.wedjat.engine.Notifications
import com.eid.wedjat.engine.SessionFactory
import com.eid.wedjat.engine.TabManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.mozilla.geckoview.WebNotification
import org.mozilla.geckoview.WebNotificationDelegate
import java.util.concurrent.atomic.AtomicInteger

sealed interface Boot {
    data object Starting : Boot
    data class Ready(val ublockVersion: String) : Boot
    data class Failed(val message: String) : Boot
}

class AppContainer(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _boot = MutableStateFlow<Boot>(Boot.Starting)
    val boot: StateFlow<Boot> = _boot.asStateFlow()

    val settings = SettingsStore(appContext)
    val engine = EngineProvider(appContext) { settings.forceDark.value }
    val counter = AdBlockCounter(appContext)
    private val downloads = DownloadManager(appContext, scope)
    val extensions = ExtensionManager(appContext, engine, settings)
    val tabs = TabManager(
        sessions = SessionFactory(engine),
        storage = engine.runtime.storageController,
        counter = counter,
        settings = settings,
        downloads = downloads,
        notificationsAllowed = { Notifications.allowed(appContext) },
    )
    val presenter = BrowserPresenter(
        context = appContext,
        tabs = tabs,
        counter = counter,
        boot = boot,
        settings = settings,
        extensions = extensions,
        scope = scope,
    )

    private var started = false
    private val notificationIds = AtomicInteger(2000)

    fun start() {
        if (started) return
        started = true
        Notifications.ensureChannels(appContext)
        engine.runtime.setWebNotificationDelegate(object : WebNotificationDelegate {
            override fun onShowNotification(notification: WebNotification) {
                notification.show()
                Notifications.webNotification(
                    appContext,
                    notificationIds.incrementAndGet(),
                    notification.title.orEmpty(),
                    notification.text.orEmpty(),
                )
            }
        })
        extensions.installPromptDelegate()
        scope.launch {
            try {
                Log.i(WedjatApp.TAG, "installing built-in extensions")
                val ublock = extensions.installBuiltInUblock()
                if (!settings.blocking.value) {
                    extensions.setEnabled(ExtensionManager.UBLOCK_ID, false)
                }
                tabs.onExtensionReady(ublock)
                _boot.value = Boot.Ready(ublock.metaData.version)
                Log.i(WedjatApp.TAG, "uBlock Origin ready: ${ublock.metaData.version}")
                tabs.newTab(HOME_URL)
            } catch (t: Throwable) {
                Log.e(WedjatApp.TAG, "boot failed", t)
                _boot.value = Boot.Failed(t.message ?: t::class.java.simpleName)
                runCatching { tabs.newTab(HOME_URL) }
            }
        }
    }

    companion object {
        const val HOME_URL = "https://example.com"
    }
}
