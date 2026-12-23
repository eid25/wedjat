package com.eid.wedjat.library

/**
 * Burn tabs (feature 20): a tab that keeps its own storage and loses all of it when it
 * closes.
 *
 * The isolation is the same trick the containers use — a context id GeckoView keeps
 * apart — and the tab's id makes the context unique, so a burn tab never shares a jar
 * with another burn tab or with the ordinary browser.
 *
 * A burn tab that is open when the process dies leaves its jar behind. The ids are
 * written down as they are opened and struck off when the tab is wiped, so the next
 * launch can find and empty whatever was left.
 */
object BurnTabs {

    const val PREFIX = "burn:"

    fun contextId(tabId: String): String = PREFIX + tabId

    fun isBurn(contextId: String?): Boolean = contextId?.startsWith(PREFIX) == true

    /** The tab id a burn context belongs to, or null when it is not a burn context. */
    fun tabIdOf(contextId: String?): String? {
        if (!isBurn(contextId)) return null
        return contextId!!.removePrefix(PREFIX).takeIf { it.isNotBlank() }
    }

    /** Reads the stored list. Anything that is not a burn context is dropped. */
    fun parse(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(';')
            .map { it.trim() }
            .filter { isBurn(it) && tabIdOf(it) != null }
            .distinct()
    }

    fun serialize(ids: List<String>): String = ids.filter { isBurn(it) }.distinct().joinToString(";")

    fun add(ids: List<String>, id: String): List<String> {
        if (!isBurn(id)) return ids
        return if (id in ids) ids else ids + id
    }

    fun remove(ids: List<String>, id: String): List<String> = ids.filterNot { it == id }
}
