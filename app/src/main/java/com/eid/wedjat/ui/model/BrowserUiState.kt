package com.eid.wedjat.ui.model

/**
 * The entire contract between the engine and the UI.
 * Nothing in this file imports GeckoView: a skin can be written against it alone.
 */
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

enum class EngineStatus { STARTING, READY, FAILED }

data class BrowserUiState(
    val status: EngineStatus = EngineStatus.STARTING,
    val engineDetail: String = "",
    val tabs: List<BrowserTab> = emptyList(),
    val activeTabId: String? = null,
    val blockedInActiveTab: Int = 0,
    val blockedTotal: Int = 0,
    /** True once uBlock Origin is installed and reporting. */
    val blockingEnabled: Boolean = false,
) {
    val activeTab: BrowserTab? get() = tabs.firstOrNull { it.id == activeTabId }
    val canGoBack: Boolean get() = activeTab?.canGoBack == true
    val canGoForward: Boolean get() = activeTab?.canGoForward == true
    val hasTabs: Boolean get() = tabs.isNotEmpty()
}
