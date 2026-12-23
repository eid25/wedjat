package com.eid.wedjat.engine

import com.eid.wedjat.library.BookmarkStore
import com.eid.wedjat.library.EncryptedTransfer
import com.eid.wedjat.library.HistoryItem
import com.eid.wedjat.library.HistoryStore
import org.json.JSONArray
import org.json.JSONObject

/**
 * Optional end-to-end encrypted sync package for open tabs, bookmarks, and recent history (#46).
 * Uses user passphrase via [EncryptedTransfer] (PBKDF2-HMAC-SHA256 + AES-256-GCM).
 */
class SyncManager(
    private val tabs: TabManager,
    private val bookmarks: BookmarkStore,
    private val history: HistoryStore,
) {

    data class SyncResult(
        val tabsImported: Int,
        val bookmarksImported: Int,
        val historyImported: Int,
    )

    fun exportEncrypted(passphrase: String): String {
        val root = JSONObject()
        root.put("type", "wedjat-sync")
        root.put("version", 1)
        root.put("exportedAt", System.currentTimeMillis())

        val tabsArr = JSONArray()
        tabs.tabs.value
            .filter { !it.privateMode && (it.url.startsWith("http://") || it.url.startsWith("https://")) }
            .forEach { t ->
                tabsArr.put(JSONObject().put("url", t.url).put("title", t.title))
            }
        root.put("tabs", tabsArr)

        val bmArr = JSONArray()
        bookmarks.bookmarks("").forEach { b ->
            bmArr.put(JSONObject().put("url", b.url).put("title", b.title))
        }
        root.put("bookmarks", bmArr)

        val histArr = JSONArray()
        history.recent(200).forEach { h ->
            histArr.put(
                JSONObject()
                    .put("url", h.url)
                    .put("title", h.title)
                    .put("at", h.visitedAt),
            )
        }
        root.put("history", histArr)

        return EncryptedTransfer.encrypt(root.toString(), passphrase)
    }

    fun importEncrypted(token: String, passphrase: String): SyncResult? {
        val plain = EncryptedTransfer.decrypt(token, passphrase) ?: return null
        val root = runCatching { JSONObject(plain) }.getOrNull() ?: return null
        if (root.optString("type") != "wedjat-sync") return null

        var tabsCount = 0
        val existingUrls = tabs.tabs.value.map { it.url }.toSet()
        val tabsArr = root.optJSONArray("tabs") ?: JSONArray()
        for (i in 0 until tabsArr.length()) {
            val o = tabsArr.optJSONObject(i) ?: continue
            val url = o.optString("url").trim()
            if ((url.startsWith("http://") || url.startsWith("https://")) && url !in existingUrls) {
                tabs.newTab(url = url, background = true)
                tabsCount++
            }
        }

        var bmCount = 0
        val bmArr = root.optJSONArray("bookmarks") ?: JSONArray()
        for (i in 0 until bmArr.length()) {
            val o = bmArr.optJSONObject(i) ?: continue
            val url = o.optString("url").trim()
            val title = o.optString("title").trim()
            if ((url.startsWith("http://") || url.startsWith("https://")) && !bookmarks.isBookmarked(url)) {
                bookmarks.add(url, title.ifEmpty { url }, null)
                bmCount++
            }
        }

        val histItems = buildList {
            val histArr = root.optJSONArray("history") ?: JSONArray()
            for (i in 0 until histArr.length()) {
                val o = histArr.optJSONObject(i) ?: continue
                val url = o.optString("url").trim()
                if (url.startsWith("http://") || url.startsWith("https://")) {
                    add(HistoryItem(url = url, title = o.optString("title"), visitedAt = o.optLong("at", System.currentTimeMillis())))
                }
            }
        }
        val histCount = if (histItems.isNotEmpty()) history.import(histItems) else 0
        tabs.reloadHistory()

        return SyncResult(tabsCount, bmCount, histCount)
    }
}
