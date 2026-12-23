package com.eid.wedjat

import android.content.Context
import android.util.Log
import com.eid.wedjat.core.LanguageStore
import com.eid.wedjat.core.SettingsStore
import com.eid.wedjat.core.UiLang
import com.eid.wedjat.engine.AdBlockCounter
import com.eid.wedjat.engine.CompanionBridge
import com.eid.wedjat.engine.DownloadManager
import com.eid.wedjat.engine.EngineProvider
import com.eid.wedjat.engine.EngineStore
import com.eid.wedjat.engine.ExtensionManager
import com.eid.wedjat.engine.FeaturePrefs
import com.eid.wedjat.engine.Notifications
import com.eid.wedjat.engine.PageNotesStore
import com.eid.wedjat.engine.PrefsTabPersistence
import com.eid.wedjat.engine.PrivacySettings
import com.eid.wedjat.engine.ReaderController
import com.eid.wedjat.engine.ReadingLibrary
import com.eid.wedjat.engine.SearchController
import com.eid.wedjat.engine.SessionFactory
import com.eid.wedjat.engine.SitePermissionsStore
import com.eid.wedjat.engine.SqliteBookmarkDao
import com.eid.wedjat.engine.SqliteHistoryDao
import com.eid.wedjat.engine.SyncManager
import com.eid.wedjat.engine.TabManager
import com.eid.wedjat.engine.WedjatLibraryDb
import com.eid.wedjat.library.BookmarkStore
import com.eid.wedjat.library.HistoryStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.mozilla.geckoview.GeckoWebExecutor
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

    init {
        // Before anything reads the language: the saved choice, or the phone's.
        UiLang.init(appContext)
    }

    private val _boot = MutableStateFlow<Boot>(Boot.Starting)
    val boot: StateFlow<Boot> = _boot.asStateFlow()

    val settings = SettingsStore(appContext)

    /** First feature batch: containers, gestures, vault lock, clipboard. Own prefs file. */
    val batch = com.eid.wedjat.core.BatchOneSettings(appContext)
    val featurePrefs = FeaturePrefs(appContext)
    val sitePermissions = SitePermissionsStore(appContext)
    val pageNotes = PageNotesStore(appContext)
    val language = LanguageStore()
    val engine = EngineProvider(appContext) { settings.forceDark.value }
    val counter = AdBlockCounter(appContext)
    val privacy = PrivacySettings.get(appContext)
    val extensions = ExtensionManager(appContext, engine, settings)

    /** The native side of the page-tools extension; needs the tab list to route ports. */
    val companion: CompanionBridge = CompanionBridge(engine) { tabs }

    /**
     * The browsing library: history and bookmarks in one SQLite file. Both stores
     * are plain Kotlin over a DAO, so their rules are covered by unit tests.
     */
    private val libraryDb = WedjatLibraryDb(appContext)
    val history = HistoryStore(SqliteHistoryDao(libraryDb))
    val bookmarks = BookmarkStore(SqliteBookmarkDao(libraryDb))

    private val webExecutor: GeckoWebExecutor by lazy { GeckoWebExecutor(engine.runtime) }
    private val downloads = DownloadManager(appContext, scope, companion) { webExecutor }
    val tabs = TabManager(
        appContext = appContext,
        sessions = SessionFactory(engine) { batch.containers.value },
        storage = engine.runtime.storageController,
        counter = counter,
        settings = settings,
        downloads = downloads,
        notificationsAllowed = { Notifications.allowed(appContext) },
        privacy = privacy,
        history = history,
        persistence = PrefsTabPersistence(appContext),
        featurePrefs = featurePrefs,
        sitePermissions = sitePermissions,
        pageNotes = pageNotes,
    )
    val syncManager = SyncManager(tabs, bookmarks, history)

    val vault = com.eid.wedjat.engine.PasswordVault(appContext)
    val vaultAutofill = com.eid.wedjat.engine.VaultAutofill(vault)
    val vaultLock = com.eid.wedjat.engine.VaultLock(appContext, batch)
    private val clipboardGuard =
        com.eid.wedjat.engine.ClipboardGuard(appContext, scope) { batch.clipboardSeconds.value }

    private val library = ReadingLibrary(appContext)
    private val engines = EngineStore(appContext)
    private val reader = ReaderController(appContext, tabs, companion, library, scope)
    private val search = SearchController(
        tabs = tabs,
        library = library,
        engines = engines,
        companion = companion,
        history = history,
        bookmarks = bookmarks,
        scope = scope,
        featurePrefs = featurePrefs,
    ) { url ->
        tabs.activeId.value?.let { tabs.navigate(it, url) }
    }

    val presenter = BrowserPresenter(
        context = appContext,
        tabs = tabs,
        counter = counter,
        boot = boot,
        settings = settings,
        extensions = extensions,
        downloads = downloads,
        privacy = privacy,
        reader = reader,
        search = search,
        library = library,
        engines = engines,
        vault = vault,
        vaultAutofill = vaultAutofill,
        batch = batch,
        clipboard = clipboardGuard,
        vaultLock = vaultLock,
        language = language,
        history = history,
        bookmarks = bookmarks,
        featurePrefs = featurePrefs,
        sitePermissions = sitePermissions,
        pageNotes = pageNotes,
        syncManager = syncManager,
        companion = companion,
        scope = scope,
    )

    private var started = false
    private val notificationIds = AtomicInteger(2000)

    init {
        // A PDF that should be read rather than saved opens as a tab instead.
        downloads.onOpenInBrowser = { url -> tabs.newTab(url) }
        downloads.lang = language.lang.value
        tabs.onSessionReady = { tabId, session -> vaultAutofill.attach(tabId, session) }
        presenter.bindVault()
        tabs.onNotice = { text -> presenter.showNotice(text) }
        tabs.onNoTabs = { tabs.newTab(HOME_URL) }
        scope.launch {
            language.lang.collect { lang -> downloads.lang = lang }
        }
    }

    fun start() {
        if (started) return
        started = true
        Notifications.ensureChannels(appContext, language.lang.value)
        engine.runtime.setWebNotificationDelegate(object : WebNotificationDelegate {
            override fun onShowNotification(notification: WebNotification) {
                if (featurePrefs.current.isFocusActive()) {
                    notification.dismiss()
                    return
                }
                notification.show()
                Notifications.webNotification(
                    appContext,
                    notificationIds.incrementAndGet(),
                    notification.title.orEmpty(),
                    notification.text.orEmpty(),
                    language.lang.value,
                )
            }
        })
        extensions.installPromptDelegate()
        scope.launch {
            // The page-tools extension first: the reader, the search overlay and the
            // download page tools all talk to the page through it.
            runCatching { companion.install() }
                .onFailure { Log.w(WedjatApp.TAG, "pages extension unavailable", it) }
            try {
                Log.i(WedjatApp.TAG, "installing built-in extensions")
                val ublock = extensions.installBuiltInUblock()
                if (!settings.blocking.value) {
                    extensions.setEnabled(ExtensionManager.UBLOCK_ID, false)
                }
                tabs.onExtensionReady(ublock)
                _boot.value = Boot.Ready(ublock.metaData.version)
                Log.i(WedjatApp.TAG, "uBlock Origin ready: ${ublock.metaData.version}")
                if (!tabs.restore()) tabs.newTab(HOME_URL)
                presenter.onTabsReady()
            } catch (t: Throwable) {
                Log.e(WedjatApp.TAG, "boot failed", t)
                _boot.value = Boot.Failed(t.message ?: t::class.java.simpleName)
                runCatching { tabs.newTab(HOME_URL) }
                presenter.onTabsReady()
            }
        }
    }

    companion object {
        const val HOME_URL = "https://duckduckgo.com"
    }
}
