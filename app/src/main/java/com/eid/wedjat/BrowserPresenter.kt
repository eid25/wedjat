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
import com.eid.wedjat.ui.BrowserActions
import com.eid.wedjat.ui.model.BrowserTab
import com.eid.wedjat.ui.model.BrowserUiState
import com.eid.wedjat.ui.model.DownloadKind
import com.eid.wedjat.ui.model.DownloadRow
import com.eid.wedjat.ui.model.DownloadRowState
import com.eid.wedjat.ui.model.DownloadUiState
import com.eid.wedjat.ui.model.EngineStatus
import com.eid.wedjat.ui.model.ExtensionUi
import com.eid.wedjat.ui.model.HistoryUi
import com.eid.wedjat.ui.model.PrivacyFlag
import com.eid.wedjat.ui.model.PrivacyUi
import com.eid.wedjat.ui.model.Screen
import com.eid.wedjat.ui.model.SiteRow
import com.eid.wedjat.ui.model.TabGroupUi
import com.eid.wedjat.ui.model.WeeklyUi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.mozilla.geckoview.GeckoSession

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
    private val scope: CoroutineScope,
) : BrowserActions {

    var onRequestNotifications: (() -> Unit)? = null
    var onPickExtensionFile: (() -> Unit)? = null
    var onRequestVoice: (() -> Unit)? = null
    var onPickVaultFile: (() -> Unit)? = null

    private val screen = MutableStateFlow(Screen.BROWSER)
    private val sheet = MutableStateFlow<com.eid.wedjat.ui.model.SheetUi?>(null)
    private val vaultQuery = MutableStateFlow("")
    private val vaultMessage = MutableStateFlow<String?>(null)
    private val vaultOffer = MutableStateFlow<com.eid.wedjat.engine.VaultAutofill.Offer?>(null)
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

    private val tabMeta = combine(tabs.groups, tabs.history, tabs.closedCount) { groups, history, closed ->
        Meta(
            groups = groups.map { TabGroupUi(it.id, it.name, it.colorIndex) },
            history = history.map { HistoryUi(it.url, it.title, it.visitedAt) },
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

    val state: StateFlow<BrowserUiState> = combine(
        assembled,
        privacyUi,
        combine(features, vaultUi) { f, v -> f to v },
        language.lang,
    ) { a, priv, both, lang ->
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
            reader = both.first.reader,
            search = both.first.search,
            readingList = both.first.pages,
            quotes = both.first.quotes,
            vault = both.second,
            lang = lang,
            sheet = sheet.value,
            busy = a.extras.busy,
            message = a.extras.message,
        )
    }.stateIn(scope, SharingStarted.Eagerly, BrowserUiState())

    private val activeId get() = tabs.activeId.value

    private fun activeTab(): com.eid.wedjat.engine.Tab? =
        tabs.tabs.value.firstOrNull { it.id == tabs.activeId.value }

    private fun activeHost(): String? = PrivacySettings.normalizeHost(activeTab()?.url)

    /* ------------------------------ browser ------------------------------ */

    override fun navigate(input: String) {
        val id = activeId ?: return
        // A custom search engine works without touching the tab manager.
        tabs.navigate(id, SearchEngines.resolve(engines.selected(), input))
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
        screen.value = Screen.VAULT
        vaultMessage.value = null
        scope.launch { vault.load() }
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

    override fun vaultExport() {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Wedjat passwords")
            putExtra(Intent.EXTRA_TEXT, vault.exportJson())
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "تصدير الباسوردات"))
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
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
        clipboard?.setPrimaryClip(android.content.ClipData.newPlainText("Wedjat", urls.joinToString("\n")))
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
