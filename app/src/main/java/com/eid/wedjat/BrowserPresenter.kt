package com.eid.wedjat

import com.eid.wedjat.engine.AdBlockCounter
import com.eid.wedjat.engine.TabManager
import com.eid.wedjat.ui.BrowserActions
import com.eid.wedjat.ui.model.BrowserTab
import com.eid.wedjat.ui.model.BrowserUiState
import com.eid.wedjat.ui.model.EngineStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/**
 * Glue between the engine and any skin. The skin only ever sees [state]
 * and [BrowserActions]; it never touches a GeckoSession.
 */
class BrowserPresenter(
    private val tabs: TabManager,
    counter: AdBlockCounter,
    boot: StateFlow<Boot>,
    scope: CoroutineScope,
) : BrowserActions {

    val state: StateFlow<BrowserUiState> = combine(
        tabs.tabs,
        tabs.activeId,
        counter.perTab,
        counter.total,
        boot,
    ) { list, activeId, perTab, total, bootState ->
        BrowserUiState(
            status = when (bootState) {
                Boot.Starting -> EngineStatus.STARTING
                is Boot.Ready -> EngineStatus.READY
                is Boot.Failed -> EngineStatus.FAILED
            },
            engineDetail = when (bootState) {
                Boot.Starting -> "starting engine…"
                is Boot.Ready -> "uBlock ${bootState.ublockVersion}"
                is Boot.Failed -> bootState.message
            },
            tabs = list.map {
                BrowserTab(
                    id = it.id,
                    url = it.url,
                    title = it.title,
                    progress = it.progress,
                    canGoBack = it.canGoBack,
                    canGoForward = it.canGoForward,
                    live = it.live,
                    scrollY = it.scrollY,
                )
            },
            activeTabId = activeId,
            blockedInActiveTab = perTab[activeId] ?: 0,
            blockedTotal = total,
            blockingEnabled = bootState is Boot.Ready,
        )
    }.stateIn(scope, SharingStarted.Eagerly, BrowserUiState())

    private val activeId get() = tabs.activeId.value

    override fun navigate(input: String) = activeId?.let { tabs.navigate(it, input) } ?: Unit
    override fun back() = activeId?.let { tabs.goBack(it) } ?: Unit
    override fun forward() = activeId?.let { tabs.goForward(it) } ?: Unit
    override fun reload() = activeId?.let { tabs.reload(it) } ?: Unit
    override fun newTab() { tabs.newTab() }
    override fun selectTab(tabId: String) = tabs.select(tabId)
    override fun closeTab(tabId: String) = tabs.close(tabId)
}
