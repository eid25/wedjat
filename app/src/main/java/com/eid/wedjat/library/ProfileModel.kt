package com.eid.wedjat.library

import org.json.JSONArray
import org.json.JSONObject

/**
 * Separate browsing profiles (Personal / Work / Custom) with isolated Gecko context prefixes.
 */
data class BrowsingProfile(
    val id: String,
    val name: String,
    val colorIndex: Int = 0,
)

object ProfileModel {

    const val DEFAULT_PROFILE_ID = "personal"
    const val WORK_PROFILE_ID = "work"

    val defaults: List<BrowsingProfile> = listOf(
        BrowsingProfile(DEFAULT_PROFILE_ID, "شخصي", 0),
        BrowsingProfile(WORK_PROFILE_ID, "عمل", 1),
    )

    fun contextPrefix(profileId: String, privateMode: Boolean): String =
        if (privateMode) "private_${profileId.ifBlank { DEFAULT_PROFILE_ID }}"
        else "prof_${profileId.ifBlank { DEFAULT_PROFILE_ID }}"

    fun create(existing: List<BrowsingProfile>, name: String): Pair<List<BrowsingProfile>, BrowsingProfile> {
        val clean = name.trim().ifEmpty { "ملف ${existing.size + 1}" }
        val id = "p_${System.currentTimeMillis()}_${existing.size}"
        val profile = BrowsingProfile(id, clean, existing.size % 6)
        return (existing + profile) to profile
    }

    fun remove(existing: List<BrowsingProfile>, id: String): List<BrowsingProfile> {
        if (id == DEFAULT_PROFILE_ID) return existing
        return existing.filterNot { it.id == id }.ifEmpty { defaults }
    }

    fun toJson(list: List<BrowsingProfile>): String {
        val arr = JSONArray()
        list.forEach { p ->
            arr.put(JSONObject().put("id", p.id).put("name", p.name).put("color", p.colorIndex))
        }
        return arr.toString()
    }

    fun fromJson(raw: String?): List<BrowsingProfile> {
        if (raw.isNullOrBlank()) return defaults
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id").trim()
                    val name = o.optString("name").trim()
                    val color = o.optInt("color", 0)
                    if (id.isNotEmpty() && name.isNotEmpty()) add(BrowsingProfile(id, name, color))
                }
            }.ifEmpty { defaults }
        }.getOrDefault(defaults)
    }
}
