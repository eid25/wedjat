package com.eid.wedjat.ui.model

import com.eid.wedjat.core.SearchEngine

data class BrowserTab(
    val id: String,
    val url: String,
    val title: String,
    val progress: Int,
    val canGoBack: Boolean,
    val canGoForward: Boolean,
    val live: Boolean,
    val scrollY: Int = 0,
)

data class ExtensionUi(
    val id: String,
    val name: String,
    val version: String,
    val builtIn: Boolean,
    val enabled: Boolean,
)

enum class EngineStatus { STARTING, READY, FAILED }

enum class Screen { BROWSER, SETTINGS }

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
    val clearOnClose: Boolean = true,
    val blockScripts: Boolean = false,
    val forceDark: Boolean = false,
    val busy: Boolean = false,
    val message: String? = null,
) {
    val activeTab: BrowserTab? get() = tabs.firstOrNull { it.id == activeTabId }
    val canGoBack: Boolean get() = activeTab?.canGoBack == true
    val canGoForward: Boolean get() = activeTab?.canGoForward == true
}
