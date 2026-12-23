package com.eid.wedjat.ui.model

import com.eid.wedjat.core.UiLang

/** What a download is doing, as the downloads screen sees it. */
enum class DownloadRowState { RUNNING, PAUSED, DONE, FAILED, CANCELED }

enum class DownloadKind { FILE, PAGE, PDF }

/**
 * One line on the downloads screen. Pure data: the engine's DownloadItem is
 * mapped into this so no screen ever holds a GeckoView type or a transfer handle.
 */
data class DownloadRow(
    val id: String,
    val name: String,
    val host: String,
    val state: DownloadRowState,
    val bytes: Long,
    val total: Long,
    val kind: DownloadKind = DownloadKind.FILE,
    val error: String? = null,
    val saved: Boolean = false,
    val folder: String = "Wedjat",
    val tags: List<String> = emptyList(),
) {
    /** 0..100, or -1 while the size is unknown. */
    val percent: Int
        get() = if (total > 0) ((bytes * 100) / total).toInt().coerceIn(0, 100) else -1

    val active: Boolean get() = state == DownloadRowState.RUNNING
    val stopped: Boolean get() = state == DownloadRowState.PAUSED || state == DownloadRowState.FAILED
}

data class DownloadUiState(
    val rows: List<DownloadRow> = emptyList(),
    val folder: String = "Wedjat",
    val pageUrl: String = "",
    val message: String? = null,
    val lang: UiLang = UiLang.AR,
) {
    val running: List<DownloadRow> get() = rows.filter { it.active }
    val stopped: List<DownloadRow> get() = rows.filter { it.stopped }
    val finished: List<DownloadRow> get() = rows.filter { it.state == DownloadRowState.DONE }

    /** Page actions only make sense while a page is open. */
    val hasPage: Boolean get() = pageUrl.startsWith("http")

    val count: Int get() = rows.count { it.state != DownloadRowState.CANCELED }
}
