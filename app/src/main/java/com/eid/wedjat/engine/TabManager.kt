package com.eid.wedjat.engine

import android.content.Context
import android.util.Log
import com.eid.wedjat.core.SettingsStore
import com.eid.wedjat.library.BurnBook
import com.eid.wedjat.library.BurnTabs
import com.eid.wedjat.library.HistoryItem
import com.eid.wedjat.library.HistoryStore
import com.eid.wedjat.library.SmartBack
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.ScreenLength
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
    val pinned: Boolean = false,
    val groupId: String? = null,
    /** A burn tab: its own jar, emptied when the tab closes. */
    val burn: Boolean = false,
)

data class TabGroup(
    val id: String,
    val name: String,
    val colorIndex: Int = 0,
)

/**
 * Where the tab list and the groups live between two launches.
 * [None] keeps everything in memory; the app passes a SharedPreferences-backed
 * implementation (see [PrefsTabPersistence]).
 */
interface TabPersistence {
    fun read(): String?
    fun write(json: String)

    object None : TabPersistence {
        override fun read(): String? = null
        override fun write(json: String) = Unit
    }
}

/**
 * Tabs are cheap and unlimited; GeckoView sessions are not. The tab list can grow
 * without a cap, but at most [MAX_LIVE_SESSIONS] sessions stay open. The least
 * recently used background session is closed first and its place (url, title,
 * scroll offset, group, pin) is kept, so selecting the tab again reloads it where
 * it was.
 */
class TabManager(
    private val appContext: android.content.Context,
    private val sessions: SessionFactory,
    private val storage: org.mozilla.geckoview.StorageController,
    private val counter: AdBlockCounter,
    private val settings: SettingsStore,
    private val downloads: DownloadManager,
    private val notificationsAllowed: () -> Boolean,
    private val privacy: PrivacySettings,
    private val history: HistoryStore,
    private val persistence: TabPersistence = TabPersistence.None,
    private val burnBook: BurnBook = BurnBook.None,
) {

    /** Set by the container: lets the vault see each new session's form fields. */
    var onSessionReady: ((String, GeckoSession) -> Unit)? = null

    /** Told when a page crashed or a tab had to be replaced. */
    var onNotice: ((String) -> Unit)? = null

    /** Called when the last tab is closed, so the app can open a fresh one. */
    var onNoTabs: (() -> Unit)? = null

    private val seq = AtomicLong(1)
    private val live = mutableMapOf<String, GeckoSession>()
    private val lastUsed = mutableMapOf<String, Long>()
    private val touch = AtomicLong(1)
    private var ublock: WebExtension? = null
    private var restored = false

    private val _tabs = MutableStateFlow<List<Tab>>(emptyList())
    val tabs: StateFlow<List<Tab>> = _tabs.asStateFlow()

    private val _activeId = MutableStateFlow<String?>(null)
    val activeId: StateFlow<String?> = _activeId.asStateFlow()

    private val _groups = MutableStateFlow<List<TabGroup>>(emptyList())
    val groups: StateFlow<List<TabGroup>> = _groups.asStateFlow()

    private val _recentHistory = MutableStateFlow<List<HistoryItem>>(emptyList())

    /** The head of the history, newest first, for the tab sheet. */
    val recentHistory: StateFlow<List<HistoryItem>> = _recentHistory.asStateFlow()

    private val _lastClosed = MutableStateFlow<Tab?>(null)
    val lastClosed: StateFlow<Tab?> = _lastClosed.asStateFlow()

    private val _closedCount = MutableStateFlow(0)
    val closedCount: StateFlow<Int> = _closedCount.asStateFlow()

    private val closedStack = ArrayDeque<Tab>()

    /**
     * Each tab's back-forward list, as GeckoView reports it. The smart back button reads
     * the active tab's list to find the last page on the same site.
     */
    private val sessionHistory = mutableMapOf<String, List<SmartBack.Entry>>()
    private val sessionIndex = mutableMapOf<String, Int>()

    fun onExtensionReady(extension: WebExtension) {
        ublock = extension
        live.forEach { (id, session) -> counter.attach(id, session, extension) }
    }

    fun session(tabId: String): GeckoSession? = live[tabId]

    /** Pinned tabs first, then the order they were opened in. */
    private fun sorted(list: List<Tab>): List<Tab> =
        list.sortedWith(compareByDescending<Tab> { it.pinned }.thenBy { it.id })

    /* ------------------------------- tabs ------------------------------- */

    fun newTab(
        url: String? = null,
        relaxed: Boolean = false,
        background: Boolean = false,
        groupId: String? = null,
        privateMode: Boolean = false,
        burn: Boolean = false,
    ): String {
        val id = "tab-" + seq.getAndIncrement()
        _tabs.update { it + Tab(id = id, url = url.orEmpty(), groupId = groupId, burn = burn) }
        ensureRoom(keep = if (background) _activeId.value else id)
        val session = openSession(id, url, relaxed, privateMode, burn)
        if (session == null) {
            _tabs.update { list -> list.map { if (it.id == id) it.copy(live = false) else it } }
        }
        if (background) {
            save()
        } else {
            select(id)
        }
        Log.i(TAG, "new tab $id background=$background (tabs=${_tabs.value.size} live=${live.size})")
        return id
    }

    /** Opens [url] in a new tab without leaving the current one (link long-press, menus). */
    fun openInBackground(url: String): String = newTab(url = url, background = true)

    fun select(tabId: String) {
        val tab = _tabs.value.firstOrNull { it.id == tabId } ?: return
        _activeId.value = tabId
        lastUsed[tabId] = touch.getAndIncrement()
        if (tabId !in live) {
            val session = openSession(tabId, tab.url.ifBlank { null }, relaxed = false, burn = tab.burn)
            if (session != null) {
                restoreScroll(tabId, tab.scrollY)
                _tabs.update { list -> list.map { if (it.id == tabId) it.copy(live = true) else it } }
            }
        }
        live.forEach { (id, session) -> session.setActive(id == tabId) }
        live[tabId]?.setFocused(true)
        ensureRoom(keep = tabId)
        save()
    }

    fun close(tabId: String) {
        val tab = _tabs.value.firstOrNull { it.id == tabId } ?: return
        if (tab.burn) wipeBurn(tabId)
        rememberClosed(tab)
        dropSession(tabId)
        _tabs.update { list -> list.filterNot { it.id == tabId } }
        if (_activeId.value == tabId) {
            val next = sorted(_tabs.value).firstOrNull { !it.pinned } ?: sorted(_tabs.value).firstOrNull()
            if (next != null) {
                select(next.id)
            } else {
                _activeId.value = null
            }
        }
        if (_tabs.value.isEmpty()) onNoTabs?.invoke()
        save()
    }

    fun closeGroup(groupId: String) {
        _tabs.value.filter { it.groupId == groupId }.forEach { rememberClosed(it) }
        _tabs.value.filter { it.groupId == groupId }.forEach { dropSession(it.id) }
        _tabs.update { list -> list.filterNot { it.groupId == groupId } }
        _groups.update { list -> list.filterNot { it.id == groupId } }
        if (_tabs.value.none { it.id == _activeId.value }) {
            _activeId.value = sorted(_tabs.value).firstOrNull()?.id
            _activeId.value?.let { select(it) }
        }
        save()
    }

    /** Reopens the last closed tab (or group of them) with url, scroll, group and pin. */
    fun reopenClosed() {
        val tab = closedStack.removeLastOrNull() ?: return
        _closedCount.value = closedStack.size
        _lastClosed.value = closedStack.lastOrNull()
        val group = tab.groupId?.takeIf { id -> _groups.value.any { it.id == id } }
        val id = newTab(url = tab.url.ifBlank { null }, groupId = group)
        _tabs.update { list ->
            list.map {
                if (it.id == id) it.copy(title = tab.title, scrollY = tab.scrollY, pinned = tab.pinned) else it
            }
        }
        restoreScroll(id, tab.scrollY)
        save()
    }

    fun togglePin(tabId: String) {
        var pinned = false
        _tabs.update { list ->
            list.map {
                if (it.id == tabId) it.copy(pinned = !it.pinned).also { t -> pinned = t.pinned } else it
            }
        }
        _tabs.update { sorted(it) }
        save()
        Log.i(TAG, "tab $tabId pinned=$pinned")
    }

    fun isPinned(tabId: String): Boolean = _tabs.value.firstOrNull { it.id == tabId }?.pinned == true

    /* ------------------------------ groups ------------------------------ */

    fun createGroup(name: String): String {
        val id = "group-" + seq.getAndIncrement()
        _groups.update { it + TabGroup(id = id, name = name.ifBlank { "مجموعة" }, colorIndex = it.size % GROUP_COLORS) }
        save()
        return id
    }

    fun renameGroup(groupId: String, name: String) {
        _groups.update { list -> list.map { if (it.id == groupId) it.copy(name = name) else it } }
        save()
    }

    fun assignGroup(tabId: String, groupId: String?) {
        _tabs.update { list ->
            list.map { if (it.id == tabId) it.copy(groupId = groupId) else it }
        }
        save()
    }

    /** Creates a group from the current tab and everything else that is open. */
    fun groupAllOpenTabs(name: String): String {
        val id = createGroup(name)
        _tabs.update { list -> list.map { it.copy(groupId = id) } }
        save()
        return id
    }

    fun tabsInGroup(groupId: String): List<Tab> = _tabs.value.filter { it.groupId == groupId }

    /* ------------------------------ history ------------------------------ */

    /**
     * Records a visit. The history itself lives in [HistoryStore] (SQLite, thousands
     * of rows); this keeps the head of it in memory so the tab sheet paints without
     * a database read of its own.
     */
    fun recordHistory(url: String, title: String) {
        if (history.record(url, title) == null) return
        refreshHistory()
    }

    /** Called after anything else changes the stored history, so the sheet's head matches it. */
    fun reloadHistory() = refreshHistory()

    private fun refreshHistory() {
        _recentHistory.value = history.recent(RECENT_HISTORY)
    }

    fun clearHistory() {
        history.clear()
        refreshHistory()
    }

    /* ------------------------------- links ------------------------------- */

    /** Every open http(s) link, in tab order (used by "copy all links"). */
    fun openUrls(): List<String> =
        sorted(_tabs.value).map { it.url }.filter { it.startsWith("http") }.distinct()

    fun groupUrls(groupId: String): List<String> =
        tabsInGroup(groupId).map { it.url }.filter { it.startsWith("http") }.distinct()

    fun groupName(groupId: String): String =
        _groups.value.firstOrNull { it.id == groupId }?.name.orEmpty()

    /* ---------------------------- navigation ---------------------------- */

    fun navigate(tabId: String, input: String) {
        val url = normalize(input)
        val before = _tabs.value.firstOrNull { it.id == tabId }?.url
        val session = live[tabId]
        if (session != null && sessions.crossesContainer(before, url)) {
            // Containers on: another site is another cookie jar, so the tab gets a
            // session in that site's own jar instead of carrying the old one along.
            // Navigating is not closing: the old site keeps its login.
            dropSession(tabId, clearCookies = false)
            openSession(tabId, url, relaxed = false)
            update(tabId) { it.copy(url = url) }
            return
        }
        session?.loadUri(url)
        update(tabId) { it.copy(url = url) }
    }

    /** Opens the current site again with tracking protection off for this tab only. */
    fun relaxCurrentSite() {
        val current = _tabs.value.firstOrNull { it.id == _activeId.value } ?: return
        newTab(current.url.ifBlank { null }, relaxed = true)
    }

    fun goBack(tabId: String) = live[tabId]?.goBack() ?: Unit
    fun goForward(tabId: String) = live[tabId]?.goForward() ?: Unit
    fun reload(tabId: String) = live[tabId]?.reload() ?: Unit

    /**
     * Back, with the smart button's rule: jump to the nearest earlier page on the same
     * site when there is one, otherwise take a single step.
     */
    fun smartBack(tabId: String, smart: Boolean = true): Boolean {
        val session = live[tabId] ?: return false
        val current = sessionIndex[tabId] ?: -1
        if (smart && current >= 0) {
            val target = SmartBack.target(sessionHistory[tabId].orEmpty(), current)
            if (target != null) {
                val jumped = runCatching { session.gotoHistoryIndex(target) }.isSuccess
                if (jumped) return true
            }
        }
        return runCatching { session.goBack(); true }.getOrDefault(false)
    }

    /** The page the smart back button would land on, or null when it would step once. */
    fun smartBackTarget(tabId: String): Int? =
        SmartBack.target(sessionHistory[tabId].orEmpty(), sessionIndex[tabId] ?: -1)

    /** The tab's back-forward list, as last reported by GeckoView. */
    fun historyFor(tabId: String): List<SmartBack.Entry> = sessionHistory[tabId].orEmpty()

    /* ------------------------------ burn tabs ------------------------------ */

    /**
     * Empties a burn tab's jar and strikes it off the leftover list. GeckoView clears a
     * jar by its context id, so this works whether the tab's session is still open or
     * was dropped when the tab went to the background.
     */
    private fun wipeBurn(tabId: String) {
        val contextId = BurnTabs.contextId(tabId)
        runCatching { storage.clearDataForSessionContext(contextId) }
            .onFailure { Log.w(TAG, "could not empty the burn jar for $tabId", it) }
        burnBook.forget(contextId)
        Log.i(TAG, "burn tab $tabId wiped")
    }

    /**
     * Turns burn mode on or off for a tab. The tab's session is reopened under the other
     * jar, so what the page had in storage does not follow it across.
     */
    fun setBurn(tabId: String, burn: Boolean) {
        val tab = _tabs.value.firstOrNull { it.id == tabId } ?: return
        if (tab.burn == burn) return
        if (!burn) wipeBurn(tabId)
        dropSession(tabId, clearCookies = false)
        update(tabId) { it.copy(burn = burn, live = false) }
        // The session is opened again when the tab is next selected: a background tab
        // should not keep a jar alive just because its mode changed.
        if (_activeId.value == tabId) select(tabId)
        save()
    }

    /** Empties one site's jar: its cookies, storage, cache and permissions. */
    fun clearSiteData(host: String) {
        if (host.isBlank()) return
        runCatching {
            storage.clearDataFromHost(
                host,
                org.mozilla.geckoview.StorageController.ClearFlags.COOKIES or
                    org.mozilla.geckoview.StorageController.ClearFlags.DOM_STORAGES or
                    org.mozilla.geckoview.StorageController.ClearFlags.AUTH_SESSIONS or
                    org.mozilla.geckoview.StorageController.ClearFlags.NETWORK_CACHE,
            )
        }.onFailure { Log.w(TAG, "could not clear the jar for $host", it) }
    }

    /**
     * Empties burn jars left behind by a crash or a kill: a jar on the list was never
     * emptied, so a throwaway session is opened on its context, cleared and closed.
     */
    fun sweepBurnLeftovers() {
        val pending = burnBook.pending()
        if (pending.isEmpty()) return
        pending.forEach { contextId ->
            val tabId = BurnTabs.tabIdOf(contextId) ?: return@forEach
            if (live.containsKey(tabId)) return@forEach
            runCatching {
                storage.clearDataForSessionContext(contextId)
                burnBook.forget(contextId)
                Log.i(TAG, "swept a leftover burn jar ($contextId)")
            }.onFailure { Log.w(TAG, "could not sweep $contextId", it) }
        }
    }

    /* ------------------------------ memory ------------------------------ */

    /** onTrimMemory: every background session goes, the active one stays. */
    fun trimBackgroundSessions() {
        val active = _activeId.value
        val victims = live.keys.filter { it != active }
        if (victims.isEmpty()) return
        victims.forEach { dropSession(it, clearCookies = false) }
        _tabs.update { list -> list.map { if (it.id in victims) it.copy(live = false) else it } }
        save()
        Log.i(TAG, "trim: closed ${victims.size} background sessions (live=${live.size})")
    }

    /** Keeps at most [MAX_LIVE_SESSIONS] sessions open, never closing [keep]. */
    private fun ensureRoom(keep: String?) {
        while (live.size >= MAX_LIVE_SESSIONS) {
            val victim = live.keys
                .filter { it != keep }
                .minByOrNull { lastUsed[it] ?: 0L } ?: return
            dropSession(victim, clearCookies = false)
            _tabs.update { list -> list.map { if (it.id == victim) it.copy(live = false) else it } }
            Log.i(TAG, "evicted $victim (live=${live.size})")
        }
    }

    /* ---------------------------- persistence ---------------------------- */

    /**
     * Rebuilds the tab list, the groups and the history from the last session.
     * Sessions are opened lazily, so a restored tab costs nothing until it is selected.
     * Returns false when there was nothing to restore.
     */
    fun restore(): Boolean {
        if (restored) return _tabs.value.isNotEmpty()
        restored = true
        val raw = persistence.read() ?: return false
        return runCatching {
            val root = JSONObject(raw)
            val groupsJson = root.optJSONArray("groups") ?: JSONArray()
            val groups = (0 until groupsJson.length()).mapNotNull { i ->
                val g = groupsJson.optJSONObject(i) ?: return@mapNotNull null
                TabGroup(
                    id = g.optString("id"),
                    name = g.optString("name"),
                    colorIndex = g.optInt("color", 0),
                )
            }.filter { it.id.isNotBlank() }
            val tabsJson = root.optJSONArray("tabs") ?: JSONArray()
            val tabs = (0 until tabsJson.length()).mapNotNull { i ->
                val t = tabsJson.optJSONObject(i) ?: return@mapNotNull null
                val id = t.optString("id")
                if (id.isBlank()) return@mapNotNull null
                Tab(
                    id = id,
                    url = t.optString("url"),
                    title = t.optString("title"),
                    scrollY = t.optInt("scroll", 0),
                    pinned = t.optBoolean("pinned", false),
                    groupId = t.optString("group").takeIf { it.isNotBlank() && groups.any { g -> g.id == it } },
                    live = false,
                )
            }
            // Up to 0.4.0 the session file carried the last 500 visits. They move into
            // the library once; after that the session file stops carrying history.
            val legacyHistory = (root.optJSONArray("history") ?: JSONArray()).let { array ->
                (0 until array.length()).mapNotNull { i ->
                    val h = array.optJSONObject(i) ?: return@mapNotNull null
                    HistoryItem(
                        url = h.optString("url"),
                        title = h.optString("title"),
                        visitedAt = h.optLong("at", 0L),
                    )
                }
            }
            if (legacyHistory.isNotEmpty() && history.count() == 0) {
                val moved = history.import(legacyHistory)
                Log.i(TAG, "moved $moved of ${legacyHistory.size} session history entries into the library")
            }
            refreshHistory()
            if (tabs.isEmpty()) return false
            _groups.value = groups
            _tabs.value = sorted(tabs)
            val maxSeq = tabs.mapNotNull { it.id.removePrefix("tab-").toLongOrNull() }.maxOrNull() ?: 0L
            val maxGroupSeq = groups.mapNotNull { it.id.removePrefix("group-").toLongOrNull() }.maxOrNull() ?: 0L
            seq.set(maxOf(maxSeq, maxGroupSeq, 1L) + 1)
            val wanted = root.optString("active").takeIf { id -> tabs.any { it.id == id } }
                ?: sorted(tabs).firstOrNull()?.id
            wanted?.let { select(it) }
            Log.i(TAG, "restored ${tabs.size} tabs and ${groups.size} groups")
            true
        }.getOrElse {
            Log.e(TAG, "restore failed", it)
            false
        }
    }

    fun save() {
        if (!restored && _tabs.value.isEmpty()) return
        runCatching {
            val root = JSONObject()
            root.put("active", _activeId.value.orEmpty())
            root.put("tabs", JSONArray().apply {
                // A burn tab must not come back after a restart: its jar is emptied
                // on close, and a restart is a close.
                sorted(_tabs.value).filterNot { it.burn }.forEach { tab ->
                    put(JSONObject().apply {
                        put("id", tab.id)
                        put("url", tab.url)
                        put("title", tab.title)
                        put("scroll", tab.scrollY)
                        put("pinned", tab.pinned)
                        put("group", tab.groupId.orEmpty())
                    })
                }
            })
            root.put("groups", JSONArray().apply {
                _groups.value.forEach { g ->
                    put(JSONObject().apply {
                        put("id", g.id)
                        put("name", g.name)
                        put("color", g.colorIndex)
                    })
                }
            })
            persistence.write(root.toString())
        }.onFailure { Log.e(TAG, "save failed", it) }
    }

    /* ------------------------------ internals ------------------------------ */

    private fun openSession(
        tabId: String,
        url: String?,
        relaxed: Boolean,
        privateMode: Boolean = false,
        burn: Boolean = false,
    ): GeckoSession? {
        return runCatching {
            val contextId = when {
                // A burn tab gets a jar of its own, so emptying it cannot touch
                // anything else the user is signed in to.
                burn -> BurnTabs.contextId(tabId)
                // One context id for every ordinary tab: logins and cookies are the
                // browser's, not each tab's. Private tabs keep their own jar.
                privateMode -> tabId
                else -> sessions.containerFor(url)
            }
            if (burn) burnBook.remember(contextId)
            val session = sessions.create(
                contextId = contextId,
                allowJavascript = !settings.blockScripts.value,
                trackingProtection = !relaxed,
                privateMode = privateMode,
            )
            live[tabId] = session
            lastUsed[tabId] = touch.getAndIncrement()
            attach(tabId, session)
            if (!url.isNullOrBlank()) session.loadUri(url)
            session
        }.onFailure { Log.e(TAG, "could not open session for $tabId", it) }.getOrNull()
    }

    /**
     * Ends a session. [clearCookies] is only true when the user actually closes a
     * tab: trimming memory, evicting a background tab or a crash must not sign
     * anyone out.
     */
    private fun dropSession(tabId: String, clearCookies: Boolean = true) {
        live.remove(tabId)?.let {
            it.setActive(false)
            it.close()
        }
        if (clearCookies && settings.clearOnClose.value) {
            // One cookie jar for the browser means "clear on close" can only mean the
            // site you were on: drop that host's cookies, not the whole jar.
            val host = PrivacySettings.normalizeHost(_tabs.value.firstOrNull { it.id == tabId }?.url)
            if (host != null) {
                runCatching {
                    storage.clearDataFromHost(
                        host,
                        org.mozilla.geckoview.StorageController.ClearFlags.COOKIES,
                    )
                }
            }
        }
        sessionHistory.remove(tabId)
        sessionIndex.remove(tabId)
        counter.forget(tabId)
    }

    private fun rememberClosed(tab: Tab) {
        // A burn tab's data is gone the moment it closes; reopening it would hand back
        // an empty shell, so it is not offered.
        if (tab.burn) return
        closedStack.addLast(tab)
        while (closedStack.size > MAX_CLOSED) closedStack.removeFirst()
        _lastClosed.value = tab
        _closedCount.value = closedStack.size
    }

    private fun restoreScroll(tabId: String, scrollY: Int) {
        if (scrollY <= 0) return
        runCatching {
            live[tabId]?.panZoomController
                ?.scrollTo(ScreenLength.zero(), ScreenLength.fromPixels(scrollY.toDouble()))
        }
    }

    private fun attach(tabId: String, session: GeckoSession) {
        session.historyDelegate = object : GeckoSession.HistoryDelegate {
            override fun onHistoryStateChange(
                session: GeckoSession,
                historyList: GeckoSession.HistoryDelegate.HistoryList,
            ) {
                sessionHistory[tabId] = historyList.mapIndexed { index, item ->
                    SmartBack.Entry(index, item.uri.orEmpty())
                }
                sessionIndex[tabId] = historyList.currentIndex
            }
        }

        session.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onLoadRequest(
                session: GeckoSession,
                request: GeckoSession.NavigationDelegate.LoadRequest,
            ): GeckoResult<AllowOrDeny> = NavigationPolicy.decide(request)

            override fun onLocationChange(
                session: GeckoSession,
                url: String?,
                perms: MutableList<GeckoSession.PermissionDelegate.ContentPermission>,
                hasUserGesture: Boolean,
            ) {
                update(tabId) { it.copy(url = url.orEmpty()) }
                if (tabId == _activeId.value) {
                    SecurityWatch.checkAddress(url, ExtrasSettings.get(appContext).current.warnFakeSites)
                }
                if (tabId == _activeId.value) {
                    val tab = _tabs.value.firstOrNull { it.id == tabId }
                    if (tab != null) recordHistory(url.orEmpty(), tab.title)
                }
                save()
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
                update(tabId) { it.copy(progress = progress.coerceIn(0, 100)) }
            }

            override fun onSecurityChange(
                session: GeckoSession,
                info: GeckoSession.ProgressDelegate.SecurityInformation,
            ) {
                if (tabId == _activeId.value) {
                    SecurityWatch.checkCertificate(
                        _tabs.value.firstOrNull { it.id == tabId }?.url,
                        info,
                        ExtrasSettings.get(appContext).current.warnWeakCert,
                    )
                }
            }

            override fun onPageStop(session: GeckoSession, success: Boolean) {
                update(tabId) { it.copy(progress = 100) }
                _tabs.value.firstOrNull { it.id == tabId }?.let { restoreScroll(tabId, it.scrollY) }
            }
        }

        session.scrollDelegate = object : GeckoSession.ScrollDelegate {
            override fun onScrollChanged(session: GeckoSession, scrollX: Int, scrollY: Int) {
                update(tabId) { if (it.scrollY != scrollY) it.copy(scrollY = scrollY) else it }
            }
        }

        session.contentDelegate = object : GeckoSession.ContentDelegate {
            override fun onTitleChange(session: GeckoSession, title: String?) {
                update(tabId) { it.copy(title = title.orEmpty()) }
                if (tabId == _activeId.value) {
                    val tab = _tabs.value.firstOrNull { it.id == tabId }
                    if (tab != null) recordHistory(tab.url, title.orEmpty())
                }
                save()
            }

            override fun onExternalResponse(session: GeckoSession, response: org.mozilla.geckoview.WebResponse) {
                // The page that asked for the file is the referer a host will check
                // when the download is resumed later; the response itself never
                // carries one.
                val pageUrl = _tabs.value.firstOrNull { it.id == tabId }?.url
                downloads.handle(response.uri.orEmpty(), response, pageUrl)
            }

            /** Long-press on a link: offer it in a background tab instead of losing the page. */
            override fun onContextMenu(
                session: GeckoSession,
                screenX: Int,
                screenY: Int,
                element: GeckoSession.ContentDelegate.ContextElement,
            ) {
                val link = element.linkUri
                if (!link.isNullOrBlank() && (link.startsWith("http://") || link.startsWith("https://"))) {
                    openInBackground(link)
                }
            }

            override fun onCrash(session: GeckoSession) {
                val url = _tabs.value.firstOrNull { it.id == tabId }?.url
                update(tabId) { it.copy(live = false) }
                dropSession(tabId, clearCookies = false)
                onNotice?.invoke("الصفحة وقعت — بعيد تحميلها")
                if (tabId == _activeId.value) {
                    select(tabId)
                    if (!url.isNullOrBlank()) live[tabId]?.loadUri(url)
                }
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
                        GeckoResult.fromValue(
                            if (!privacy.denySiteNotifications.value && notificationsAllowed()) allow else deny,
                        )

                    GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_AUDIBLE,
                    GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_INAUDIBLE,
                    GeckoSession.PermissionDelegate.PERMISSION_GEOLOCATION,
                    -> GeckoResult.fromValue(deny)

                    else -> null
                }
            }
        }

        ublock?.let { counter.attach(tabId, session, it) }
        onSessionReady?.invoke(tabId, session)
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

        /** Every ordinary tab shares this context id, so cookies and logins are shared. */
        const val SHARED_CONTEXT = "wedjat-shared"

        /** Sessions kept open at once. The tab list itself has no cap. */
        const val MAX_LIVE_SESSIONS = 4
        const val MAX_CLOSED = 25

        /** How much of the history the tab sheet keeps in memory. */
        const val RECENT_HISTORY = 300
        private const val GROUP_COLORS = 6
    }
}

/**
 * SharedPreferences-backed [TabPersistence]: one JSON blob for the tab list
 * and the groups. Small enough that a synchronous write is fine.
 */
class PrefsTabPersistence(context: Context) : TabPersistence {

    private val prefs = context.applicationContext
        .getSharedPreferences("wedjat_tabs", Context.MODE_PRIVATE)

    override fun read(): String? = prefs.getString(KEY, null)

    override fun write(json: String) {
        prefs.edit().putString(KEY, json).apply()
    }

    private companion object {
        const val KEY = "session"
    }
}
