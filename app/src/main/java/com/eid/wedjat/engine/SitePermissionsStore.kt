package com.eid.wedjat.engine

import android.content.Context
import com.eid.wedjat.core.PrefsFiles
import com.eid.wedjat.library.PermissionDecision
import com.eid.wedjat.library.SitePermissionCodec
import com.eid.wedjat.library.SitePermissionEntry
import com.eid.wedjat.library.SitePermissionKind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Persistent per-site permissions dashboard store with automatic expiry for temporary grants.
 */
class SitePermissionsStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PrefsFiles.PERMISSIONS, Context.MODE_PRIVATE)

    private val _entries = MutableStateFlow(
        SitePermissionCodec.fromJson(prefs.getString(KEY_ENTRIES, null)),
    )
    val entries: StateFlow<List<SitePermissionEntry>> = _entries.asStateFlow()

    fun resolve(host: String?, kind: SitePermissionKind): PermissionDecision {
        if (host.isNullOrBlank()) return PermissionDecision.ASK
        val now = System.currentTimeMillis()
        val pruned = SitePermissionCodec.pruneExpired(_entries.value, now)
        if (pruned.size != _entries.value.size) save(pruned)
        return SitePermissionCodec.resolve(pruned, host, kind, now)
    }

    fun set(
        host: String,
        kind: SitePermissionKind,
        decision: PermissionDecision,
        durationMs: Long? = null,
    ) {
        val next = SitePermissionCodec.upsert(
            entries = _entries.value,
            host = host,
            kind = kind,
            decision = decision,
            durationMs = durationMs,
        )
        save(next)
    }

    fun clearHost(host: String) {
        save(SitePermissionCodec.clearHost(_entries.value, host))
    }

    fun clearAll() {
        save(emptyList())
    }

    private fun save(list: List<SitePermissionEntry>) {
        _entries.value = list
        prefs.edit().putString(KEY_ENTRIES, SitePermissionCodec.toJson(list)).apply()
    }

    private companion object {
        const val KEY_ENTRIES = "site_permissions_v1"
    }
}
