package com.eid.wedjat.ui.model

import com.eid.wedjat.core.UiLang

/**
 * What the history screen shows. Built in the presenter from the library, so the
 * screen itself never touches storage and the day labels are already in the
 * chosen language.
 */
data class HistoryRow(
    val id: Long,
    val url: String,
    val title: String,
    val host: String,
    val visitedAt: Long,
    val time: String,
    val dayStart: Long,
)

data class HistoryDayUi(
    val dayStart: Long,
    val label: String,
    val rows: List<HistoryRow>,
)

data class HistoryScreenUi(
    val query: String = "",
    val days: List<HistoryDayUi> = emptyList(),
    val total: Int = 0,
    val shown: Int = 0,
    val loading: Boolean = false,
    val confirmingClearAll: Boolean = false,
    val message: String? = null,
    val lang: UiLang = UiLang.AR,
) {
    val isEmpty: Boolean get() = days.isEmpty()
}

/** One saved page on the bookmarks screen. */
data class BookmarkRow(
    val id: Long,
    val url: String,
    val title: String,
    val host: String,
    val folderId: Long?,
    val folderName: String,
)

data class BookmarkFolderRow(val id: Long, val name: String, val count: Int)

data class BookmarksUi(
    val query: String = "",
    val folders: List<BookmarkFolderRow> = emptyList(),
    val selectedFolderId: Long? = null,
    val rows: List<BookmarkRow> = emptyList(),
    val total: Int = 0,
    val currentUrl: String = "",
    val currentTitle: String = "",
    val currentIsBookmarked: Boolean = false,
    val message: String? = null,
    val lang: UiLang = UiLang.AR,
) {
    val isEmpty: Boolean get() = rows.isEmpty()
}
