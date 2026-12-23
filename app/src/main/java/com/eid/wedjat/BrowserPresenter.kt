package com.eid.wedjat

import android.content.Context
import android.net.Uri
import com.eid.wedjat.core.SearchEngine
import com.eid.wedjat.core.SettingsStore
import com.eid.wedjat.engine.AdBlockCounter
import com.eid.wedjat.engine.ExtensionManager
import com.eid.wedjat.engine.Notifications
import com.eid.wedjat.engine.TabManager
import com.eid.wedjat.ui.BrowserActions
import com.eid.wedjat.ui.model.BrowserTab
import com.eid.wedjat.ui.model.BrowserUiState
import com.eid.wedjat.ui.model.EngineStatus
import com.eid.wedjat.ui.model.ExtensionUi
import com.eid.wedjat.ui.model.Screen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class BrowserPresenter(
    context: Context,
    private val tabs: TabManager,
    counter: AdBlockCounter,
    boot: StateFlow<Boot>,
    private val settings: SettingsStore,
    private val extensions: ExtensionManager,
    private val scope: CoroutineScope,
) : BrowserActions {

    var onRequestNotifications: (() -> Unit)? = null
    var onPickExtensionFile: (() -> Unit)? = null

    private val screen = MutableStateFlow(Screen.BROWSER)
    private val busy = MutableStateFlow(false)
    private val message = MutableStateFlow<String?>(null)
    val notificationsAllowed = MutableStateFlow(Notifications.allowed(context))

    private data class Chrome(
        val screen: Screen,
        val engine: SearchEngine,
        val blocking: Boolean,
        val clearOnClose: Boolean,
        val blockScripts: Boolean,
        val forceDark: Boolean,
    )
    private data class Extras(
        val extensions: List<ExtensionUi>,
        val notificationsAllowed: Boolean,
        val busy: Boolean,
        val message: String?,
    )
    private data class Core(
        val tabs: List<BrowserTab>,
        val activeId: String?,
        val perTab: Map<String, Int>,
        val total: Int,
        val boot: Boot,
    )

    private val privacy = combine(settings.clearOnClose, settings.blockScripts, settings.forceDark) { c, b, f ->
        Triple(c, b, f)
    }

    private val chrome = combine(
        combine(screen, settings.searchEngine, settings.blocking) { s, e, b -> Triple(s, e, b) },
        privacy,
    ) { base, priv ->
        Chrome(base.first, base.second, base.third, priv.first, priv.second, priv.third)
    }

    private val extras = combine(extensions.extensions, notificationsAllowed, busy, message) { list, allowed, isBusy, msg ->
        Extras(
            extensions = list.map { ExtensionUi(it.id, it.name, it.version, it.builtIn, it.enabled) },
            notificationsAllowed = allowed,
            busy = isBusy,
            message = msg,
        )
    }

    private val core = combine(tabs.tabs, tabs.activeId, counter.perTab, counter.total, boot) {
            list, activeId, perTab, total, bootState ->
        Core(
            tabs = list.map {
                BrowserTab(it.id, it.url, it.title, it.progress, it.canGoBack, it.canGoForward, it.live, it.scrollY)
            },
            activeId = activeId,
            perTab = perTab,
            total = total,
            boot = bootState,
        )
    }

    val state: StateFlow<BrowserUiState> = combine(core, chrome, extras) { c, ch, ex ->
        BrowserUiState(
            status = when (c.boot) {
                Boot.Starting -> EngineStatus.STARTING
                is Boot.Ready -> EngineStatus.READY
                is Boot.Failed -> EngineStatus.FAILED
            },
            engineDetail = when (c.boot) {
                Boot.Starting -> "starting engine…"
                is Boot.Ready -> "uBlock ${c.boot.ublockVersion}"
                is Boot.Failed -> c.boot.message
            },
            tabs = c.tabs,
            activeTabId = c.activeId,
            blockedInActiveTab = c.perTab[c.activeId] ?: 0,
            blockedTotal = c.total,
            blockingEnabled = ch.blocking,
            clearOnClose = ch.clearOnClose,
            blockScripts = ch.blockScripts,
            forceDark = ch.forceDark,
            screen = ch.screen,
            searchEngine = ch.engine,
            extensions = ex.extensions,
            notificationsAllowed = ex.notificationsAllowed,
            busy = ex.busy,
            message = ex.message,
        )
    }.stateIn(scope, SharingStarted.Eagerly, BrowserUiState())

    private val activeId get() = tabs.activeId.value

    override fun navigate(input: String) = activeId?.let { tabs.navigate(it, input) } ?: Unit
    override fun back() = activeId?.let { tabs.goBack(it) } ?: Unit
    override fun forward() = activeId?.let { tabs.goForward(it) } ?: Unit
    override fun reload() = activeId?.let { tabs.reload(it) } ?: Unit
    override fun newTab() { tabs.newTab() }
    override fun selectTab(tabId: String) = tabs.select(tabId)
    override fun closeTab(tabId: String) = tabs.close(tabId)

    override fun openSettings() { screen.value = Screen.SETTINGS }
    override fun closeSettings() {
        screen.value = Screen.BROWSER
        message.value = null
    }

    override fun setSearchEngine(id: String) = settings.setSearchEngine(SearchEngine.of(id))

    override fun setBlocking(enabled: Boolean) {
        settings.setBlocking(enabled)
        run("الحجب") { extensions.setEnabled(ExtensionManager.UBLOCK_ID, enabled) }
    }

    override fun setExtensionEnabled(id: String, enabled: Boolean) {
        if (id == ExtensionManager.UBLOCK_ID) settings.setBlocking(enabled)
        run("الإضافة") { extensions.setEnabled(id, enabled) }
    }

    override fun removeExtension(id: String) = run("المسح") { extensions.remove(id) }
    override fun installExtensionFromUrl(url: String) = run("التركيب") { extensions.installFromUrl(url) }
    override fun pickExtensionFile() { onPickExtensionFile?.invoke() }
    override fun installExtensionFromFile(uri: String) =
        run("التركيب من ملف") { extensions.installFromFile(Uri.parse(uri)) }

    override fun requestNotifications() {
        if (notificationsAllowed.value) return
        settings.notificationsAsked = true
        onRequestNotifications?.invoke()
    }

    override fun clearMessage() { message.value = null }

    override fun setClearOnClose(value: Boolean) = settings.setClearOnClose(value)
    override fun setBlockScripts(value: Boolean) {
        settings.setBlockScripts(value)
        message.value = if (value) "حجب السكربتات اتفعّل — بيطبق على التبويبات الجديدة" else "السكربتات مسموحة"
    }
    override fun setForceDark(value: Boolean) {
        settings.setForceDark(value)
        message.value = if (value) "الوضع الليلي القسري بيتطبق بعد إعادة فتح التطبيق" else "الوضع الليلي القسري اتقفل"
    }
    override fun reopenClosedTab() = tabs.reopenClosed()
    override fun relaxCurrentSite() {
        tabs.relaxCurrentSite()
        message.value = "الموقع فتح في تبويب جديد بحماية تتبع مقفولة"
    }

    fun onNotificationPermissionResult(granted: Boolean) {
        notificationsAllowed.value = granted
        message.value = if (granted) "الإشعارات اتفعّلت" else "الإشعارات مقفولة من إعدادات أندرويد"
    }

    private fun run(label: String, block: suspend () -> Unit) {
        scope.launch {
            busy.value = true
            message.value = null
            runCatching { block() }
                .onSuccess { message.value = "$label: تم" }
                .onFailure { message.value = "$label فشل: ${it.message ?: it::class.java.simpleName}" }
            busy.value = false
        }
    }
}
