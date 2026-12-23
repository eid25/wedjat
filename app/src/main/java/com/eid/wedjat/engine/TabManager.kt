package com.eid.wedjat.engine

import android.content.Context
import android.util.Log
import com.eid.wedjat.core.SettingsStore
import com.eid.wedjat.library.HistoryItem
import com.eid.wedjat.library.HistoryStore
import com.eid.wedjat.library.HttpsOnlyPolicy
import com.eid.wedjat.library.PermissionDecision
import com.eid.wedjat.library.ProfileModel
import com.eid.wedjat.library.SitePermissionKind
import com.eid.wedjat.library.UrlCleaner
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

data class TabNavEntry(
    val url: String,
    val title: String,
    val visitedAt: Long = System.currentTimeMillis(),
)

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
    val privateMode: Boolean = false,
    val profileId: String = ProfileModel.DEFAULT_PROFILE_ID,
    val navHistory: List<TabNavEntry> = emptyList(),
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
    private val featurePrefs: FeaturePrefs? = null,
    private val sitePermissions: SitePermissionsStore? = null,
    private val pageNotes: PageNotesStore? = null,
) {

    /** Set by the container: lets the vault see each new session's form fields. */
    var onSessionReady: ((String, GeckoSession) -> Unit)? = null

    /** Asked before any page loads: true when the host looks like a fake. */
    var isLookalike: ((String) -> Boolean)? = null

    /** Told about a blocked lookalike, so the screen can offer "continue anyway". */
    var onLookalike: ((String, String) -> Unit)? = null

    /** Told when HTTPS-Only needs confirmation / per-site HTTP exception. */
    var onHttpsWarning: ((tabId: String, httpUrl: String, host: String) -> Unit)? = null

    /** Tracks HTTP hosts whose HTTPS upgrade already ran for a tab to avoid infinite loops. */
    private val httpsUpgradedHosts = mutableMapOf<String, MutableSet<String>>()

    /**
     * URLs each tab may open after the user saw the warning. Per tab, so approving
     * a page in one tab never opens it in another.
     */
    private val approved = mutableMapOf<String, MutableSet<String>>()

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

    private val _splitTabId = MutableStateFlow<String?>(null)
    val splitTabId: StateFlow<String?> = _splitTabId.asStateFlow()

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

    fun onExtensionReady(extension: WebExtension) {
        ublock = extension
        live.forEach { (id, session) -> counter.attach(id, session, extension) }
    }

    fun session(tabId: String): GeckoSession? = live[tabId]

    /** Pinned tabs first, then the order they were opened in. */
    private fun sorted(list: List<Tab>): List<Tab> = sortTabs(list)

    /* ------------------------------- tabs ------------------------------- */

    fun newTab(
        url: String? = null,
        relaxed: Boolean = false,
        background: Boolean = false,
        groupId: String? = null,
        privateMode: Boolean = false,
        profileId: String = featurePrefs?.current?.activeProfileId ?: ProfileModel.DEFAULT_PROFILE_ID,
    ): String {
        val id = "tab-" + seq.getAndIncrement()
        _tabs.update {
            it + Tab(
                id = id,
                url = url.orEmpty(),
                groupId = groupId,
                privateMode = privateMode,
                profileId = profileId,
            )
        }
        ensureRoom(keep = if (background) _activeId.value else id)
        val session = openSession(id, url, relaxed, privateMode, profileId)
        if (session == null) {
            _tabs.update { list -> list.map { if (it.id == id) it.copy(live = false) else it } }
        }
        if (background) {
            save()
        } else {
            select(id)
        }
        Log.i(TAG, "new tab $id background=$background private=$privateMode profile=$profileId (tabs=${_tabs.value.size} live=${live.size})")
        return id
    }

    /** Opens [url] in a new tab without leaving the current one (link long-press, menus). */
    fun openInBackground(url: String): String = newTab(url = url, background = true)

    fun select(tabId: String) {
        val tab = _tabs.value.firstOrNull { it.id == tabId } ?: return
        _activeId.value = tabId
        lastUsed[tabId] = touch.getAndIncrement()
        if (tabId !in live) {
            val session = openSession(
                tabId = tabId,
                url = tab.url.ifBlank { null },
                relaxed = false,
                privateMode = tab.privateMode,
                profileId = tab.profileId,
            )
            if (session != null) {
                restoreScroll(tabId, tab.scrollY)
                _tabs.update { list -> list.map { if (it.id == tabId) it.copy(live = true) else it } }
            }
        }
        if (_splitTabId.value == tabId) _splitTabId.value = null
        live.forEach { (id, session) -> session.setActive(id == tabId || id == _splitTabId.value) }
        live[tabId]?.setFocused(true)
        if (ExtrasSettings.get(appContext).current.freezeBackground) {
            suspendBackgroundTabs()
        } else {
            ensureRoom(keep = tabId)
        }
        save()
    }

    /** Switches to the previous (-1) or next (+1) tab in the active profile/mode list (#9). */
    fun selectAdjacentTab(delta: Int) {
        val active = _tabs.value.firstOrNull { it.id == _activeId.value } ?: return
        val siblings = sorted(_tabs.value).filter {
            it.privateMode == active.privateMode && it.profileId == active.profileId
        }
        if (siblings.size < 2) return
        val idx = siblings.indexOfFirst { it.id == active.id }
        if (idx < 0) return
        val nextIdx = (idx + delta + siblings.size) % siblings.size
        select(siblings[nextIdx].id)
    }

    /** Enables or disables split-screen with [tabId] beside the active tab (#8). */
    fun setSplitTab(tabId: String?) {
        if (tabId == null || tabId == _activeId.value) {
            _splitTabId.value = null
            live.forEach { (id, session) -> session.setActive(id == _activeId.value) }
            return
        }
        val tab = _tabs.value.firstOrNull { it.id == tabId } ?: return
        if (tabId !in live) {
            val session = openSession(
                tabId = tabId,
                url = tab.url.ifBlank { null },
                relaxed = false,
                privateMode = tab.privateMode,
                profileId = tab.profileId,
            )
            if (session != null) {
                restoreScroll(tabId, tab.scrollY)
                _tabs.update { list -> list.map { if (it.id == tabId) it.copy(live = true) else it } }
            }
        }
        _splitTabId.value = tabId
        live.forEach { (id, session) -> session.setActive(id == _activeId.value || id == tabId) }
    }

    /** Swaps primary and secondary split tabs (#8). */
    fun swapSplitTabs() {
        val primary = _activeId.value ?: return
        val secondary = _splitTabId.value ?: return
        _activeId.value = secondary
        _splitTabId.value = primary
        live.forEach { (id, session) -> session.setActive(id == primary || id == secondary) }
        live[secondary]?.setFocused(true)
    }

    /** Manually suspends an idle/background tab to save RAM and battery (#5). */
    fun suspendTab(tabId: String) {
        if (tabId == _activeId.value || tabId == _splitTabId.value) return
        if (tabId !in live) return
        dropSession(tabId)
        update(tabId) { it.copy(live = false) }
        save()
    }

    /** Suspends every background tab except the active tab and any active split tab (#5). */
    fun suspendBackgroundTabs() {
        val keep = setOfNotNull(_activeId.value, _splitTabId.value)
        val victims = live.keys.filter { it !in keep }
        if (victims.isEmpty()) return
        victims.forEach { dropSession(it) }
        _tabs.update { list -> list.map { if (it.id in victims) it.copy(live = false) else it } }
    }

    fun close(tabId: String) {
        val tab = _tabs.value.firstOrNull { it.id == tabId } ?: return
        if (!tab.privateMode) rememberClosed(tab)
        dropSession(tabId)
        httpsUpgradedHosts.remove(tabId)
        if (_splitTabId.value == tabId) _splitTabId.value = null
        _tabs.update { list -> list.filterNot { it.id == tabId } }
        // #35: Clear private session data ONLY when the last private tab closes.
        if (tab.privateMode && _tabs.value.none { it.privateMode }) {
            clearPrivateSessionData()
        }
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

    /** Closes all private tabs and wipes their private Gecko session context (#35). */
    fun closeAllPrivateTabs() {
        val privateTabs = _tabs.value.filter { it.privateMode }
        if (privateTabs.isEmpty()) return
        privateTabs.forEach {
            dropSession(it.id)
            httpsUpgradedHosts.remove(it.id)
            if (_splitTabId.value == it.id) _splitTabId.value = null
        }
        _tabs.update { list -> list.filterNot { it.privateMode } }
        clearPrivateSessionData()
        if (_tabs.value.none { it.id == _activeId.value }) {
            val next = sorted(_tabs.value).firstOrNull()
            if (next != null) select(next.id) else _activeId.value = null
        }
        if (_tabs.value.isEmpty()) onNoTabs?.invoke()
        save()
    }

    private fun clearPrivateSessionData() {
        runCatching {
            storage.clearDataForSessionContext(PRIVATE_CONTEXT)
        }.onFailure { Log.w(TAG, "could not clear private context", it) }
    }

    /** One-tap clear all cookies, site storage, permissions & notes for a specific host (#32). */
    fun clearSiteData(rawHost: String) {
        val host = UrlCleaner.domainOf("https://$rawHost") ?: rawHost.trim().lowercase()
        if (host.isBlank()) return
        runCatching {
            storage.clearDataFromHost(host, org.mozilla.geckoview.StorageController.ClearFlags.ALL)
        }.onFailure { Log.w(TAG, "clearDataFromHost failed for $host", it) }
        sitePermissions?.clearHost(host)
        pageNotes?.clearHost(host)
        featurePrefs?.removeHttpException(host)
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

    fun setGroupColor(groupId: String, colorIndex: Int) {
        val safeColor = ((colorIndex % GROUP_COLORS) + GROUP_COLORS) % GROUP_COLORS
        _groups.update { list -> list.map { if (it.id == groupId) it.copy(colorIndex = safeColor) else it } }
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
        val active = _tabs.value.firstOrNull { it.id == _activeId.value }
        if (active?.privateMode == true) return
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
        val rawUrl = normalize(input)
        val tab = _tabs.value.firstOrNull { it.id == tabId }
        val url = applyHttpsOnly(tabId, rawUrl) ?: return
        val before = tab?.url
        val profileId = tab?.profileId ?: ProfileModel.DEFAULT_PROFILE_ID
        val session = live[tabId]
        if (session != null && tab?.privateMode != true && sessions.crossesContainer(before, url, profileId)) {
            switchContainer(tabId, url)
            return
        }
        session?.loadUri(url)
        update(tabId) { it.copy(url = url) }
    }

    /** Adds [host] to HTTPS-Only exceptions and navigates to [httpUrl] (#37). */
    fun allowHttpAndNavigate(tabId: String, httpUrl: String, host: String) {
        featurePrefs?.allowHttpHost(host)
        httpsUpgradedHosts[tabId]?.remove(host)
        navigate(tabId, httpUrl)
    }

    private fun applyHttpsOnly(tabId: String, url: String): String? {
        val fp = featurePrefs?.current ?: return url
        val host = UrlCleaner.domainOf(url).orEmpty()
        val alreadyAttempted = httpsUpgradedHosts[tabId]?.contains(host) == true
        return when (val decision = HttpsOnlyPolicy.evaluate(url, fp.httpsOnly, fp.httpsExceptions, alreadyAttempted)) {
            HttpsOnlyPolicy.Action.Allow -> url
            is HttpsOnlyPolicy.Action.Upgrade -> {
                httpsUpgradedHosts.getOrPut(tabId) { mutableSetOf() } += decision.host
                decision.httpsUrl
            }
            is HttpsOnlyPolicy.Action.WarnHttp -> {
                onHttpsWarning?.invoke(tabId, decision.httpUrl, decision.host)
                null
            }
        }
    }

    /**
     * Opens [url] in the cookie jar of its own site.
     *
     * Links and redirects come through here too, not just the address bar: without
     * it the first click on another site kept using the old site's jar.
     * Navigating is not closing, so the old site keeps its login.
     */
    private fun switchContainer(tabId: String, url: String) {
        val tab = _tabs.value.firstOrNull { it.id == tabId }
        update(tabId) { it.copy(url = url) }
        dropSession(tabId)
        openSession(
            tabId = tabId,
            url = url,
            relaxed = false,
            privateMode = tab?.privateMode == true,
            profileId = tab?.profileId ?: ProfileModel.DEFAULT_PROFILE_ID,
        )
    }

    /** Loads a URL the user chose to open after the lookalike warning. */
    fun allowAndNavigate(tabId: String, url: String) {
        approved.getOrPut(tabId) { mutableSetOf() } += url
        navigate(tabId, url)
    }

    /**
     * "Clear cookies when the app closes", done for real.
     *
     * The old code cleared one host when a tab was closed, which is not what the
     * setting says and not what the user expects. On leaving the app this drops
     * cookies and site storage for every site.
     */
    fun clearOnCloseIfNeeded() {
        if (!settings.clearOnClose.value) return
        runCatching {
            storage.clearData(org.mozilla.geckoview.StorageController.ClearFlags.ALL)
        }.onFailure { Log.w(TAG, "could not clear storage on close", it) }
        approved.clear()
    }

    /** Clears network and image caches on full app exit when requested in ExtrasSettings. */
    fun clearCachesOnExit() {
        runCatching {
            storage.clearData(org.mozilla.geckoview.StorageController.ClearFlags.ALL_CACHES)
        }.onFailure { Log.w(TAG, "could not clear caches on exit", it) }
    }

    /** Opens the current site again with tracking protection off for this tab only. */
    fun relaxCurrentSite() {
        val current = _tabs.value.firstOrNull { it.id == _activeId.value } ?: return
        newTab(current.url.ifBlank { null }, relaxed = true)
    }

    fun goBack(tabId: String) = live[tabId]?.goBack() ?: Unit
    fun goForward(tabId: String) = live[tabId]?.goForward() ?: Unit
    fun reload(tabId: String) = live[tabId]?.reload() ?: Unit

    /* ------------------------------ memory ------------------------------ */

    /** onTrimMemory: every background session goes, the active one stays. */
    fun trimBackgroundSessions() {
        val active = _activeId.value
        val victims = live.keys.filter { it != active }
        if (victims.isEmpty()) return
        victims.forEach { dropSession(it) }
        _tabs.update { list -> list.map { if (it.id in victims) it.copy(live = false) else it } }
        save()
        Log.i(TAG, "trim: closed ${victims.size} background sessions (live=${live.size})")
    }

    /** Keeps at most [MAX_LIVE_SESSIONS] sessions open, never closing [keep]. */
    private fun ensureRoom(keep: String?) {
        val split = _splitTabId.value
        while (live.size >= MAX_LIVE_SESSIONS) {
            val victim = live.keys
                .filter { it != keep && it != split }
                .minByOrNull { lastUsed[it] ?: 0L } ?: return
            dropSession(victim)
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
                    privateMode = false,
                    profileId = t.optString("profile", ProfileModel.DEFAULT_PROFILE_ID)
                        .ifBlank { ProfileModel.DEFAULT_PROFILE_ID },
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
                sorted(_tabs.value).filterNot { it.privateMode }.forEach { tab ->
                    put(JSONObject().apply {
                        put("id", tab.id)
                        put("url", tab.url)
                        put("title", tab.title)
                        put("scroll", tab.scrollY)
                        put("pinned", tab.pinned)
                        put("group", tab.groupId.orEmpty())
                        put("profile", tab.profileId)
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
        profileId: String = ProfileModel.DEFAULT_PROFILE_ID,
    ): GeckoSession? {
        return runCatching {
            val session = sessions.create(
                // Ordinary tabs share their profile's context jar; private tabs share
                // one isolated private context cleared only when private mode closes.
                contextId = if (privateMode) PRIVATE_CONTEXT else sessions.containerFor(url, profileId),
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
     * Ends a session. Closing a single tab, trimming memory, evicting a background
     * tab or a crash must not sign anyone out: "clear on close" runs only when the
     * whole app closes via [clearOnCloseIfNeeded].
     */
    private fun dropSession(tabId: String) {
        live.remove(tabId)?.let {
            it.setActive(false)
            it.close()
        }
        counter.forget(tabId)
    }

    private fun rememberClosed(tab: Tab) {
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
        session.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onLoadRequest(
                session: GeckoSession,
                request: GeckoSession.NavigationDelegate.LoadRequest,
            ): GeckoResult<AllowOrDeny> {
                val target = request.uri
                val tab = _tabs.value.firstOrNull { it.id == tabId }
                val current = tab?.url.orEmpty()
                val profileId = tab?.profileId ?: ProfileModel.DEFAULT_PROFILE_ID
                // HTTPS-Only enforcement for sub-navigations & clicked HTTP links (#37).
                val fp = featurePrefs?.current
                if (fp != null && fp.httpsOnly && target.startsWith("http://", ignoreCase = true)) {
                    val host = UrlCleaner.domainOf(target).orEmpty()
                    val alreadyAttempted = httpsUpgradedHosts[tabId]?.contains(host) == true
                    when (val decision = HttpsOnlyPolicy.evaluate(target, true, fp.httpsExceptions, alreadyAttempted)) {
                        HttpsOnlyPolicy.Action.Allow -> Unit
                        is HttpsOnlyPolicy.Action.Upgrade -> {
                            httpsUpgradedHosts.getOrPut(tabId) { mutableSetOf() } += decision.host
                            session.loadUri(decision.httpsUrl)
                            return GeckoResult.deny()
                        }
                        is HttpsOnlyPolicy.Action.WarnHttp -> {
                            onHttpsWarning?.invoke(tabId, decision.httpUrl, decision.host)
                            return GeckoResult.deny()
                        }
                    }
                }
                // A link or a redirect to another site gets that site's own jar.
                if (target.isNotBlank() && tab?.privateMode != true && sessions.crossesContainer(current, target, profileId)) {
                    switchContainer(tabId, target)
                    return GeckoResult.deny()
                }
                // The warning has to cover links and redirects, not only typing.
                val fake = isLookalike?.invoke(target) == true
                if (fake && approved[tabId]?.remove(target) != true) {
                    onLookalike?.invoke(tabId, target)
                    return GeckoResult.deny()
                }
                return NavigationPolicy.decide(request)
            }

            override fun onLocationChange(
                session: GeckoSession,
                url: String?,
                perms: MutableList<GeckoSession.PermissionDelegate.ContentPermission>,
                hasUserGesture: Boolean,
            ) {
                val tabBefore = _tabs.value.firstOrNull { it.id == tabId }
                val previous = tabBefore?.url.orEmpty()
                val profileId = tabBefore?.profileId ?: ProfileModel.DEFAULT_PROFILE_ID
                if (!url.isNullOrBlank() && tabBefore?.privateMode != true && sessions.crossesContainer(previous, url, profileId)) {
                    // A redirect landed in the old jar; reopen the page in its own.
                    switchContainer(tabId, url)
                    return
                }
                val nextUrl = url.orEmpty()
                update(tabId) { tab ->
                    val updatedHistory = if (
                        (nextUrl.startsWith("http://") || nextUrl.startsWith("https://")) &&
                        tab.navHistory.lastOrNull()?.url != nextUrl
                    ) {
                        (tab.navHistory + TabNavEntry(nextUrl, tab.title.ifBlank { nextUrl })).takeLast(MAX_TAB_HISTORY)
                    } else {
                        tab.navHistory
                    }
                    tab.copy(url = nextUrl, navHistory = updatedHistory)
                }
                if (tabId == _activeId.value) {
                    SecurityWatch.checkAddress(url, ExtrasSettings.get(appContext).current.warnFakeSites)
                }
                if (tabId == _activeId.value) {
                    val tab = _tabs.value.firstOrNull { it.id == tabId }
                    if (tab != null && !tab.privateMode) recordHistory(url.orEmpty(), tab.title)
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
                val cleanTitle = title.orEmpty()
                update(tabId) { tab ->
                    val updatedHistory = if (tab.navHistory.isNotEmpty() && cleanTitle.isNotBlank()) {
                        tab.navHistory.dropLast(1) + tab.navHistory.last().copy(title = cleanTitle)
                    } else {
                        tab.navHistory
                    }
                    tab.copy(title = cleanTitle, navHistory = updatedHistory)
                }
                if (tabId == _activeId.value) {
                    val tab = _tabs.value.firstOrNull { it.id == tabId }
                    if (tab != null && !tab.privateMode) recordHistory(tab.url, cleanTitle)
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
                dropSession(tabId)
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
                val host = UrlCleaner.domainOf(perm.uri) ?: UrlCleaner.domainOf(_tabs.value.firstOrNull { it.id == tabId }?.url)
                val focusActive = featurePrefs?.current?.isFocusActive() == true
                return when (perm.permission) {
                    GeckoSession.PermissionDelegate.PERMISSION_DESKTOP_NOTIFICATION -> {
                        if (focusActive) return GeckoResult.fromValue(deny)
                        val decision = sitePermissions?.resolve(host, SitePermissionKind.NOTIFICATIONS) ?: PermissionDecision.ASK
                        val allowed = when (decision) {
                            PermissionDecision.ALLOW -> notificationsAllowed()
                            PermissionDecision.BLOCK -> false
                            PermissionDecision.ASK -> !privacy.denySiteNotifications.value && notificationsAllowed()
                        }
                        GeckoResult.fromValue(if (allowed) allow else deny)
                    }

                    GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_AUDIBLE,
                    GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_INAUDIBLE -> {
                        val decision = sitePermissions?.resolve(host, SitePermissionKind.AUTOPLAY) ?: PermissionDecision.ASK
                        GeckoResult.fromValue(if (decision == PermissionDecision.ALLOW) allow else deny)
                    }

                    GeckoSession.PermissionDelegate.PERMISSION_GEOLOCATION -> {
                        val decision = sitePermissions?.resolve(host, SitePermissionKind.LOCATION) ?: PermissionDecision.ASK
                        GeckoResult.fromValue(if (decision == PermissionDecision.ALLOW) allow else deny)
                    }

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

        /** Pinned tabs first, then creation order (numeric for `tab-<n>`, fallback to id). */
        internal fun sortTabs(list: List<Tab>): List<Tab> =
            list.sortedWith(
                compareByDescending<Tab> { it.pinned }
                    .thenBy { tabSortOrder(it.id) }
                    .thenBy { it.id },
            )

        internal fun tabSortOrder(id: String): Long =
            id.removePrefix("tab-").toLongOrNull() ?: Long.MAX_VALUE

        /** Every ordinary tab shares this context id, so cookies and logins are shared. */
        const val SHARED_CONTEXT = "wedjat-shared"
        const val PRIVATE_CONTEXT = "wedjat-private"
        const val MAX_TAB_HISTORY = 40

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
