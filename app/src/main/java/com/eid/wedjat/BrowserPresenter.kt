package com.eid.wedjat

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.eid.wedjat.core.LanguageStore
import com.eid.wedjat.core.SearchEngine
import com.eid.wedjat.core.SettingsStore
import com.eid.wedjat.core.UiLang
import com.eid.wedjat.engine.AdBlockCounter
import com.eid.wedjat.engine.DownloadItem
import com.eid.wedjat.engine.DownloadManager
import com.eid.wedjat.engine.DownloadState
import com.eid.wedjat.engine.EngineStore
import com.eid.wedjat.engine.ExtensionManager
import com.eid.wedjat.engine.Notifications
import com.eid.wedjat.engine.PrivacySettings
import com.eid.wedjat.engine.ReaderController
import com.eid.wedjat.engine.ReadingLibrary
import com.eid.wedjat.engine.SearchController
import com.eid.wedjat.engine.SearchEngines
import com.eid.wedjat.engine.TabManager
import com.eid.wedjat.library.BookmarkStore
import com.eid.wedjat.library.HistoryDays
import com.eid.wedjat.library.HistoryStore
import com.eid.wedjat.library.Suggestion
import com.eid.wedjat.ui.BrowserActions
import com.eid.wedjat.ui.model.BrowserTab
import com.eid.wedjat.ui.model.BrowserUiState
import com.eid.wedjat.ui.model.DownloadKind
import com.eid.wedjat.ui.model.DownloadRow
import com.eid.wedjat.ui.model.DownloadRowState
import com.eid.wedjat.ui.model.DownloadUiState
import com.eid.wedjat.ui.model.BookmarkFolderRow
import com.eid.wedjat.ui.model.BookmarkRow
import com.eid.wedjat.ui.model.BookmarksUi
import com.eid.wedjat.ui.model.EngineStatus
import com.eid.wedjat.ui.model.ExtensionUi
import com.eid.wedjat.ui.model.HistoryDayUi
import com.eid.wedjat.ui.model.HistoryRow
import com.eid.wedjat.ui.model.HistoryScreenUi
import com.eid.wedjat.ui.model.HistoryUi
import com.eid.wedjat.ui.model.PrivacyFlag
import com.eid.wedjat.ui.model.PrivacyUi
import com.eid.wedjat.ui.model.Screen
import com.eid.wedjat.ui.model.SiteRow
import com.eid.wedjat.ui.model.TabGroupUi
import com.eid.wedjat.ui.model.WeeklyUi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.mozilla.geckoview.GeckoSession
import java.time.ZoneId

class BrowserPresenter(
    private val context: Context,
    private val tabs: TabManager,
    counter: AdBlockCounter,
    boot: StateFlow<Boot>,
    private val settings: SettingsStore,
    private val extensions: ExtensionManager,
    private val downloads: DownloadManager,
    private val privacy: PrivacySettings,
    private val reader: ReaderController,
    private val search: SearchController,
    private val library: ReadingLibrary,
    private val engines: EngineStore,
    private val vault: com.eid.wedjat.engine.PasswordVault,
    private val vaultAutofill: com.eid.wedjat.engine.VaultAutofill,
    private val language: LanguageStore,
    private val history: HistoryStore,
    private val bookmarks: BookmarkStore,
    private val batch: com.eid.wedjat.core.BatchOneSettings,
    private val batch3: com.eid.wedjat.core.BatchThreeSettings,
    private val pageZoom: com.eid.wedjat.engine.PageZoom,
    private val clipboard: com.eid.wedjat.engine.ClipboardGuard,
    private val vaultLock: com.eid.wedjat.engine.VaultLock,
    private val scope: CoroutineScope,
) : BrowserActions {

    var onRequestNotifications: (() -> Unit)? = null
    var onPickExtensionFile: (() -> Unit)? = null
    var onRequestVoice: (() -> Unit)? = null
    var onPickVaultFile: (() -> Unit)? = null

    /** Asks the activity to open the system file picker for a vault export. */
    var onExportVaultFile: (() -> Unit)? = null
    var onPickBookmarkFile: (() -> Unit)? = null

    /** The activity's own voice launcher, for commands rather than a search. */
    var onRequestVoiceCommand: (() -> Unit)? = null

    private val screen = MutableStateFlow(Screen.BROWSER)
    private val sheet = MutableStateFlow<com.eid.wedjat.ui.model.SheetUi?>(null)
    private val historyQuery = MutableStateFlow("")
    private val historyUi = MutableStateFlow(HistoryScreenUi())
    private val historyMessage = MutableStateFlow<String?>(null)
    private val historyConfirmClear = MutableStateFlow(false)
    private val bookmarkQuery = MutableStateFlow("")
    private val bookmarkFolder = MutableStateFlow<Long?>(null)
    private val bookmarksUi = MutableStateFlow(BookmarksUi())
    private val bookmarkMessage = MutableStateFlow<String?>(null)
    private val vaultQuery = MutableStateFlow("")
    private val vaultMessage = MutableStateFlow<String?>(null)
    private val vaultOffer = MutableStateFlow<com.eid.wedjat.engine.VaultAutofill.Offer?>(null)
    private val busy = MutableStateFlow(false)
    private val message = MutableStateFlow<String?>(null)
    private val vaultPrompt = MutableStateFlow(false)
    private val lookalike = MutableStateFlow<com.eid.wedjat.ui.model.LookalikeUi?>(null)

    /* ------------------------- third feature batch ------------------------- */

    private val zoomLive = MutableStateFlow(com.eid.wedjat.ui.model.ZoomUi())
    private val quickOpen = MutableStateFlow(false)
    private val studio = MutableStateFlow(com.eid.wedjat.ui.model.GestureStudioUi())
    private val voiceReady = MutableStateFlow(false)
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

    private data class Meta(
        val groups: List<TabGroupUi>,
        val history: List<HistoryUi>,
        val closedCount: Int,
    )

    private data class Features(
        val reader: com.eid.wedjat.engine.ReaderUi,
        val search: com.eid.wedjat.engine.SearchUi,
        val pages: List<com.eid.wedjat.engine.SavedPage>,
        val quotes: List<com.eid.wedjat.engine.SavedQuote>,
    )

    private val privacyFlags: Flow<Map<PrivacyFlag, Boolean>> = combine(
        privacy.blockAds,
        privacy.blockScripts,
        privacy.blockImages,
        privacy.noImagesOnCellular,
        privacy.blockPopups,
        privacy.blockAutoplay,
        privacy.blockReferrer,
        privacy.resistFingerprinting,
        privacy.cookieIsolation,
        privacy.clearCookiesOnClose,
        privacy.denySiteNotifications,
    ) { flags: Array<Boolean> ->
        mapOf(
            PrivacyFlag.ADS to flags[0],
            PrivacyFlag.SCRIPTS to flags[1],
            PrivacyFlag.IMAGES to flags[2],
            PrivacyFlag.NO_IMAGES_CELLULAR to flags[3],
            PrivacyFlag.POPUPS to flags[4],
            PrivacyFlag.AUTOPLAY to flags[5],
            PrivacyFlag.REFERRER to flags[6],
            PrivacyFlag.FINGERPRINTING to flags[7],
            PrivacyFlag.COOKIE_ISOLATION to flags[8],
            PrivacyFlag.CLEAR_ON_CLOSE to flags[9],
            PrivacyFlag.DENY_NOTIFICATIONS to flags[10],
        )
    }

    private val privacyCore = combine(
        privacyFlags,
        privacy.allowList,
        privacy.paused,
        privacy.perSite,
        privacy.today,
    ) { flags, allow, paused, sites, today ->
        PrivacyCore(flags, allow, paused, sites, today)
    }

    private val privacyUi: Flow<PrivacyUi> = combine(
        privacyCore,
        tabs.activeId,
        tabs.tabs,
        language.lang,
    ) { core, activeId, liveTabs, lang ->
        val host = PrivacySettings.normalizeHost(liveTabs.firstOrNull { it.id == activeId }?.url)
        val now = System.currentTimeMillis()
        val report = privacy.weeklyReport()
        PrivacyUi(
            flags = core.flags,
            allowList = core.allow.sorted(),
            paused = core.paused.filterValues { it > now }.keys.sorted(),
            currentHost = host,
            perSite = core.sites.values
                .sortedByDescending { it.ads + it.trackers }
                .map { SiteRow(it.host, it.ads, it.trackers, it.bytesSaved) },
            weekly = WeeklyUi(
                ads = report.ads,
                trackers = report.trackers,
                bytes = report.bytesSaved,
                days = report.days,
                top = report.topSites.map { SiteRow(it.host, it.ads, it.trackers, it.bytesSaved) },
            ),
            todayAds = core.today.ads,
            todayTrackers = core.today.trackers,
            todayBytes = core.today.bytes,
            lang = lang,
        )
    }

    private data class PrivacyCore(
        val flags: Map<PrivacyFlag, Boolean>,
        val allow: Set<String>,
        val paused: Map<String, Long>,
        val sites: Map<String, com.eid.wedjat.engine.SiteStat>,
        val today: PrivacySettings.Today,
    )

    private val chrome = combine(
        combine(screen, settings.searchEngine, settings.blocking) { s, e, b -> Triple(s, e, b) },
        combine(settings.clearOnClose, settings.blockScripts, settings.forceDark) { c, b, f ->
            Triple(c, b, f)
        },
    ) { base, rest ->
        Chrome(base.first, base.second, base.third, rest.first, rest.second, rest.third)
    }

    private val extras = combine(
        extensions.extensions,
        notificationsAllowed,
        busy,
        message,
    ) { list, allowed, isBusy, msg ->
        Extras(
            extensions = list.map { ExtensionUi(it.id, it.name, it.version, it.builtIn, it.enabled) },
            notificationsAllowed = allowed,
            busy = isBusy,
            message = msg,
        )
    }

    private val tabMeta = combine(tabs.groups, tabs.recentHistory, tabs.closedCount) { groups, visits, closed ->
        Meta(
            groups = groups.map { TabGroupUi(it.id, it.name, it.colorIndex) },
            history = visits.map { HistoryUi(it.url, it.displayTitle, it.visitedAt, it.id) },
            closedCount = closed,
        )
    }

    private val core = combine(tabs.tabs, tabs.activeId, counter.perTab, counter.total, boot) {
            list, activeId, perTab, total, bootState ->
        Core(
            tabs = list.map {
                BrowserTab(
                    it.id, it.url, it.title, it.progress, it.canGoBack, it.canGoForward,
                    it.live, it.scrollY, it.pinned, it.groupId,
                )
            },
            activeId = activeId,
            perTab = perTab,
            total = total,
            boot = bootState,
        )
    }

    private val downloadState: StateFlow<DownloadUiState> = combine(
        downloads.items,
        downloads.folder,
        downloads.message,
        tabs.activeId,
        tabs.tabs,
    ) { items, folder, message, activeId, liveTabs ->
        DownloadUiState(
            rows = items.map { item ->
                DownloadRow(
                    id = item.id,
                    name = item.name,
                    host = item.host,
                    state = when (item.state) {
                        DownloadState.RUNNING -> DownloadRowState.RUNNING
                        DownloadState.PAUSED -> DownloadRowState.PAUSED
                        DownloadState.DONE -> DownloadRowState.DONE
                        DownloadState.FAILED -> DownloadRowState.FAILED
                        DownloadState.CANCELED -> DownloadRowState.CANCELED
                    },
                    bytes = item.bytes,
                    total = item.total,
                    kind = when (item.kind) {
                        DownloadItem.Kind.PAGE -> DownloadKind.PAGE
                        DownloadItem.Kind.PDF -> DownloadKind.PDF
                        DownloadItem.Kind.FILE -> DownloadKind.FILE
                    },
                    error = item.error,
                    saved = item.savedUri != null,
                )
            },
            folder = folder,
            pageUrl = liveTabs.firstOrNull { it.id == activeId }?.url.orEmpty(),
            message = message,
            lang = downloads.lang,
        )
    }.stateIn(scope, SharingStarted.Eagerly, DownloadUiState())

    private val vaultUi = combine(
        vault.entries,
        vaultQuery,
        vaultMessage,
        vault.error,
        vaultOffer,
    ) { entries, query, msg, error, offer ->
        val needle = query.trim().lowercase()
        val rows = entries.filter {
            needle.isEmpty() ||
                it.title.lowercase().contains(needle) ||
                it.username.lowercase().contains(needle) ||
                it.host.lowercase().contains(needle)
        }.map { com.eid.wedjat.ui.model.VaultRow(it.id, it.title, it.username, it.host, it.password.isNotBlank()) }
        com.eid.wedjat.ui.model.VaultUi(
            rows = rows,
            query = query,
            message = msg,
            error = error,
            offer = when (val o = offer) {
                is com.eid.wedjat.engine.VaultAutofill.Offer.Fill -> com.eid.wedjat.ui.model.VaultOfferUi(
                    host = o.host,
                    save = false,
                    rows = o.entries.map {
                        com.eid.wedjat.ui.model.VaultRow(it.id, it.title, it.username, it.host, true)
                    },
                )
                is com.eid.wedjat.engine.VaultAutofill.Offer.Save -> com.eid.wedjat.ui.model.VaultOfferUi(
                    host = o.host,
                    save = true,
                    username = o.username,
                )
                null -> null
            },
        )
    }

    private val features = combine(
        reader.state,
        search.state,
        library.readingList,
        library.quotes,
    ) { r, s, pages, quotes -> Features(r, s, pages, quotes) }

    private val libraryUi = combine(
        historyUi,
        historyMessage,
        historyConfirmClear,
        bookmarksUi,
        bookmarkMessage,
    ) { historyScreen, message, confirmClear, saved, savedMessage ->
        LibraryUi(
            history = historyScreen.copy(message = message, confirmingClearAll = confirmClear),
            bookmarks = saved.copy(message = savedMessage),
        )
    }

    private data class LibraryUi(
        val history: HistoryScreenUi,
        val bookmarks: BookmarksUi,
    )

    private data class Assembled(
        val core: Core,
        val chrome: Chrome,
        val extras: Extras,
        val meta: Meta,
        val downloads: DownloadUiState,
    )

    private val assembled = combine(core, chrome, extras, tabMeta, downloadState) { c, ch, ex, meta, dl ->
        Assembled(c, ch, ex, meta, dl)
    }

    /** The extension question waiting for an answer, if any. */
    private val _extensionPrompt = MutableStateFlow<com.eid.wedjat.engine.ExtensionPermissionRequest?>(null)
    val extensionPrompt: StateFlow<com.eid.wedjat.engine.ExtensionPermissionRequest?> =
        _extensionPrompt.asStateFlow()

    private var extensionAnswer: kotlinx.coroutines.CompletableDeferred<Boolean>? = null

    private suspend fun askExtensionPermission(
        request: com.eid.wedjat.engine.ExtensionPermissionRequest,
    ): Boolean {
        val answer = kotlinx.coroutines.CompletableDeferred<Boolean>()
        extensionAnswer = answer
        _extensionPrompt.value = request
        val allowed = kotlinx.coroutines.withTimeoutOrNull(120_000) { answer.await() } ?: false
        _extensionPrompt.value = null
        extensionAnswer = null
        return allowed
    }

    override fun allowExtensionInstall() { extensionAnswer?.complete(true) }

    override fun denyExtensionInstall() { extensionAnswer?.complete(false) }

    private data class BatchOneUi(
        val gestures: com.eid.wedjat.library.GestureBarConfig,
        val containers: Boolean,
        val clipboardSeconds: Int,
        val typosquat: Boolean,
        val vaultTimeout: Long,
        val prompt: Boolean,
        val lookalike: com.eid.wedjat.ui.model.LookalikeUi?,
        val lockAvailable: Boolean,
    )

    private val batchUi = combine(
        batch.gestures,
        batch.containers,
        batch.clipboardSeconds,
        batch.typosquat,
        combine(batch.vaultTimeout, vaultPrompt, lookalike) { timeout, prompt, look ->
            Triple(timeout, prompt, look)
        },
    ) { gestures, containers, clipboardSeconds, typosquat, rest ->
        BatchOneUi(
            gestures = gestures,
            containers = containers,
            clipboardSeconds = clipboardSeconds,
            typosquat = typosquat,
            vaultTimeout = rest.first,
            prompt = rest.second,
            lookalike = rest.third,
            lockAvailable = vaultLock.available(),
        )
    }

    private data class Both(
        val features: Features,
        val vault: com.eid.wedjat.ui.model.VaultUi,
        val batch: BatchOneUi,
        val batchThree: BatchThreeUi,
    )

    private data class ZoomQuickStudio(
        val zoom: com.eid.wedjat.ui.model.ZoomUi,
        val quick: Boolean,
        val studio: com.eid.wedjat.ui.model.GestureStudioUi,
        val ready: Boolean,
    )

    private data class BatchThreeUi(
        val zoomMode: Boolean,
        val gestures: List<com.eid.wedjat.library.CustomGesture>,
        val voiceEnabled: Boolean,
        val zoomed: Boolean,
        val scale: Double,
        val quickMenu: Boolean,
        val studio: com.eid.wedjat.ui.model.GestureStudioUi,
        val voiceReady: Boolean,
    )

    private val batchThreeUi = combine(
        batch3.zoom,
        batch3.gestures,
        batch3.voice,
        combine(zoomLive, quickOpen, studio, voiceReady) { zoom, quick, studioUi, ready ->
            ZoomQuickStudio(zoom, quick, studioUi, ready)
        },
    ) { zoomMode, gestures, voice, rest ->
        BatchThreeUi(
            zoomMode = zoomMode,
            gestures = gestures,
            voiceEnabled = voice,
            zoomed = rest.zoom.zoomed,
            scale = rest.zoom.scale,
            quickMenu = rest.quick,
            studio = rest.studio,
            voiceReady = rest.ready,
        )
    }

    val state: StateFlow<BrowserUiState> = combine(
        assembled,
        privacyUi,
        combine(features, vaultUi, batchUi, batchThreeUi) { f, v, b, b3 -> Both(f, v, b, b3) },
        language.lang,
        libraryUi,
    ) { a, priv, both, lang, lib ->
        BrowserUiState(
            status = when (a.core.boot) {
                Boot.Starting -> EngineStatus.STARTING
                is Boot.Ready -> EngineStatus.READY
                is Boot.Failed -> EngineStatus.FAILED
            },
            engineDetail = when (a.core.boot) {
                Boot.Starting -> "starting engine…"
                is Boot.Ready -> "uBlock ${a.core.boot.ublockVersion}"
                is Boot.Failed -> a.core.boot.message
            },
            tabs = a.core.tabs,
            activeTabId = a.core.activeId,
            blockedInActiveTab = a.core.perTab[a.core.activeId] ?: 0,
            blockedTotal = a.core.total,
            blockingEnabled = a.chrome.blocking,
            clearOnClose = a.chrome.clearOnClose,
            blockScripts = a.chrome.blockScripts,
            forceDark = a.chrome.forceDark,
            screen = a.chrome.screen,
            searchEngine = a.chrome.engine,
            extensions = a.extras.extensions,
            notificationsAllowed = a.extras.notificationsAllowed,
            groups = a.meta.groups,
            history = a.meta.history,
            closedCount = a.meta.closedCount,
            downloads = a.downloads,
            privacy = priv,
            reader = both.features.reader,
            search = both.features.search,
            readingList = both.features.pages,
            quotes = both.features.quotes,
            vault = both.vault,
            gestureBar = both.batch.gestures,
            containersEnabled = both.batch.containers,
            typosquatEnabled = both.batch.typosquat,
            clipboardSeconds = both.batch.clipboardSeconds,
            vaultTimeoutSeconds = both.batch.vaultTimeout,
            vaultLockAvailable = both.batch.lockAvailable,
            vaultLockPrompt = both.batch.prompt,
            lookalike = both.batch.lookalike,
            zoom = com.eid.wedjat.ui.model.ZoomUi(
                mode = both.batchThree.zoomMode,
                zoomed = both.batchThree.zoomed,
                scale = both.batchThree.scale,
            ),
            quickMenu = both.batchThree.quickMenu,
            gestureStudio = both.batchThree.studio.copy(saved = both.batchThree.gestures),
            voiceCommandsEnabled = both.batchThree.voiceEnabled,
            voiceAvailable = both.batchThree.voiceReady,
            lang = lang,
            sheet = sheet.value,
            busy = a.extras.busy,
            message = a.extras.message,
            historyScreen = lib.history.copy(lang = lang),
            bookmarks = lib.bookmarks.copy(lang = lang),
        )
    }.stateIn(scope, SharingStarted.Eagerly, BrowserUiState())

    init {
        extensions.askPermission = { askExtensionPermission(it) }
        trackCurrentPage()
    }

    private val activeId get() = tabs.activeId.value

    private fun activeTab(): com.eid.wedjat.engine.Tab? =
        tabs.tabs.value.firstOrNull { it.id == tabs.activeId.value }

    private fun activeHost(): String? = PrivacySettings.normalizeHost(activeTab()?.url)

    /* ------------------------------ browser ------------------------------ */

    override fun navigate(input: String) {
        val id = activeId ?: return
        // A custom search engine works without touching the tab manager.
        val url = SearchEngines.resolve(engines.selected(), input)
        val found = if (batch.typosquat.value) {
            com.eid.wedjat.library.Typosquat.check(com.eid.wedjat.library.UrlTools.host(url))
        } else {
            null
        }
        if (found != null) {
            // Do not load it: ask first. The page the user meant is one tap away.
            lookalike.value = com.eid.wedjat.ui.model.LookalikeUi(
                host = found.host,
                looksLike = found.looksLike,
                pending = url,
            )
            return
        }
        tabs.navigate(id, url)
    }

    override fun continueToLookalike() {
        val pending = lookalike.value ?: return
        lookalike.value = null
        val id = activeId ?: return
        tabs.navigate(id, pending.pending)
    }

    override fun cancelLookalike() {
        lookalike.value = null
    }

    override fun back() = activeId?.let { tabs.goBack(it) } ?: Unit
    override fun forward() = activeId?.let { tabs.goForward(it) } ?: Unit
    override fun reload() = activeId?.let { tabs.reload(it) } ?: Unit
    override fun newTab() { tabs.newTab() }
    override fun selectTab(tabId: String) {
        tabs.select(tabId)
        sheet.value = null
    }
    override fun closeTab(tabId: String) = tabs.close(tabId)

    override fun openTabs() { sheet.value = com.eid.wedjat.ui.model.SheetUi(history = false) }
    override fun openHistory() { sheet.value = com.eid.wedjat.ui.model.SheetUi(history = true) }
    override fun closeSheet() { sheet.value = null }

    /**
     * One Back press, in the order a person expects it: close what is on top, then
     * step back through the page, and only then leave the app.
     */
    override fun handleBack(): Boolean {
        if (vaultPrompt.value) {
            vaultPrompt.value = false
            return true
        }
        if (lookalike.value != null) {
            lookalike.value = null
            return true
        }
        if (quickOpen.value) {
            quickOpen.value = false
            return true
        }
        val now = state.value
        if (sheet.value != null) {
            sheet.value = null
            return true
        }
        if (now.search.imagesOpen) {
            closeImageSearch()
            return true
        }
        if (now.search.findOpen) {
            closeFind()
            return true
        }
        if (now.search.open) {
            closeSearch()
            return true
        }
        if (now.reader.visible) {
            closeReader()
            return true
        }
        when (now.screen) {
            Screen.SETTINGS -> closeSettings()
            Screen.DOWNLOADS -> closeDownloads()
            Screen.PRIVACY -> closePrivacy()
            Screen.VAULT -> closeVault()
            Screen.HISTORY -> closeHistoryScreen()
            Screen.BOOKMARKS -> closeBookmarks()
            Screen.GESTURE_STUDIO -> closeGestureStudio()
            Screen.BROWSER -> Unit
        }
        if (now.screen != Screen.BROWSER) return true
        if (now.canGoBack) {
            back()
            return true
        }
        return false
    }

    override fun openSettings() { screen.value = Screen.SETTINGS }
    override fun closeSettings() {
        screen.value = Screen.BROWSER
        message.value = null
    }

    override fun openDownloads() { screen.value = Screen.DOWNLOADS }
    override fun openVault() {
        if (vaultLock.available() && vaultLock.locked()) {
            vaultPrompt.value = true
            return
        }
        openVaultNow()
    }

    private fun openVaultNow() {
        screen.value = Screen.VAULT
        vaultMessage.value = null
        scope.launch { vault.load() }
    }

    override fun unlockVault() {
        vaultLock.markUnlocked()
        vaultPrompt.value = false
        openVaultNow()
    }

    override fun cancelVaultUnlock() {
        vaultPrompt.value = false
    }

    override fun closeVault() {
        screen.value = Screen.BROWSER
        vaultMessage.value = null
        vaultQuery.value = ""
    }

    override fun vaultSearch(query: String) { vaultQuery.value = query }

    override fun vaultSave(title: String, url: String, username: String, password: String) {
        if (password.isBlank()) {
            vaultMessage.value = "الباسورد فاضي"
            return
        }
        scope.launch {
            vault.add(
                com.eid.wedjat.engine.VaultEntry(
                    id = "",
                    title = title.ifBlank { PrivacySettings.normalizeHost(url).orEmpty() },
                    username = username,
                    password = password,
                    url = if (url.startsWith("http")) url else "https://${url.trim()}",
                ),
            )
            vaultMessage.value = "اتحفظ"
        }
    }

    override fun vaultFill(id: String) {
        val entry = vault.entries.value.firstOrNull { it.id == id } ?: return
        val session = activeId?.let { tabs.session(it) }
        vaultAutofill.fill(session, entry)
        vaultMessage.value = "عبّيت ${entry.username.ifBlank { entry.title }}"
    }

    override fun vaultDelete(id: String) {
        scope.launch {
            vault.remove(id)
            vaultMessage.value = "اتمسح"
        }
    }

    override fun vaultGenerate(): String = vault.generate()

    /**
     * Export never leaves through a share sheet: the file holds passwords in clear
     * text, so the user picks where it goes and is told what is inside.
     */
    override fun vaultExport() { onExportVaultFile?.invoke() }

    fun writeVaultExport(uri: android.net.Uri) {
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use {
                it.write(vault.exportJson().toByteArray(Charsets.UTF_8))
            } ?: error("no stream")
        }.onSuccess {
            message.value = "اتصدّر. الملف ده فيه كلمات مرور مكشوفة: خزّنه في مكان آمن وامسحه بعد ما تخلص."
        }.onFailure {
            message.value = "التصدير فشل: ${it.message ?: "مش قادر أكتب الملف"}"
        }
    }

    override fun vaultImport() { onPickVaultFile?.invoke() }

    override fun vaultAcceptSave() {
        val offer = vaultOffer.value as? com.eid.wedjat.engine.VaultAutofill.Offer.Save ?: return
        scope.launch {
            vaultAutofill.save(offer.host, offer.username, offer.password)
            vaultOffer.value = null
        }
    }

    override fun vaultDismissOffer() { vaultOffer.value = null }

    override fun openPrivacy() { screen.value = Screen.PRIVACY }
    override fun closePrivacy() { screen.value = Screen.SETTINGS }

    override fun setLanguage(lang: UiLang) {
        language.set(lang)
        downloads.lang = lang
    }

    override fun setSearchEngine(id: String) {
        settings.setSearchEngine(SearchEngine.of(id))
        engines.select(id)
        search.refreshEngines()
    }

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

    override fun setClearOnClose(value: Boolean) {
        settings.setClearOnClose(value)
        privacy.setClearCookiesOnClose(value)
    }

    override fun setBlockScripts(value: Boolean) {
        settings.setBlockScripts(value)
        privacy.setBlockScripts(value)
        message.value = if (value) "حجب السكربتات اتفعّل — بيطبق على التحميل الجاي" else "السكربتات مسموحة"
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

    /* -------------------------------- tabs -------------------------------- */

    override fun pinTab(tabId: String) = tabs.togglePin(tabId)
    override fun assignGroup(tabId: String, groupId: String?) = tabs.assignGroup(tabId, groupId)

    override fun createGroup(name: String) {
        tabs.createGroup(name)
        message.value = "المجموعة اتكوّنت"
    }

    override fun renameGroup(groupId: String, name: String) = tabs.renameGroup(groupId, name)
    override fun closeGroup(groupId: String) = tabs.closeGroup(groupId)

    override fun copyOpenLinks() {
        val urls = tabs.openUrls()
        if (urls.isEmpty()) {
            message.value = "مفيش لينكات مفتوحة"
            return
        }
        clipboard.copy("Wedjat", urls.joinToString("\n"))
        message.value = "نسخت ${urls.size} لينك"
    }

    override fun shareGroup(groupId: String) {
        val urls = tabs.groupUrls(groupId)
        if (urls.isEmpty()) {
            message.value = "المجموعة فاضية"
            return
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, tabs.groupName(groupId))
            putExtra(Intent.EXTRA_TEXT, urls.joinToString("\n"))
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "شارك المجموعة"))
    }

    override fun openUrlInNewTab(url: String) { tabs.newTab(url) }
    override fun clearHistory() = tabs.clearHistory()

    /* ------------------------------ privacy ------------------------------ */

    /* ------------------------- first feature batch ------------------------- */

    override fun runGesture(action: com.eid.wedjat.library.GestureAction) {
        when (action) {
            com.eid.wedjat.library.GestureAction.BACK -> back()
            com.eid.wedjat.library.GestureAction.FORWARD -> forward()
            com.eid.wedjat.library.GestureAction.RELOAD -> reload()
            com.eid.wedjat.library.GestureAction.NEW_TAB -> newTab()
            com.eid.wedjat.library.GestureAction.CLOSE_TAB -> activeId?.let { closeTab(it) }
            com.eid.wedjat.library.GestureAction.TABS -> openTabs()
            com.eid.wedjat.library.GestureAction.SEARCH -> openSearch()
            com.eid.wedjat.library.GestureAction.SCROLL_TOP -> scrollPage(top = true)
            com.eid.wedjat.library.GestureAction.SCROLL_BOTTOM -> scrollPage(top = false)
        }
    }

    private fun scrollPage(top: Boolean) {
        withActiveSession { session ->
            val x = org.mozilla.geckoview.ScreenLength.zero()
            val y = if (top) {
                org.mozilla.geckoview.ScreenLength.zero()
            } else {
                org.mozilla.geckoview.ScreenLength.fromPixels(100_000.0)
            }
            runCatching { session.panZoomController.scrollTo(x, y) }
        }
    }

    override fun setGestureBarEnabled(enabled: Boolean) = batch.setGestureBarEnabled(enabled)

    override fun setGesture(
        gesture: com.eid.wedjat.library.Gesture,
        action: com.eid.wedjat.library.GestureAction,
    ) = batch.setGesture(gesture, action)

    override fun setContainersEnabled(enabled: Boolean) = batch.setContainers(enabled)

    override fun setTyposquatEnabled(enabled: Boolean) = batch.setTyposquat(enabled)

    override fun setClipboardSeconds(seconds: Int) = batch.setClipboardSeconds(seconds)

    override fun setVaultTimeout(seconds: Long) {
        batch.setVaultTimeout(seconds)
        // A shorter timeout must take effect now, not after the next unlock.
        vaultLock.relock()
    }

    override fun setPrivacyFlag(flag: PrivacyFlag, value: Boolean) {
        when (flag) {
            PrivacyFlag.ADS -> privacy.setBlockAds(value)
            PrivacyFlag.SCRIPTS -> setBlockScripts(value)
            PrivacyFlag.IMAGES -> privacy.setBlockImages(value)
            PrivacyFlag.NO_IMAGES_CELLULAR -> privacy.setNoImagesOnCellular(value)
            PrivacyFlag.POPUPS -> privacy.setBlockPopups(value)
            PrivacyFlag.AUTOPLAY -> privacy.setBlockAutoplay(value)
            PrivacyFlag.REFERRER -> privacy.setBlockReferrer(value)
            PrivacyFlag.FINGERPRINTING -> {
                privacy.setResistFingerprinting(value)
                message.value = if (value) "منع البصمة بيتطبق بعد إعادة فتح التطبيق" else "منع البصمة اتقفل"
            }
            PrivacyFlag.COOKIE_ISOLATION -> privacy.setCookieIsolation(value)
            PrivacyFlag.CLEAR_ON_CLOSE -> setClearOnClose(value)
            PrivacyFlag.DENY_NOTIFICATIONS -> privacy.setDenySiteNotifications(value)
        }
    }

    override fun allowCurrentSite() {
        val host = activeHost() ?: return
        privacy.allow(host)
        message.value = "الموقع بقى مسموح — uBlock بيكمل شغل"
    }

    override fun removeAllowedSite(host: String) = privacy.disallow(host)

    override fun pauseCurrentSite() {
        val host = activeHost() ?: return
        privacy.pause(host)
        activeId?.let { tabs.reload(it) }
        message.value = "الحماية متوقفة على الموقع ده ٣٠ دقيقة"
    }

    override fun resumeCurrentSite() {
        val host = activeHost() ?: return
        privacy.resume(host)
        activeId?.let { tabs.reload(it) }
    }

    override fun resetPrivacyNumbers() {
        privacy.resetNumbers()
        message.value = "الأرقام اتصفّرت"
    }

    /* ----------------------------- downloads ----------------------------- */

    override fun closeDownloads() {
        screen.value = Screen.BROWSER
        downloads.clearMessage()
    }

    override fun clearDownloadsMessage() = downloads.clearMessage()
    override fun pauseDownload(id: String) = downloads.pause(id)
    override fun resumeDownload(id: String) = downloads.resume(id)
    override fun cancelDownload(id: String) = downloads.cancel(id)
    override fun removeDownload(id: String) = downloads.remove(id)
    override fun clearFinishedDownloads() = downloads.clearFinished()
    override fun openDownload(id: String): Intent? = downloads.openIntent(id)
    override fun shareDownload(id: String): Intent? = downloads.shareIntent(id)
    override fun openDownloadInBrowser(id: String) = downloads.openInBrowser(id)
    override fun setDownloadFolder(name: String) = downloads.setFolder(name)

    override fun savePageAsPdf() = withActiveSession { session -> downloads.savePageAsPdf(session, activeUrl()) }
    override fun savePageOffline() = withActiveSession { session -> downloads.savePageOffline(session, activeUrl()) }
    override fun downloadPageImages() = withActiveSession { session -> downloads.downloadPageImages(session, activeUrl()) }
    override fun downloadPageVideo() = withActiveSession { session -> downloads.downloadPageVideo(session, activeUrl()) }

    private fun activeUrl(): String = activeTab()?.url.orEmpty()

    /* ------------------------- third feature batch ------------------------- */

    override fun openQuickMenu() {
        quickOpen.value = true
    }

    override fun closeQuickMenu() {
        quickOpen.value = false
    }

    override fun quickCommand(id: String) {
        quickOpen.value = false
        when (com.eid.wedjat.library.QuickCommand.of(id)) {
            com.eid.wedjat.library.QuickCommand.NEW_TAB -> newTab()
            com.eid.wedjat.library.QuickCommand.TABS -> openTabs()
            com.eid.wedjat.library.QuickCommand.CLOSE_TAB -> activeId?.let { closeTab(it) }
            com.eid.wedjat.library.QuickCommand.RELOAD -> reload()
            com.eid.wedjat.library.QuickCommand.HISTORY -> openHistoryScreen()
            com.eid.wedjat.library.QuickCommand.BOOKMARKS -> openBookmarks()
            com.eid.wedjat.library.QuickCommand.DOWNLOADS -> openDownloads()
            com.eid.wedjat.library.QuickCommand.FIND -> openFind()
            com.eid.wedjat.library.QuickCommand.READER -> openReader()
            com.eid.wedjat.library.QuickCommand.ZOOM -> setZoomMode(!batch3.zoom.value)
            com.eid.wedjat.library.QuickCommand.VOICE -> startVoiceCommand()
            com.eid.wedjat.library.QuickCommand.GESTURES -> openGestureStudio()
            com.eid.wedjat.library.QuickCommand.SETTINGS -> openSettings()
            null -> Unit
        }
    }

    override fun goHome() = navigate(AppContainer.HOME_URL)

    override fun setZoomMode(enabled: Boolean) {
        batch3.setZoom(enabled)
        val id = activeId
        if (!enabled && zoomLive.value.zoomed && id != null) {
            scope.launch {
                runCatching { pageZoom.clear(id) }
                zoomLive.value = com.eid.wedjat.ui.model.ZoomUi()
            }
        }
    }

    override fun tapZoom(x: Float, y: Float, width: Int, height: Int) {
        val id = activeId ?: return
        scope.launch {
            val plan = runCatching { pageZoom.toggle(id, x.toDouble(), y.toDouble()) }.getOrNull()
            if (plan == null) {
                message.value = "الصفحة مش بترد — جرّب بعد ما تخلص التحميل"
                return@launch
            }
            zoomLive.value = com.eid.wedjat.ui.model.ZoomUi(
                mode = true,
                zoomed = plan.active,
                scale = plan.scale,
            )
        }
    }

    override fun openGestureStudio() {
        screen.value = Screen.GESTURE_STUDIO
        studio.value = studio.value.copy(message = null)
    }

    override fun closeGestureStudio() {
        screen.value = Screen.BROWSER
        studio.value = studio.value.copy(message = null)
    }

    override fun drawGesture(points: List<com.eid.wedjat.library.StrokePoint>) {
        val pattern = com.eid.wedjat.library.DrawnGestures.pattern(points)
        studio.value = studio.value.copy(
            drawnCode = pattern?.code.orEmpty(),
            drawnArrows = pattern?.arrows.orEmpty(),
            strokes = pattern?.strokes?.size ?: 0,
            message = when {
                pattern == null -> "الحركة قصيرة أو معقّدة — ارسم حركة واضحة"
                !pattern.isCustom -> "دي حركة من الخمسة الجاهزة — ارسم اتجاهين على الأقل"
                else -> null
            },
        )
    }

    override fun saveDrawnGesture(action: com.eid.wedjat.library.GestureAction) {
        val pattern = com.eid.wedjat.library.DrawnPattern.of(studio.value.drawnCode)
        if (pattern == null || !pattern.isCustom) {
            studio.value = studio.value.copy(message = "ارسم حركة الأول")
            return
        }
        batch3.setGestures(com.eid.wedjat.library.DrawnGestures.bind(batch3.gestures.value, pattern, action))
        studio.value = studio.value.copy(
            drawnCode = "",
            drawnArrows = "",
            strokes = 0,
            message = "اتحفظت: ${pattern.arrows} = ${action.label}",
        )
    }

    override fun deleteDrawnGesture(code: String) {
        batch3.setGestures(com.eid.wedjat.library.DrawnGestures.remove(batch3.gestures.value, code))
        studio.value = studio.value.copy(message = "اتشالت")
    }

    override fun runDrawnGesture(code: String) {
        val found = batch3.gestures.value.firstOrNull { it.code == code }
        if (found == null) {
            message.value = "الحركة دي مش محفوظة"
            return
        }
        runGesture(found.action)
    }

    override fun startVoiceCommand() {
        if (!batch3.voice.value) {
            message.value = "الأوامر الصوتية مقفولة من الإعدادات"
            return
        }
        val launcher = onRequestVoiceCommand
        if (launcher == null) message.value = "مفيش مساعد صوتي على الجهاز" else launcher.invoke()
    }

    /** The activity's recogniser came back with words; decide what they meant. */
    fun onVoiceCommandResult(text: String?) {
        val command = com.eid.wedjat.library.VoiceCommands.parse(text)
        when (command) {
            com.eid.wedjat.library.VoiceCommand.Back -> back()
            com.eid.wedjat.library.VoiceCommand.Forward -> forward()
            com.eid.wedjat.library.VoiceCommand.Reload -> reload()
            com.eid.wedjat.library.VoiceCommand.CloseTab -> activeId?.let { closeTab(it) }
            com.eid.wedjat.library.VoiceCommand.NewTab -> newTab()
            com.eid.wedjat.library.VoiceCommand.Tabs -> openTabs()
            com.eid.wedjat.library.VoiceCommand.ScrollTop -> scrollPage(top = true)
            com.eid.wedjat.library.VoiceCommand.ScrollBottom -> scrollPage(top = false)
            com.eid.wedjat.library.VoiceCommand.Find -> openFind()
            com.eid.wedjat.library.VoiceCommand.Reader -> openReader()
            is com.eid.wedjat.library.VoiceCommand.Search -> navigate(command.query)
            is com.eid.wedjat.library.VoiceCommand.Open -> navigate(command.target)
            com.eid.wedjat.library.VoiceCommand.Unknown -> {
                message.value = "مفهمتش الأمر — جرّب: ارجع، اقفل الصفحة، روح قدام"
                return
            }
        }
        com.eid.wedjat.library.VoiceCommands
            .label(command, language.lang.value == UiLang.AR)
            ?.let { message.value = it }
    }

    override fun setVoiceCommandsEnabled(enabled: Boolean) = batch3.setVoice(enabled)

    /** The activity tells us once whether the phone has a recogniser at all. */
    fun noteVoiceCommandAvailable() {
        voiceReady.value = onRequestVoiceCommand != null
    }

    private inline fun withActiveSession(block: (GeckoSession) -> Unit) {
        val id = activeId ?: return
        val session = tabs.session(id) ?: return
        block(session)
    }

    /* ------------------------------ reader ------------------------------ */

    override fun openReader() = reader.open()
    override fun closeReader() = reader.close()
    override fun readerFontScale(scale: Float) = reader.setFontScale(scale)
    override fun readerCycleTheme() = reader.cycleTheme()
    override fun readerToggleWideTables() = reader.toggleWideTables()
    override fun readerToggleAutoScroll() = reader.toggleAutoScroll()
    override fun readerSetScrollSpeed(px: Int) = reader.setScrollSpeed(px)
    override fun readerSpeak() = reader.speak()
    override fun readerStopSpeaking() = reader.stopSpeaking()
    override fun readerTranslate() = reader.translateToArabic()

    override fun readerCancelTranslation() = reader.cancelTranslation()
    override fun readerClearTranslation() = reader.clearTranslation()
    override fun readerSavePage() = reader.saveCurrentPage()
    override fun readerSaveSelection() = reader.saveSelectionAsQuote()
    override fun readerOpenPage(url: String) {
        activeId?.let { tabs.navigate(it, url) }
        reader.open()
    }

    override fun readerSaveQuote(text: String) {
        val tab = activeTab()
        reader.saveQuote(text, tab?.url.orEmpty(), tab?.title.orEmpty())
    }

    override fun readerRemovePage(url: String) = reader.removePage(url)
    override fun readerMarkRead(url: String, read: Boolean) = reader.markRead(url, read)
    override fun readerRemoveQuote(addedAt: Long) = reader.removeQuote(addedAt)
    override fun readerSetForceDark(enabled: Boolean) = reader.setForceDark(enabled)
    override fun readerSetSepia(enabled: Boolean) = reader.setSepia(enabled)
    override fun readerSetDistractionFree(enabled: Boolean) = reader.setDistractionFree(enabled)
    override fun readerSetTextScale(scale: Int) = reader.setGlobalTextScale(scale)
    override fun readerClearMessage() = reader.clearMessage()
    override fun readerOpenTtsSettings() = reader.openTtsSettings()
    override fun togglePageAutoScroll() = reader.setPageAutoScroll(!reader.state.value.pageAutoScroll)

    /* ------------------------------ search ------------------------------ */

    override fun openSearch() = search.open()
    override fun closeSearch() = search.close()
    override fun searchQuery(text: String) = search.setQuery(text)
    override fun searchSubmit(text: String) = search.submit(text)
    override fun searchUseSuggestion(text: String) = search.useSuggestion(text)
    override fun searchPick(suggestion: Suggestion) = search.pick(suggestion)
    override fun searchRemoveHistory(query: String) = search.removeHistory(query)
    override fun searchClearHistory() = search.clearHistory()
    override fun searchSelectEngine(id: String) = search.selectEngine(id)
    override fun searchAddEngine(name: String, template: String) = search.addEngine(name, template)
    override fun searchRemoveEngine(id: String) = search.removeEngine(id)
    override fun searchSuggestionsEnabled(enabled: Boolean) = search.setSuggestionsEnabled(enabled)
    override fun openFind() = search.openFind()
    override fun closeFind() = search.closeFind()
    override fun findQuery(text: String) = search.find(text)
    override fun findNext() = search.findNext()
    override fun findPrevious() = search.findPrevious()
    override fun openImageSearch() = search.openImages()
    override fun closeImageSearch() = search.closeImages()
    override fun reverseSearchImage(src: String) = search.reverseSearch(src)
    override fun searchClearMessage() = search.clearMessage()

    override fun startVoiceSearch() {
        val launcher = onRequestVoice
        if (launcher == null) search.note("مفيش مساعد صوتي على الجهاز") else launcher.invoke()
    }

    fun onVoiceResult(text: String?) {
        if (text.isNullOrBlank()) search.note("مسمعتش حاجة") else search.onVoiceResult(text)
    }

    fun onVoiceUnavailable() {
        search.note("مفيش مساعد صوتي على الجهاز")
    }

    /** Engine events that deserve a word: a crashed page, a reopened tab. */
    fun showNotice(text: String) {
        message.value = text
    }

    /** Shown when Back is pressed with nothing left to close. */
    fun showExitHint() {
        message.value = "دوس رجوع تاني للخروج"
    }

    fun onNotificationPermissionResult(granted: Boolean) {
        notificationsAllowed.value = granted
        message.value = if (granted) "الإشعارات اتفعّلت" else "الإشعارات مقفولة من إعدادات أندرويد"
    }

    /** Reads a picked file and imports whatever the vault can recognise in it. */
    fun importVaultFrom(uri: String) {
        scope.launch {
            val text = runCatching {
                context.contentResolver.openInputStream(android.net.Uri.parse(uri))?.use { input ->
                    input.readBytes().toString(Charsets.UTF_8)
                }
            }.getOrNull()
            if (text.isNullOrBlank()) {
                vaultMessage.value = "مش قادر أقرا الملف"
                return@launch
            }
            val added = vault.import(text)
            vaultMessage.value = when {
                added < 0 -> "الملف مش بصيغة معروفة (JSON أو CSV)"
                added == 0 -> "مفيش باسوردات في الملف"
                else -> "اتضاف $added باسورد"
            }
        }
    }

    /** Called once at startup so a page can offer to fill or save. */
    fun bindVault() {
        vaultAutofill.onOffer = { offer -> vaultOffer.value = offer }
        vaultAutofill.onSaved = { text -> vaultMessage.value = text }
    }

    /* ------------------------------ history ------------------------------ */

    override fun openHistoryScreen() {
        screen.value = Screen.HISTORY
        historyMessage.value = null
        historyConfirmClear.value = false
        refreshHistoryScreen()
    }

    override fun closeHistoryScreen() {
        screen.value = Screen.BROWSER
        historyMessage.value = null
        historyConfirmClear.value = false
    }

    override fun historySearch(query: String) {
        historyQuery.value = query
        refreshHistoryScreen()
    }

    override fun historyOpen(url: String) {
        closeHistoryScreen()
        activeId?.let { tabs.navigate(it, url) }
    }

    override fun historyOpenInNewTab(url: String) {
        tabs.newTab(url)
    }

    override fun historyDelete(id: Long) {
        scope.launch {
            withContext(Dispatchers.IO) { history.delete(id) }
            tabs.reloadHistory()
            historyMessage.value = "اتمسحت"
            refreshHistoryScreen()
        }
    }

    override fun historyDeleteDay(dayStart: Long) {
        scope.launch {
            val removed = withContext(Dispatchers.IO) { history.deleteDay(dayStart) }
            tabs.reloadHistory()
            historyMessage.value = "اتمسح $removed زيارة من اليوم ده"
            refreshHistoryScreen()
        }
    }

    override fun historyAskClearAll() {
        historyConfirmClear.value = true
        historyMessage.value = null
    }

    override fun historyCancelClearAll() {
        historyConfirmClear.value = false
    }

    override fun historyClearAll() {
        historyConfirmClear.value = false
        scope.launch {
            val removed = withContext(Dispatchers.IO) { history.clear() }
            tabs.reloadHistory()
            historyMessage.value = if (removed > 0) "السجل كله اتمسح ($removed زيارة)" else "السجل فاضي"
            refreshHistoryScreen()
        }
    }

    override fun historyClearMessage() {
        historyMessage.value = null
    }

    /**
     * The whole history, grouped by day, newest first. Read off the main thread:
     * the store holds thousands of rows and the screen must not wait on it.
     */
    private fun refreshHistoryScreen() {
        val query = historyQuery.value
        val lang = language.lang.value
        scope.launch {
            val ui = withContext(Dispatchers.IO) {
                val zone = ZoneId.systemDefault()
                val now = System.currentTimeMillis()
                val arabic = lang == UiLang.AR
                val items = if (query.isBlank()) {
                    history.recent(HISTORY_PAGE)
                } else {
                    history.search(query, HISTORY_PAGE)
                }
                val days = HistoryDays.group(items, zone).map { day ->
                    HistoryDayUi(
                        dayStart = day.dayStart,
                        label = HistoryDays.label(day.dayStart, now, zone, arabic),
                        rows = day.items.map { item ->
                            HistoryRow(
                                id = item.id,
                                url = item.url,
                                title = item.displayTitle,
                                host = item.host,
                                visitedAt = item.visitedAt,
                                time = HistoryDays.timeLabel(item.visitedAt, zone, arabic),
                                dayStart = day.dayStart,
                            )
                        },
                    )
                }
                HistoryScreenUi(
                    query = query,
                    days = days,
                    total = history.count(),
                    shown = items.size,
                    lang = lang,
                )
            }
            historyUi.value = ui
        }
    }

    /* ----------------------------- bookmarks ----------------------------- */

    override fun openBookmarks() {
        screen.value = Screen.BOOKMARKS
        bookmarkMessage.value = null
        refreshBookmarks()
    }

    override fun closeBookmarks() {
        screen.value = Screen.BROWSER
        bookmarkMessage.value = null
    }

    override fun bookmarkSearch(query: String) {
        bookmarkQuery.value = query
        refreshBookmarks()
    }

    override fun bookmarkSelectFolder(folderId: Long?) {
        bookmarkFolder.value = folderId
        refreshBookmarks()
    }

    override fun bookmarkOpen(url: String) {
        closeBookmarks()
        activeId?.let { tabs.navigate(it, url) }
    }

    override fun bookmarkOpenInNewTab(url: String) {
        tabs.newTab(url)
    }

    override fun bookmarkToggleCurrent() {
        val tab = activeTab()
        val url = tab?.url.orEmpty()
        if (url.isBlank()) {
            bookmarkMessage.value = "افتح صفحة الأول"
            return
        }
        scope.launch {
            val added = withContext(Dispatchers.IO) { bookmarks.toggle(url, tab?.title.orEmpty()) }
            bookmarkMessage.value = if (added) "اتحفظت في الإشارات" else "اتشالت من الإشارات"
            refreshBookmarks()
        }
    }

    override fun bookmarkAdd(url: String, title: String, folderId: Long?) {
        scope.launch {
            val saved = withContext(Dispatchers.IO) { bookmarks.add(url, title, folderId) }
            bookmarkMessage.value = if (saved != null) "الإشارة اتحفظت" else "الرابط مش صالح"
            refreshBookmarks()
        }
    }

    override fun bookmarkUpdate(id: Long, title: String, url: String, folderId: Long?) {
        scope.launch {
            val ok = withContext(Dispatchers.IO) { bookmarks.update(id, title, url, folderId) }
            bookmarkMessage.value = if (ok) "الإشارة اتعدلت" else "مش قادر أعدّل — الرابط غلط أو محفوظ قبل كده"
            refreshBookmarks()
        }
    }

    override fun bookmarkDelete(id: Long) {
        scope.launch {
            withContext(Dispatchers.IO) { bookmarks.remove(id) }
            bookmarkMessage.value = "الإشارة اتمسحت"
            refreshBookmarks()
        }
    }

    override fun bookmarkCreateFolder(name: String) {
        scope.launch {
            val id = withContext(Dispatchers.IO) { bookmarks.createFolder(name) }
            bookmarkMessage.value = if (id == null) "اسم المجلد فاضي" else "المجلد اتكوّن"
            if (id != null) bookmarkFolder.value = id
            refreshBookmarks()
        }
    }

    override fun bookmarkRenameFolder(id: Long, name: String) {
        scope.launch {
            val ok = withContext(Dispatchers.IO) { bookmarks.renameFolder(id, name) }
            bookmarkMessage.value = if (ok) "اسم المجلد اتغيّر" else "الاسم فاضي أو مستخدم قبل كده"
            refreshBookmarks()
        }
    }

    override fun bookmarkDeleteFolder(id: Long) {
        scope.launch {
            val moved = withContext(Dispatchers.IO) { bookmarks.deleteFolder(id) }
            if (bookmarkFolder.value == id) bookmarkFolder.value = null
            bookmarkMessage.value = when {
                moved > 0 -> "المجلد اتمسح — $moved إشارة رجعت للكل"
                else -> "المجلد اتمسح"
            }
            refreshBookmarks()
        }
    }

    override fun bookmarksExport() {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Wedjat bookmarks")
            putExtra(Intent.EXTRA_TEXT, bookmarks.exportJson())
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "تصدير الإشارات"))
    }

    override fun bookmarksImport() {
        onPickBookmarkFile?.invoke()
    }

    override fun bookmarkClearMessage() {
        bookmarkMessage.value = null
    }

    private fun refreshBookmarks() {
        val query = bookmarkQuery.value
        val folder = bookmarkFolder.value
        val lang = language.lang.value
        val tab = activeTab()
        scope.launch {
            val ui = withContext(Dispatchers.IO) {
                val folders = bookmarks.folders().map { BookmarkFolderRow(it.folder.id, it.folder.name, it.count) }
                val rows = bookmarks.bookmarks(query, folder).map { row ->
                    BookmarkRow(
                        id = row.id,
                        url = row.url,
                        title = row.displayTitle,
                        host = row.host,
                        folderId = row.folderId,
                        folderName = folders.firstOrNull { it.id == row.folderId }?.name.orEmpty(),
                    )
                }
                BookmarksUi(
                    query = query,
                    folders = folders,
                    selectedFolderId = folder,
                    rows = rows,
                    total = bookmarks.bookmarks().size,
                    currentUrl = tab?.url.orEmpty(),
                    currentTitle = tab?.title.orEmpty(),
                    currentIsBookmarked = bookmarks.isBookmarked(tab?.url.orEmpty()),
                    lang = lang,
                )
            }
            bookmarksUi.value = ui
        }
    }

    /** Keeps the menu's star honest: the mark follows the page in the active tab. */
    private fun trackCurrentPage() {
        scope.launch {
            combine(tabs.activeId, tabs.tabs) { id, list ->
                list.firstOrNull { it.id == id }
            }
                .distinctUntilChanged()
                .collect { tab ->
                    val url = tab?.url.orEmpty()
                    val marked = withContext(Dispatchers.IO) { bookmarks.isBookmarked(url) }
                    bookmarksUi.value = bookmarksUi.value.copy(
                        currentUrl = url,
                        currentTitle = tab?.title.orEmpty(),
                        currentIsBookmarked = marked,
                    )
                }
        }
    }

    /** Reads a picked file and adds whatever bookmarks it holds. */
    fun importBookmarksFrom(uri: String) {
        scope.launch {
            val text = runCatching {
                context.contentResolver.openInputStream(android.net.Uri.parse(uri))?.use { input ->
                    input.readBytes().toString(Charsets.UTF_8)
                }
            }.getOrNull()
            if (text.isNullOrBlank()) {
                bookmarkMessage.value = "مش قادر أقرا الملف"
                return@launch
            }
            val result = withContext(Dispatchers.IO) { bookmarks.importJson(text) }
            bookmarkMessage.value = when {
                result.bookmarksAdded > 0 || result.foldersAdded > 0 ->
                    "اتضاف ${result.bookmarksAdded} إشارة و ${result.foldersAdded} مجلد"
                result.bookmarksSkipped > 0 -> "الإشارات دي موجودة قبل كده"
                else -> "الملف مش نسخة إشارات"
            }
            refreshBookmarks()
        }
    }

    private companion object {
        /** Rows the history screen asks for in one read. */
        const val HISTORY_PAGE = 400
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
