package com.eid.wedjat.library

/** Everything the quick menu can do. Ids are what the presenter executes. */
enum class QuickCommand(val id: String, val labelAr: String, val labelEn: String) {
    NEW_TAB("new_tab", "تبويب جديد", "New tab"),
    TABS("tabs", "التبويبات", "Tabs"),
    CLOSE_TAB("close_tab", "اقفل التبويب", "Close tab"),
    RELOAD("reload", "إعادة تحميل", "Reload"),
    HISTORY("history", "السجل", "History"),
    BOOKMARKS("bookmarks", "الإشارات", "Bookmarks"),
    DOWNLOADS("downloads", "التنزيلات", "Downloads"),
    FIND("find", "بحث في الصفحة", "Find in page"),
    READER("reader", "وضع القراءة", "Reader"),
    ZOOM("zoom", "تكبير بضغطة", "One-tap zoom"),
    VOICE("voice", "أمر صوتي", "Voice command"),
    GESTURES("gestures", "ارسم إيماءتك", "Draw a gesture"),
    SETTINGS("settings", "الإعدادات", "Settings"),
    ;

    companion object {
        fun of(id: String?): QuickCommand? = entries.firstOrNull { it.id == id }
    }
}

/** What the menu needs to know about the page before it can offer anything. */
data class QuickMenuState(
    val tabCount: Int = 1,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val voiceAvailable: Boolean = true,
    val zoomMode: Boolean = false,
)

/** One row of the menu: the command, whether it can run, and a word about it. */
data class QuickItem(val command: QuickCommand, val enabled: Boolean, val hint: String? = null)

/**
 * The quick menu behind a long press on the home button: the commands a person
 * reaches for while reading, in one place, without opening the menu button's list.
 *
 * The menu never shows a command that cannot work: closing the last tab, or the
 * reader on a page that has no article, is a dead row and is left out. Zoom and
 * voice stay visible but greyed, because seeing them is how the user learns they
 * exist.
 */
object QuickMenu {

    fun items(state: QuickMenuState, arabic: Boolean = true): List<QuickItem> {
        val items = ArrayList<QuickItem>()
        items += QuickItem(QuickCommand.NEW_TAB, true)
        items += QuickItem(QuickCommand.TABS, true, if (state.tabCount > 1) state.tabCount.toString() else null)
        if (state.tabCount > 1) items += QuickItem(QuickCommand.CLOSE_TAB, true)
        items += QuickItem(QuickCommand.RELOAD, true)
        items += QuickItem(
            QuickCommand.ZOOM,
            true,
            if (state.zoomMode) (if (arabic) "شغّال" else "on") else null,
        )
        items += QuickItem(
            QuickCommand.VOICE,
            state.voiceAvailable,
            if (state.voiceAvailable) null else (if (arabic) "مش متاح" else "unavailable"),
        )
        items += QuickItem(QuickCommand.GESTURES, true)
        items += QuickItem(QuickCommand.READER, true)
        items += QuickItem(QuickCommand.FIND, true)
        items += QuickItem(QuickCommand.HISTORY, true)
        items += QuickItem(QuickCommand.BOOKMARKS, true)
        items += QuickItem(QuickCommand.DOWNLOADS, true)
        items += QuickItem(QuickCommand.SETTINGS, true)
        return items
    }

    fun label(command: QuickCommand, arabic: Boolean): String =
        if (arabic) command.labelAr else command.labelEn
}
