package com.eid.wedjat.library

import org.json.JSONArray
import org.json.JSONObject

enum class SitePermissionKind(val id: String, val labelAr: String, val labelEn: String) {
    NOTIFICATIONS("notifications", "الإشعارات", "Notifications"),
    LOCATION("location", "الموقع الجغرافي", "Location"),
    CAMERA("camera", "الكاميرا", "Camera"),
    MICROPHONE("microphone", "الميكروفون", "Microphone"),
    AUTOPLAY("autoplay", "التشغيل التلقائي", "Autoplay"),
    POPUPS("popups", "النوافذ المنبثقة", "Pop-ups");

    companion object {
        fun fromId(id: String): SitePermissionKind? = entries.firstOrNull { it.id == id }
    }
}

enum class PermissionDecision(val id: String, val labelAr: String, val labelEn: String) {
    ALLOW("allow", "سماح", "Allow"),
    BLOCK("block", "حظر", "Block"),
    ASK("ask", "اسأل دائماً", "Ask");

    companion object {
        fun fromId(id: String): PermissionDecision =
            entries.firstOrNull { it.id == id } ?: ASK
    }
}

data class SitePermissionEntry(
    val host: String,
    val kind: SitePermissionKind,
    val decision: PermissionDecision,
    /** Epoch ms when a temporary permission expires, or null for permanent. */
    val expiresAt: Long? = null,
) {
    fun isExpired(nowMs: Long): Boolean = expiresAt != null && nowMs >= expiresAt
}

object SitePermissionCodec {

    fun normalizeHost(raw: String): String =
        raw.trim().lowercase().removePrefix("www.")

    fun pruneExpired(entries: List<SitePermissionEntry>, nowMs: Long): List<SitePermissionEntry> =
        entries.filterNot { it.isExpired(nowMs) }

    fun resolve(
        entries: List<SitePermissionEntry>,
        host: String,
        kind: SitePermissionKind,
        nowMs: Long,
    ): PermissionDecision {
        val norm = normalizeHost(host)
        val match = entries.firstOrNull {
            it.host == norm && it.kind == kind && !it.isExpired(nowMs)
        }
        return match?.decision ?: PermissionDecision.ASK
    }

    fun upsert(
        entries: List<SitePermissionEntry>,
        host: String,
        kind: SitePermissionKind,
        decision: PermissionDecision,
        durationMs: Long? = null,
        nowMs: Long = System.currentTimeMillis(),
    ): List<SitePermissionEntry> {
        val norm = normalizeHost(host)
        val remaining = entries.filterNot { (it.host == norm && it.kind == kind) || it.isExpired(nowMs) }
        if (decision == PermissionDecision.ASK) return remaining
        val expiresAt = durationMs?.takeIf { it > 0L }?.let { nowMs + it }
        return remaining + SitePermissionEntry(norm, kind, decision, expiresAt)
    }

    fun clearHost(entries: List<SitePermissionEntry>, host: String): List<SitePermissionEntry> {
        val norm = normalizeHost(host)
        return entries.filterNot { it.host == norm }
    }

    fun toJson(entries: List<SitePermissionEntry>): String {
        val arr = JSONArray()
        entries.forEach { e ->
            val obj = JSONObject()
                .put("host", e.host)
                .put("kind", e.kind.id)
                .put("decision", e.decision.id)
            if (e.expiresAt != null) obj.put("expiresAt", e.expiresAt)
            arr.put(obj)
        }
        return arr.toString()
    }

    fun fromJson(raw: String?, nowMs: Long = System.currentTimeMillis()): List<SitePermissionEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val host = normalizeHost(o.optString("host"))
                    val kind = SitePermissionKind.fromId(o.optString("kind")) ?: continue
                    val decision = PermissionDecision.fromId(o.optString("decision"))
                    val expiresAt = if (o.has("expiresAt")) o.optLong("expiresAt") else null
                    val entry = SitePermissionEntry(host, kind, decision, expiresAt)
                    if (host.isNotEmpty() && !entry.isExpired(nowMs)) add(entry)
                }
            }
        }.getOrDefault(emptyList())
    }
}
