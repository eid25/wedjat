package com.eid.wedjat.ui.text

/** The browser chrome speaks one language type: the app-wide enum in core. */
typealias LibraryLang = com.eid.wedjat.core.UiLang

/**
 * Every string the history screen says, in both languages, so the screen itself
 * holds no Arabic and a language switch has one place to read from.
 */
data class HistoryText(
    val title: String,
    val search: String,
    val clearAll: String,
    val clearAllQuestion: String,
    val clearAllConfirm: String,
    val cancel: String,
    val clearDay: String,
    val delete: String,
    val newTab: String,
    val empty: String,
    val emptyHint: String,
    val nothingFound: String,
    val visits: String,
    val showing: String,
)

object HistoryStrings {
    fun of(lang: LibraryLang): HistoryText = if (lang == LibraryLang.EN) en else ar

    private val ar = HistoryText(
        title = "السجل",
        search = "دوّر في السجل",
        clearAll = "امسح الكل",
        clearAllQuestion = "هيتشال السجل كله — متأكد؟",
        clearAllConfirm = "أيوه، امسح",
        cancel = "إلغاء",
        clearDay = "امسح اليوم",
        delete = "امسح",
        newTab = "تبويب جديد",
        empty = "السجل فاضي",
        emptyHint = "أي صفحة تفتحها هتتسجل هنا",
        nothingFound = "مفيش حاجة مطابقة",
        visits = "زيارة",
        showing = "معروض",
    )

    private val en = HistoryText(
        title = "History",
        search = "Search history",
        clearAll = "Clear all",
        clearAllQuestion = "This removes the whole history. Sure?",
        clearAllConfirm = "Yes, clear it",
        cancel = "Cancel",
        clearDay = "Clear day",
        delete = "Delete",
        newTab = "New tab",
        empty = "History is empty",
        emptyHint = "Every page you open lands here",
        nothingFound = "Nothing matches",
        visits = "visits",
        showing = "showing",
    )
}

/** Every string the bookmarks screen says, in both languages. */
data class BookmarksText(
    val title: String,
    val search: String,
    val all: String,
    val newFolder: String,
    val folderName: String,
    val create: String,
    val addCurrent: String,
    val removeCurrent: String,
    val empty: String,
    val emptyHint: String,
    val nothingFound: String,
    val edit: String,
    val save: String,
    val cancel: String,
    val delete: String,
    val titleLabel: String,
    val urlLabel: String,
    val folderLabel: String,
    val noFolder: String,
    val renameFolder: String,
    val deleteFolder: String,
    val export: String,
    val import: String,
    val open: String,
    val newTab: String,
    val saved: String,
)

object BookmarkStrings {
    fun of(lang: LibraryLang): BookmarksText = if (lang == LibraryLang.EN) en else ar

    private val ar = BookmarksText(
        title = "الإشارات",
        search = "دوّر في الإشارات",
        all = "الكل",
        newFolder = "مجلد جديد",
        folderName = "اسم المجلد",
        create = "كوّن",
        addCurrent = "أضف الصفحة الحالية",
        removeCurrent = "شيل الصفحة الحالية",
        empty = "مفيش إشارات",
        emptyHint = "افتح صفحة ودوس «أضف الصفحة الحالية»",
        nothingFound = "مفيش حاجة مطابقة",
        edit = "عدّل",
        save = "حفظ",
        cancel = "إلغاء",
        delete = "امسح",
        titleLabel = "الاسم",
        urlLabel = "الرابط",
        folderLabel = "المجلد",
        noFolder = "من غير مجلد",
        renameFolder = "غيّر اسم المجلد",
        deleteFolder = "امسح المجلد",
        export = "صدّر",
        import = "استورد",
        open = "افتح",
        newTab = "تبويب جديد",
        saved = "إشارة",
    )

    private val en = BookmarksText(
        title = "Bookmarks",
        search = "Search bookmarks",
        all = "All",
        newFolder = "New folder",
        folderName = "Folder name",
        create = "Create",
        addCurrent = "Bookmark this page",
        removeCurrent = "Remove this page",
        empty = "No bookmarks",
        emptyHint = "Open a page and tap “Bookmark this page”",
        nothingFound = "Nothing matches",
        edit = "Edit",
        save = "Save",
        cancel = "Cancel",
        delete = "Delete",
        titleLabel = "Name",
        urlLabel = "Address",
        folderLabel = "Folder",
        noFolder = "No folder",
        renameFolder = "Rename folder",
        deleteFolder = "Delete folder",
        export = "Export",
        import = "Import",
        open = "Open",
        newTab = "New tab",
        saved = "bookmarks",
    )
}
