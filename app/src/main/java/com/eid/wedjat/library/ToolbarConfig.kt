package com.eid.wedjat.library

import org.json.JSONArray

/**
 * Configurable quick-action buttons shown on the bottom floating capsule toolbar.
 */
enum class ToolbarAction(val id: String, val labelAr: String, val labelEn: String) {
    BACK("back", "رجوع", "Back"),
    FORWARD("forward", "تقدم", "Forward"),
    HOME("home", "البداية", "Home"),
    SEARCH("search", "بحث", "Search"),
    TABS("tabs", "التبويبات", "Tabs"),
    BOOKMARKS("bookmarks", "المفضلة", "Bookmarks"),
    SHARE("share", "مشاركة", "Share"),
    PRIVATE("private", "خاص", "Private"),
    READER("reader", "قراءة", "Reader"),
    QR("qr", "QR", "QR"),
    SPLIT("split", "تقسيم", "Split"),
    NOTES("notes", "ملاحظة", "Notes"),
    MENU("menu", "القائمة", "Menu");

    companion object {
        fun fromId(id: String): ToolbarAction? = entries.firstOrNull { it.id == id }
    }
}

object ToolbarConfig {

    val defaultActions: List<ToolbarAction> = listOf(
        ToolbarAction.BACK,
        ToolbarAction.HOME,
        ToolbarAction.TABS,
        ToolbarAction.MENU,
    )

    const val MIN_ACTIONS = 2
    const val MAX_ACTIONS = 6

    fun normalize(actions: List<ToolbarAction>): List<ToolbarAction> {
        val unique = actions.distinct().take(MAX_ACTIONS)
        return if (unique.size >= MIN_ACTIONS) unique else defaultActions
    }

    fun toggle(current: List<ToolbarAction>, action: ToolbarAction): List<ToolbarAction> {
        return if (action in current) {
            if (current.size <= MIN_ACTIONS) current else current.filterNot { it == action }
        } else {
            if (current.size >= MAX_ACTIONS) current.drop(1) + action else current + action
        }
    }

    fun move(current: List<ToolbarAction>, action: ToolbarAction, delta: Int): List<ToolbarAction> {
        val idx = current.indexOf(action)
        if (idx < 0) return current
        val target = (idx + delta).coerceIn(0, current.lastIndex)
        if (target == idx) return current
        val mutable = current.toMutableList()
        mutable.removeAt(idx)
        mutable.add(target, action)
        return mutable
    }

    fun toJson(actions: List<ToolbarAction>): String {
        val arr = JSONArray()
        normalize(actions).forEach { arr.put(it.id) }
        return arr.toString()
    }

    fun fromJson(raw: String?): List<ToolbarAction> {
        if (raw.isNullOrBlank()) return defaultActions
        return runCatching {
            val arr = JSONArray(raw)
            val parsed = (0 until arr.length()).mapNotNull { ToolbarAction.fromId(arr.optString(it)) }
            normalize(parsed)
        }.getOrDefault(defaultActions)
    }
}
