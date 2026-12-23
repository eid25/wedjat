package com.eid.wedjat.ui.model

import com.eid.wedjat.core.SearchEngine
import com.eid.wedjat.library.ClipboardPolicy
import com.eid.wedjat.library.GestureBarConfig
import com.eid.wedjat.core.UiLang
import com.eid.wedjat.engine.ReaderUi
import com.eid.wedjat.engine.SavedPage
import com.eid.wedjat.engine.SavedQuote
import com.eid.wedjat.engine.SearchUi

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
    /** A burn tab: its own jar, emptied when it closes. */
    val burn: Boolean = false,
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
    // Fourth feature batch.
    val smartBack: Boolean = true,
    val oneHanded: Boolean = false,
    val haptics: Boolean = true,
    val containerBadge: ContainerUi? = null,
) {
    val activeTab: BrowserTab? get() = tabs.firstOrNull { it.id == activeTabId }
    val canGoBack: Boolean get() = activeTab?.canGoBack == true
    val canGoForward: Boolean get() = activeTab?.canGoForward == true
}

/** The jar the current page is in, as the address capsule shows it. */
data class ContainerUi(val key: String, val label: String, val colorIndex: Int)

/** A site that looks like a trusted one, waiting for the user to say yes or no. */
data class LookalikeUi(
    val host: String,
    val looksLike: String,
    val pending: String,
)
