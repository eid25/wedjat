package com.eid.wedjat.engine

import android.util.Log
import com.eid.wedjat.core.SettingsStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.WebExtension
import java.util.concurrent.atomic.AtomicLong

data class Tab(
    val id: String,
    val url: String = "",
    val title: String = "",
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val live: Boolean = true,
    val scrollY: Int = 0,
)

class TabManager(
    private val sessions: SessionFactory,
    private val storage: org.mozilla.geckoview.StorageController,
    private val counter: AdBlockCounter,
    private val settings: SettingsStore,
    private val downloads: DownloadManager,
    private val notificationsAllowed: () -> Boolean,
) {

    private val seq = AtomicLong(1)
    private val live = mutableMapOf<String, GeckoSession>()
    private var ublock: WebExtension? = null

    private val _tabs = MutableStateFlow<List<Tab>>(emptyList())
    val tabs: StateFlow<List<Tab>> = _tabs.asStateFlow()

    private val _activeId = MutableStateFlow<String?>(null)
    val activeId: StateFlow<String?> = _activeId.asStateFlow()

    private val _lastClosed = MutableStateFlow<Tab?>(null)
    val lastClosed: StateFlow<Tab?> = _lastClosed.asStateFlow()

    fun onExtensionReady(extension: WebExtension) {
        ublock = extension
        live.forEach { (id, session) -> counter.attach(id, session, extension) }
    }

    fun session(tabId: String): GeckoSession? = live[tabId]

    fun newTab(url: String? = null, relaxed: Boolean = false): String {
        if (_tabs.value.size >= MAX_TABS) evictOne()
        val id = "tab-" + seq.getAndIncrement()
        val session = sessions.create(
            contextId = id,
            allowJavascript = !settings.blockScripts.value,
            trackingProtection = !relaxed,
        )
        live[id] = session
        attach(id, session)
        _tabs.update { it + Tab(id = id) }
        select(id)
        if (!url.isNullOrBlank()) session.loadUri(url)
        Log.i(TAG, "new tab $id (live=${live.size})")
        return id
    }

    fun select(tabId: String) {
        val tab = _tabs.value.firstOrNull { it.id == tabId } ?: return
        _activeId.value = tabId
        if (tabId !in live) {
            val session = sessions.create(
                contextId = tabId,
                allowJavascript = !settings.blockScripts.value,
            )
            live[tabId] = session
            attach(tabId, session)
            _tabs.update { list -> list.map { if (it.id == tabId) it.copy(live = true) else it } }
            if (tab.url.isNotBlank()) session.loadUri(tab.url)
        }
        live.forEach { (id, session) -> session.setActive(id == tabId) }
        live[tabId]?.setFocused(true)
    }

    fun close(tabId: String) {
        _tabs.value.firstOrNull { it.id == tabId }?.let { _lastClosed.value = it }
        live.remove(tabId)?.let {
            it.setActive(false)
            it.close()
        }
        if (settings.clearOnClose.value) {
            runCatching { storage.clearDataForSessionContext(tabId) }
        }
        counter.forget(tabId)
        _tabs.update { list -> list.filterNot { it.id == tabId } }
        if (_activeId.value == tabId) {
            _activeId.value = _tabs.value.lastOrNull()?.id
            _activeId.value?.let { select(it) }
        }
    }

    fun navigate(tabId: String, input: String) {
        val url = normalize(input)
        live[tabId]?.loadUri(url)
        update(tabId) { it.copy(url = url) }
    }

    /** Reopens the last closed tab with its URL. */
    fun reopenClosed() {
        val tab = _lastClosed.value ?: return
        _lastClosed.value = null
        newTab(tab.url.ifBlank { null })
    }

    /** Opens the current site again with tracking protection off for this tab only. */
    fun relaxCurrentSite() {
        val current = _tabs.value.firstOrNull { it.id == _activeId.value } ?: return
        newTab(current.url.ifBlank { null }, relaxed = true)
    }

    fun goBack(tabId: String) = live[tabId]?.goBack() ?: Unit
    fun goForward(tabId: String) = live[tabId]?.goForward() ?: Unit
    fun reload(tabId: String) = live[tabId]?.reload() ?: Unit

    fun trimBackgroundSessions() {
        val active = _activeId.value
        val victims = live.keys.filter { it != active }
        if (victims.isEmpty()) return
        victims.forEach { id ->
            live.remove(id)?.let {
                it.setActive(false)
                it.close()
            }
            counter.forget(id)
        }
        _tabs.update { list -> list.map { if (it.id in victims) it.copy(live = false) else it } }
    }

    private fun evictOne() {
        val active = _activeId.value
        val victim = _tabs.value.lastOrNull { it.id != active && it.live } ?: return
        live.remove(victim.id)?.let {
            it.setActive(false)
            it.close()
        }
        counter.forget(victim.id)
        _tabs.update { list -> list.map { if (it.id == victim.id) it.copy(live = false) else it } }
    }

    private fun attach(tabId: String, session: GeckoSession) {
        session.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onLoadRequest(
                session: GeckoSession,
                request: GeckoSession.NavigationDelegate.LoadRequest,
            ): GeckoResult<AllowOrDeny> = NavigationPolicy.decide(request.uri, request.hasUserGesture)

            override fun onLocationChange(
                session: GeckoSession,
                url: String?,
                perms: MutableList<GeckoSession.PermissionDelegate.ContentPermission>,
                hasUserGesture: Boolean,
            ) {
                update(tabId) { it.copy(url = url.orEmpty()) }
            }

            override fun onCanGoBack(session: GeckoSession, canGoBack: Boolean) {
                update(tabId) { it.copy(canGoBack = canGoBack) }
            }

            override fun onCanGoForward(session: GeckoSession, canGoForward: Boolean) {
                update(tabId) { it.copy(canGoForward = canGoForward) }
            }

            override fun onNewSession(session: GeckoSession, uri: String): GeckoResult<GeckoSession>? {
                newTab(uri)
                return null
            }
        }

        session.progressDelegate = object : GeckoSession.ProgressDelegate {
            override fun onPageStart(session: GeckoSession, url: String) {
                counter.onPageStart(tabId)
                update(tabId) { it.copy(progress = 0) }
            }

            override fun onProgressChange(session: GeckoSession, progress: Int) {
                update(tabId) { it.copy(progress = progress) }
            }

            override fun onPageStop(session: GeckoSession, success: Boolean) = Unit
        }

        session.scrollDelegate = object : GeckoSession.ScrollDelegate {
            override fun onScrollChanged(session: GeckoSession, scrollX: Int, scrollY: Int) {
                update(tabId) { if (it.scrollY != scrollY) it.copy(scrollY = scrollY) else it }
            }
        }

        session.contentDelegate = object : GeckoSession.ContentDelegate {
            override fun onTitleChange(session: GeckoSession, title: String?) {
                update(tabId) { it.copy(title = title.orEmpty()) }
            }

            override fun onExternalResponse(session: GeckoSession, response: org.mozilla.geckoview.WebResponse) {
                downloads.handle(response.uri.orEmpty(), response)
            }

            override fun onCrash(session: GeckoSession) {
                update(tabId) { it.copy(live = false) }
            }
        }

        session.permissionDelegate = object : GeckoSession.PermissionDelegate {
            override fun onContentPermissionRequest(
                session: GeckoSession,
                perm: GeckoSession.PermissionDelegate.ContentPermission,
            ): GeckoResult<Int>? {
                val allow = GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW
                val deny = GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY
                return when (perm.permission) {
                    GeckoSession.PermissionDelegate.PERMISSION_DESKTOP_NOTIFICATION ->
                        GeckoResult.fromValue(if (notificationsAllowed()) allow else deny)

                    GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_AUDIBLE,
                    GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_INAUDIBLE,
                    GeckoSession.PermissionDelegate.PERMISSION_GEOLOCATION,
                    -> GeckoResult.fromValue(deny)

                    else -> null
                }
            }
        }

        ublock?.let { counter.attach(tabId, session, it) }
    }

    private fun update(tabId: String, block: (Tab) -> Tab) {
        _tabs.update { list -> list.map { if (it.id == tabId) block(it) else it } }
    }

    fun normalize(input: String): String {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return "about:blank"
        if (trimmed.contains("://") || trimmed.startsWith("about:")) return trimmed
        if (trimmed.contains(" ") || !trimmed.contains(".")) {
            return settings.searchEngine.value.urlFor(trimmed)
        }
        return "https://$trimmed"
    }

    companion object {
        private const val TAG = "Wedjat"
        const val MAX_TABS = 20
    }
}
