package com.eid.wedjat.ui.a11y

import com.eid.wedjat.core.UiLang

/**
 * Every name TalkBack speaks that is not already written on the screen.
 *
 * A control that shows words (a pill, a row, a menu item) takes its name from the
 * words themselves, so it needs nothing here. A control that shows a drawing (an
 * arrow, a cross, a counter) has no words of its own, and this is where its name
 * lives, in both languages, with the number of values each one takes.
 *
 * `A11yStringsTest` fails if a key is missing a language, if the two languages are
 * the same words, or if a template asks for a different number of values than its
 * [A11yKey.arity].
 */
enum class A11yKey(val arity: Int) {
    BACK(0),
    FORWARD(0),
    RELOAD(0),
    MENU(0),
    TABS(1),
    BLOCKED(1),
    BLOCKING_ON(0),
    BLOCKING_OFF(0),
    ADDRESS(1),
    CLOSE(0),
    CLOSE_SHEET(0),
    NEW_TAB(0),
    CLOSE_TAB(1),
    SELECT_TAB(1),
    PIN_TAB(1),
    UNPIN_TAB(1),
    TAB_GROUP(1),
    RENAME_GROUP(0),
    SHARE_GROUP(0),
    CLOSE_GROUP(0),
    SEARCH_TABS(0),
    SEARCH_HISTORY(0),
    CLEAR_HISTORY(0),
    SEARCH_FIELD(0),
    SEARCH_CLOSE(0),
    SEARCH_CLEAR(0),
    SEARCH_REMOVE(1),
    SUGGESTIONS_TOGGLE(0),
    FIND_FIELD(0),
    FIND_PREVIOUS(0),
    FIND_NEXT(0),
    FIND_CLOSE(0),
    READER_CLOSE(0),
    READER_SETTINGS(0),
    READER_READ(0),
    READER_TRANSLATE(0),
    READER_BOOKMARK(0),
    READER_SHARE(0),
    READER_REMOVE_PAGE(0),
    READER_REMOVE_QUOTE(0),
    DOWNLOADS_CLOSE(0),
    DOWNLOAD_PAUSE(1),
    DOWNLOAD_RESUME(1),
    DOWNLOAD_RETRY(1),
    DOWNLOAD_DELETE(1),
    DOWNLOAD_OPEN(1),
    DOWNLOAD_FOLDER(0),
    BACKUP_PASSWORD(0),
    PAGE_ACTIONS(0),
    SETTINGS_CLOSE(0),
    HISTORY_CLOSE(0),
    BOOKMARKS_CLOSE(0),
    VAULT_CLOSE(0),
    VAULT_REVEAL(1),
    VAULT_HIDE(1),
    VAULT_COPY(1),
    VAULT_DELETE(1),
    VAULT_FILL(1),
    PRIVACY_CLOSE(0),
    IMAGE_SEARCH_CLOSE(0),
    MESSAGE_DISMISS(0),
    LOOKALIKE_BACK(0),
    LOOKALIKE_CONTINUE(0),
    EXTENSION_ALLOW(1),
    EXTENSION_DENY(1),
    EXTENSION_REMOVE(1),
    EXTENSION_TOGGLE(1),
    LANGUAGE(2),
    ENGINE(2),
    GESTURE_BAR(3),
    PAGE_PROGRESS(1),
    ON(0),
    OFF(0),
    SELECTED(0),
    NOT_SELECTED(0),
    ;

    /** True when the template takes values (`%s`). */
    val takesValues: Boolean get() = arity > 0
}

class A11yStrings private constructor(private val lang: UiLang) {

    private val table: Map<A11yKey, String> = if (lang == UiLang.EN) en else ar

    val language: UiLang get() = lang

    /**
     * The name for [key], with its values filled in. The number of values is part
     * of the key, so a template and its caller cannot drift apart silently.
     */
    fun get(key: A11yKey, vararg args: Any): String {
        require(args.size == key.arity) {
            "${key.name} takes ${key.arity} values, got ${args.size}"
        }
        val template = table.getValue(key)
        val out = StringBuilder(template.length + 16)
        var index = 0
        var arg = 0
        while (index < template.length) {
            if (template.startsWith("%s", index)) {
                out.append(args[arg])
                arg++
                index += 2
            } else {
                out.append(template[index])
                index++
            }
        }
        return out.toString()
    }

    /** "الحجب شغّال" / "Blocking is on" as one phrase, for a switch. */
    fun state(label: String, on: Boolean): String = "$label — ${get(if (on) A11yKey.ON else A11yKey.OFF)}"

    /** "عربي، مختار" — a chip that can be picked, saying whether it is. */
    fun chip(label: String, selected: Boolean): String =
        "$label — ${get(if (selected) A11yKey.SELECTED else A11yKey.NOT_SELECTED)}"

    companion object {
        private val arabic = A11yStrings(UiLang.AR)
        private val english = A11yStrings(UiLang.EN)

        fun of(lang: UiLang): A11yStrings = if (lang == UiLang.EN) english else arabic

        /** Every template, for the coverage test. */
        fun templates(lang: UiLang): Map<A11yKey, String> =
            if (lang == UiLang.EN) en else ar
    }
}

private val ar: Map<A11yKey, String> = mapOf(
    A11yKey.BACK to "رجوع",
    A11yKey.FORWARD to "تقدّم",
    A11yKey.RELOAD to "إعادة تحميل",
    A11yKey.MENU to "القائمة",
    A11yKey.TABS to "التبويبات، %s",
    A11yKey.BLOCKED to "محجوب في الصفحة، %s طلب",
    A11yKey.BLOCKING_ON to "الحجب شغّال — اضغط تقفله",
    A11yKey.BLOCKING_OFF to "الحجب مقفول — اضغط تشغّله",
    A11yKey.ADDRESS to "العنوان، %s — اضغط تكتب عنوان",
    A11yKey.CLOSE to "إغلاق",
    A11yKey.CLOSE_SHEET to "إغلاق اللوحة",
    A11yKey.NEW_TAB to "تبويب جديد",
    A11yKey.CLOSE_TAB to "اقفل تبويب %s",
    A11yKey.SELECT_TAB to "افتح تبويب %s",
    A11yKey.PIN_TAB to "ثبّت %s",
    A11yKey.UNPIN_TAB to "شيل تثبيت %s",
    A11yKey.TAB_GROUP to "مجموعة تبويب %s",
    A11yKey.RENAME_GROUP to "غيّر اسم المجموعة",
    A11yKey.SHARE_GROUP to "شارك المجموعة",
    A11yKey.CLOSE_GROUP to "اقفل المجموعة",
    A11yKey.SEARCH_TABS to "ابحث في التبويبات",
    A11yKey.SEARCH_HISTORY to "ابحث في السجل",
    A11yKey.CLEAR_HISTORY to "امسح السجل",
    A11yKey.SEARCH_FIELD to "خانة البحث",
    A11yKey.SEARCH_CLOSE to "إغلاق البحث",
    A11yKey.SEARCH_CLEAR to "امسح اللي مكتوب",
    A11yKey.SEARCH_REMOVE to "شيل %s من الاقتراحات",
    A11yKey.SUGGESTIONS_TOGGLE to "اقتراحات البحث",
    A11yKey.FIND_FIELD to "ابحث في الصفحة",
    A11yKey.FIND_PREVIOUS to "النتيجة اللي قبل",
    A11yKey.FIND_NEXT to "النتيجة اللي بعد",
    A11yKey.FIND_CLOSE to "إغلاق البحث في الصفحة",
    A11yKey.READER_CLOSE to "إغلاق وضع القراءة",
    A11yKey.READER_SETTINGS to "إعدادات القراءة",
    A11yKey.READER_READ to "اقرا الصفحة بصوت عالي",
    A11yKey.READER_TRANSLATE to "ترجم الصفحة",
    A11yKey.READER_BOOKMARK to "احفظ في قائمة القراءة",
    A11yKey.READER_SHARE to "شارك الصفحة",
    A11yKey.READER_REMOVE_PAGE to "شيل الصفحة من قائمة القراءة",
    A11yKey.READER_REMOVE_QUOTE to "شيل الاقتباس",
    A11yKey.DOWNLOADS_CLOSE to "إغلاق التنزيلات",
    A11yKey.DOWNLOAD_PAUSE to "وقّف تنزيل %s",
    A11yKey.DOWNLOAD_RESUME to "كمّل تنزيل %s",
    A11yKey.DOWNLOAD_RETRY to "حاول تنزيل %s تاني",
    A11yKey.DOWNLOAD_DELETE to "امسح %s",
    A11yKey.DOWNLOAD_OPEN to "افتح %s",
    A11yKey.DOWNLOAD_FOLDER to "مجلد التنزيل",
    A11yKey.BACKUP_PASSWORD to "كلمة سر النسخة الاحتياطية",
    A11yKey.PAGE_ACTIONS to "إجراءات على الصفحة الحالية",
    A11yKey.SETTINGS_CLOSE to "إغلاق الإعدادات",
    A11yKey.HISTORY_CLOSE to "إغلاق السجل",
    A11yKey.BOOKMARKS_CLOSE to "إغلاق الإشارات",
    A11yKey.VAULT_CLOSE to "إغلاق الخزنة",
    A11yKey.VAULT_REVEAL to "اظهر كلمة سر %s",
    A11yKey.VAULT_HIDE to "خبّي كلمة سر %s",
    A11yKey.VAULT_COPY to "انسخ %s",
    A11yKey.VAULT_DELETE to "امسح %s",
    A11yKey.VAULT_FILL to "املا بيانات %s",
    A11yKey.PRIVACY_CLOSE to "إغلاق الخصوصية",
    A11yKey.IMAGE_SEARCH_CLOSE to "إغلاق البحث بالصورة",
    A11yKey.MESSAGE_DISMISS to "اقفل الرسالة",
    A11yKey.LOOKALIKE_BACK to "رجوع — متفتحش الموقع",
    A11yKey.LOOKALIKE_CONTINUE to "افتح الموقع على أي حال",
    A11yKey.EXTENSION_ALLOW to "اسمح بتركيب %s",
    A11yKey.EXTENSION_DENY to "متسمحش بتركيب %s",
    A11yKey.EXTENSION_REMOVE to "شيل إضافة %s",
    A11yKey.EXTENSION_TOGGLE to "تشغيل إضافة %s",
    A11yKey.LANGUAGE to "اللغة %s، %s",
    A11yKey.ENGINE to "محرك البحث %s، %s",
    A11yKey.GESTURE_BAR to "شريط الإيماءات: اسحب يمين %s، اضغط %s، اسحب شمال %s",
    A11yKey.PAGE_PROGRESS to "الصفحة بتتحمّل، %s في المية",
    A11yKey.ON to "شغّال",
    A11yKey.OFF to "مقفول",
    A11yKey.SELECTED to "مختار",
    A11yKey.NOT_SELECTED to "مش مختار",
)

private val en: Map<A11yKey, String> = mapOf(
    A11yKey.BACK to "Back",
    A11yKey.FORWARD to "Forward",
    A11yKey.RELOAD to "Reload",
    A11yKey.MENU to "Menu",
    A11yKey.TABS to "Tabs, %s",
    A11yKey.BLOCKED to "Blocked on this page, %s requests",
    A11yKey.BLOCKING_ON to "Blocking is on, tap to turn it off",
    A11yKey.BLOCKING_OFF to "Blocking is off, tap to turn it on",
    A11yKey.ADDRESS to "Address, %s, tap to type a new one",
    A11yKey.CLOSE to "Close",
    A11yKey.CLOSE_SHEET to "Close the sheet",
    A11yKey.NEW_TAB to "New tab",
    A11yKey.CLOSE_TAB to "Close tab %s",
    A11yKey.SELECT_TAB to "Open tab %s",
    A11yKey.PIN_TAB to "Pin %s",
    A11yKey.UNPIN_TAB to "Unpin %s",
    A11yKey.TAB_GROUP to "Group of tab %s",
    A11yKey.RENAME_GROUP to "Rename the group",
    A11yKey.SHARE_GROUP to "Share the group",
    A11yKey.CLOSE_GROUP to "Close the group",
    A11yKey.SEARCH_TABS to "Search tabs",
    A11yKey.SEARCH_HISTORY to "Search history",
    A11yKey.CLEAR_HISTORY to "Clear history",
    A11yKey.SEARCH_FIELD to "Search field",
    A11yKey.SEARCH_CLOSE to "Close search",
    A11yKey.SEARCH_CLEAR to "Clear what is typed",
    A11yKey.SEARCH_REMOVE to "Remove %s from suggestions",
    A11yKey.SUGGESTIONS_TOGGLE to "Search suggestions",
    A11yKey.FIND_FIELD to "Find on page",
    A11yKey.FIND_PREVIOUS to "Previous match",
    A11yKey.FIND_NEXT to "Next match",
    A11yKey.FIND_CLOSE to "Close find on page",
    A11yKey.READER_CLOSE to "Close reader",
    A11yKey.READER_SETTINGS to "Reader settings",
    A11yKey.READER_READ to "Read the page aloud",
    A11yKey.READER_TRANSLATE to "Translate the page",
    A11yKey.READER_BOOKMARK to "Save to the reading list",
    A11yKey.READER_SHARE to "Share the page",
    A11yKey.READER_REMOVE_PAGE to "Remove the page from the reading list",
    A11yKey.READER_REMOVE_QUOTE to "Remove the quote",
    A11yKey.DOWNLOADS_CLOSE to "Close downloads",
    A11yKey.DOWNLOAD_PAUSE to "Pause %s",
    A11yKey.DOWNLOAD_RESUME to "Resume %s",
    A11yKey.DOWNLOAD_RETRY to "Retry %s",
    A11yKey.DOWNLOAD_DELETE to "Delete %s",
    A11yKey.DOWNLOAD_OPEN to "Open %s",
    A11yKey.DOWNLOAD_FOLDER to "Download folder",
    A11yKey.BACKUP_PASSWORD to "Backup password",
    A11yKey.PAGE_ACTIONS to "Actions for the current page",
    A11yKey.SETTINGS_CLOSE to "Close settings",
    A11yKey.HISTORY_CLOSE to "Close history",
    A11yKey.BOOKMARKS_CLOSE to "Close bookmarks",
    A11yKey.VAULT_CLOSE to "Close the vault",
    A11yKey.VAULT_REVEAL to "Show the password for %s",
    A11yKey.VAULT_HIDE to "Hide the password for %s",
    A11yKey.VAULT_COPY to "Copy %s",
    A11yKey.VAULT_DELETE to "Delete %s",
    A11yKey.VAULT_FILL to "Fill the details for %s",
    A11yKey.PRIVACY_CLOSE to "Close privacy",
    A11yKey.IMAGE_SEARCH_CLOSE to "Close image search",
    A11yKey.MESSAGE_DISMISS to "Dismiss the message",
    A11yKey.LOOKALIKE_BACK to "Go back, do not open the site",
    A11yKey.LOOKALIKE_CONTINUE to "Open the site anyway",
    A11yKey.EXTENSION_ALLOW to "Allow installing %s",
    A11yKey.EXTENSION_DENY to "Do not install %s",
    A11yKey.EXTENSION_REMOVE to "Remove the extension %s",
    A11yKey.EXTENSION_TOGGLE to "Turn the extension %s on or off",
    A11yKey.LANGUAGE to "Language %s, %s",
    A11yKey.ENGINE to "Search engine %s, %s",
    A11yKey.GESTURE_BAR to "Gesture bar: swipe right %s, tap %s, swipe left %s",
    A11yKey.PAGE_PROGRESS to "Page loading, %s percent",
    A11yKey.ON to "on",
    A11yKey.OFF to "off",
    A11yKey.SELECTED to "selected",
    A11yKey.NOT_SELECTED to "not selected",
)
