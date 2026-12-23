package com.eid.wedjat.library

/**
 * The commands the quick panel offers. Each one is a thing the browser can already do;
 * the panel only puts them one tap away from wherever the thumb is.
 */
enum class Command(val id: String, val label: String, val needsPage: Boolean) {
    NEW_TAB("new_tab", "تاب جديد", false),
    RELOAD("reload", "تحميل الصفحة", true),
    CLOSE_TAB("close_tab", "اقفل التاب", true),
    BACK("back", "رجوع", true),
    FORWARD("forward", "تقدّم", true),
    TABS("tabs", "التابات", false),
    HISTORY("history", "السجل", false),
    BOOKMARKS("bookmarks", "الإشارات", false),
    DOWNLOADS("downloads", "التنزيلات", false),
    FIND("find", "بحث في الصفحة", true),
    PRIVACY("privacy", "الخصوصية", false),
    SETTINGS("settings", "الإعدادات", false),
    ;

    companion object {
        fun of(id: String?): Command? = entries.firstOrNull { it.id == id }
    }
}

/**
 * Which commands the panel may show right now: nothing that needs a page when there is
 * no page, and no back or forward when the page has nowhere to go.
 */
object Commands {

    fun available(
        hasPage: Boolean,
        canGoBack: Boolean,
        canGoForward: Boolean,
    ): List<Command> = Command.entries.filter { command ->
        when {
            command.needsPage && !hasPage -> false
            command == Command.BACK && !canGoBack -> false
            command == Command.FORWARD && !canGoForward -> false
            else -> true
        }
    }
}
