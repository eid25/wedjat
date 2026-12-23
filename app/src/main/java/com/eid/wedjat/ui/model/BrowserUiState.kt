package com.eid.wedjat.ui.model

import com.eid.wedjat.core.SearchEngine
import com.eid.wedjat.library.ClipboardPolicy
import com.eid.wedjat.library.GestureBarConfig
import com.eid.wedjat.core.UiLang
import com.eid.wedjat.engine.FeatureSettings
import com.eid.wedjat.engine.PageNote
import com.eid.wedjat.engine.ReaderUi
import com.eid.wedjat.engine.SavedPage
import com.eid.wedjat.engine.SavedQuote
import com.eid.wedjat.engine.SearchUi
import com.eid.wedjat.library.ProfileModel
import com.eid.wedjat.library.SitePermissionEntry

data class TabNavEntryUi(
    val url: String,
    val title: String,
    val visitedAt: Long,
)

data class BrowserTab(
    val id: String,
    val url: String,
    val title: String,
    val progress: Int,
    val canGoBack: Boolean,
    val canGoForward: Boolean,
    val live: Boolean,
    val scrollY: Int = 0,
    val pinned: Boolean = false,
    val groupId: String? = null,
    val privateMode: Boolean = false,
    val profileId: String = ProfileModel.DEFAULT_PROFILE_ID,
    val navHistory: List<TabNavEntryUi> = emptyList(),
)

data class TabGroupUi(
    val id: String,
    val name: String,
    val colorIndex: Int = 0,
)

data class HistoryUi(
    val url: String,
    val title: String,
    val visitedAt: Long,
    val id: Long = 0L,
)

data class ExtensionUi(
    val id: String,
    val name: String,
    val version: String,
    val builtIn: Boolean,
    val enabled: Boolean,
)

enum class EngineStatus { STARTING, READY, FAILED }

enum class Screen { BROWSER, SETTINGS, DOWNLOADS, PRIVACY, VAULT, HISTORY, BOOKMARKS }

/** The bottom sheet that is open, and which of its two lists it starts on. */
data class SheetUi(val history: Boolean = false)

data class BrowserUiState(
    val status: EngineStatus = EngineStatus.STARTING,
    val engineDetail: String = "",
    val tabs: List<BrowserTab> = emptyList(),
    val activeTabId: String? = null,
    val blockedInActiveTab: Int = 0,
    val blockedTotal: Int = 0,
    val blockingEnabled: Boolean = true,
    val screen: Screen = Screen.BROWSER,
    val searchEngine: SearchEngine = SearchEngine.GOOGLE,
    val extensions: List<ExtensionUi> = emptyList(),
    val notificationsAllowed: Boolean = false,
    val clearOnClose: Boolean = false,
    val blockScripts: Boolean = false,
    val forceDark: Boolean = false,
    val busy: Boolean = false,
    val message: String? = null,
    val groups: List<TabGroupUi> = emptyList(),
    val history: List<HistoryUi> = emptyList(),
    val closedCount: Int = 0,
    val downloads: DownloadUiState = DownloadUiState(),
    val privacy: PrivacyUi = PrivacyUi(),
    val reader: ReaderUi = ReaderUi(),
    val search: SearchUi = SearchUi(),
    val readingList: List<SavedPage> = emptyList(),
    val quotes: List<SavedQuote> = emptyList(),
    val lang: UiLang = UiLang.AR,
    val sheet: SheetUi? = null,
    val vault: VaultUi = VaultUi(),
    val historyScreen: HistoryScreenUi = HistoryScreenUi(),
    val bookmarks: BookmarksUi = BookmarksUi(),
    // First feature batch.
    val gestureBar: GestureBarConfig = GestureBarConfig(),
    val containersEnabled: Boolean = false,
    val typosquatEnabled: Boolean = true,
    val clipboardSeconds: Int = ClipboardPolicy.DEFAULT_SECONDS,
    val vaultTimeoutSeconds: Long = 60L,
    val vaultLockAvailable: Boolean = false,
    val vaultLockPrompt: Boolean = false,
    val lookalike: LookalikeUi? = null,
    // 50-features expansion.
    val splitTabId: String? = null,
    val featureSettings: FeatureSettings = FeatureSettings(),
    val sitePermissions: List<SitePermissionEntry> = emptyList(),
    val pageNotes: List<PageNote> = emptyList(),
    val currentPageNote: String = "",
    val videoSpeed: Float = 1.0f,
    val showStartScreen: Boolean = false,
    val privateLockPrompt: Boolean = false,
    val httpsWarning: HttpsWarningUi? = null,
    val qrPreview: QrPreviewUi? = null,
    val clipboardOffer: ClipboardOfferUi? = null,
) {
    val activeTab: BrowserTab? get() = tabs.firstOrNull { it.id == activeTabId }
    val splitTab: BrowserTab? get() = tabs.firstOrNull { it.id == splitTabId }
    val canGoBack: Boolean get() = activeTab?.canGoBack == true
    val canGoForward: Boolean get() = activeTab?.canGoForward == true
    val privateCount: Int get() = tabs.count { it.privateMode }
}

/** A site that looks like a trusted one, waiting for the user to say yes or no. */
data class LookalikeUi(
    val host: String,
    val looksLike: String,
    val pending: String,
)

/** Shown when HTTPS-Only catches a site that only speaks HTTP (#37). */
data class HttpsWarningUi(
    val tabId: String,
    val httpUrl: String,
    val host: String,
)

/** Domain preview before opening any scanned QR link (#14). */
data class QrPreviewUi(
    val rawText: String,
    val url: String?,
    val domain: String?,
)

/** Confirmation banner before opening a URL copied to the clipboard (#16). */
data class ClipboardOfferUi(
    val url: String,
    val domain: String,
)
