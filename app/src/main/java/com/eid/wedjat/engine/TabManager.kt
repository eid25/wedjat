package com.eid.wedjat.engine

import android.util.Log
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
    val blocked: Int = 0,
    /** false when the GeckoSession was released to free memory; url/title survive. */
    val live: Boolean = true,
    val scrollY: Int = 0,
)

/**
 * Sessions are owned here (application scope), not by the Activity, so a tab
 * keeps running when the UI is recreated.
 */
class TabManager(
    private val sessions: SessionFactory,
    private val counter: AdBlockCounter,
) {

    private val seq = AtomicLong(1)
    private val live = mutableMapOf<String, GeckoSession>()
    private var ublock: WebExtension? = null

    private val _tabs = MutableStateFlow<List<Tab>>(emptyList())
    val tabs: StateFlow<List<Tab>> = _tabs.asStateFlow()

    private val _activeId = MutableStateFlow<String?>(null)
    val activeId: StateFlow<String?> = _activeId.asStateFlow()

    fun onExtensionReady(extension: WebExtension) {
        ublock = extension
        live.forEach { (id, session) -> counter.attach(id, session, extension) }
    }

    fun session(tabId: String): GeckoSession? = live[tabId]

    fun newTab(url: String? = null): String {
        if (_tabs.value.size >= MAX_TABS) evictOne()
        val id = "tab-" + seq.getAndIncrement()
        val session = sessions.create()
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
            val session = sessions.create()
            live[tabId] = session
            attach(tabId, session)
            _tabs.update { list -> list.map { if (it.id == tabId) it.copy(live = true) else it } }
            if (tab.url.isNotBlank()) session.loadUri(tab.url)
            Log.i(TAG, "tab $tabId revived (live=${live.size})")
        }
        live.forEach { (id, session) -> session.setActive(id == tabId) }
        live[tabId]?.setFocused(true)
    }

    fun close(tabId: String) {
        live.remove(tabId)?.let {
            it.setActive(false)
            it.close()
        }
        counter.forget(tabId)
        _tabs.update { list -> list.filterNot { it.id == tabId } }
        if (_activeId.value == tabId) {
            _activeId.value = _tabs.value.lastOrNull()?.id
            _activeId.value?.let { select(it) }
        }
        Log.i(TAG, "closed tab $tabId (live=${live.size})")
    }

    fun navigate(tabId: String, input: String) {
        val url = normalize(input)
        live[tabId]?.loadUri(url)
        update(tabId) { it.copy(url = url) }
    }

    fun goBack(tabId: String) = live[tabId]?.goBack() ?: Unit
    fun goForward(tabId: String) = live[tabId]?.goForward() ?: Unit
    fun reload(tabId: String) = live[tabId]?.reload() ?: Unit

    /** Called on TRIM_MEMORY_RUNNING_LOW: drop every background session. */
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
        Log.i(TAG, "trimmed ${victims.size} background sessions (live=${live.size})")
    }

    fun shutdown() {
        live.values.forEach { runCatching { it.close() } }
        live.clear()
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
        Log.i(TAG, "evicted tab ${victim.id} to stay under $MAX_TABS")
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
                update(tabId) { it.copy(progress = 0, blocked = 0) }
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

            override fun onCrash(session: GeckoSession) {
                update(tabId) { it.copy(live = false) }
            }
        }

        ublock?.let { counter.attach(tabId, session, it) }
    }

    private fun update(tabId: String, block: (Tab) -> Tab) {
        _tabs.update { list -> list.map { if (it.id == tabId) block(it) else it } }
    }

    companion object {
        private const val TAG = "Wedjat"
        const val MAX_TABS = 6

        fun normalize(input: String): String {
            val trimmed = input.trim()
            if (trimmed.isEmpty()) return "about:blank"
            if (trimmed.contains("://") || trimmed.startsWith("about:")) return trimmed
            if (trimmed.contains(" ") || !trimmed.contains(".")) {
                return "https://duckduckgo.com/?q=" + java.net.URLEncoder.encode(trimmed, "UTF-8")
            }
            return "https://$trimmed"
        }
    }
}
