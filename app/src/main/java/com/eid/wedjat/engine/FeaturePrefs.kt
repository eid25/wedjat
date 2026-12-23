package com.eid.wedjat.engine

import android.content.Context
import com.eid.wedjat.core.PrefsFiles
import com.eid.wedjat.library.BackgroundPreset
import com.eid.wedjat.library.BrowsingProfile
import com.eid.wedjat.library.HomeShortcut
import com.eid.wedjat.library.HomeShortcutsModel
import com.eid.wedjat.library.HttpsOnlyPolicy
import com.eid.wedjat.library.ProfileModel
import com.eid.wedjat.library.SearchShortcut
import com.eid.wedjat.library.SearchShortcuts
import com.eid.wedjat.library.ToolbarAction
import com.eid.wedjat.library.ToolbarConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class FeatureSettings(
    val backgroundPreset: String = BackgroundPreset.DEFAULT.id,
    val toolbarActions: List<ToolbarAction> = ToolbarConfig.defaultActions,
    val hideRecents: Boolean = false,
    val httpsOnly: Boolean = false,
    val httpsExceptions: Set<String> = emptySet(),
    val focusModeUntil: Long = 0L,
    val privateLockEnabled: Boolean = false,
    val localSuggestionsEnabled: Boolean = true,
    val activeProfileId: String = ProfileModel.DEFAULT_PROFILE_ID,
    val profiles: List<BrowsingProfile> = ProfileModel.defaults,
    val verticalTabs: Boolean = false,
    val homeShortcuts: List<HomeShortcut> = HomeShortcutsModel.defaults,
    val searchShortcuts: List<SearchShortcut> = SearchShortcuts.defaults,
    val syncEnabled: Boolean = false,
    val lastSyncAt: Long = 0L,
) {
    fun isFocusActive(nowMs: Long = System.currentTimeMillis()): Boolean =
        focusModeUntil > nowMs
}

class FeaturePrefs(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PrefsFiles.FEATURES, Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(read())
    val state: StateFlow<FeatureSettings> = _state.asStateFlow()
    val current: FeatureSettings get() = _state.value

    private fun read(): FeatureSettings = FeatureSettings(
        backgroundPreset = prefs.getString(K_BG, BackgroundPreset.DEFAULT.id) ?: BackgroundPreset.DEFAULT.id,
        toolbarActions = ToolbarConfig.fromJson(prefs.getString(K_TOOLBAR, null)),
        hideRecents = prefs.getBoolean(K_HIDE_RECENTS, false),
        httpsOnly = prefs.getBoolean(K_HTTPS_ONLY, false),
        httpsExceptions = prefs.getStringSet(K_HTTPS_EXC, emptySet()).orEmpty().toSet(),
        focusModeUntil = prefs.getLong(K_FOCUS_UNTIL, 0L),
        privateLockEnabled = prefs.getBoolean(K_PRIVATE_LOCK, false),
        localSuggestionsEnabled = prefs.getBoolean(K_LOCAL_SUGGEST, true),
        activeProfileId = prefs.getString(K_ACTIVE_PROFILE, ProfileModel.DEFAULT_PROFILE_ID)
            ?: ProfileModel.DEFAULT_PROFILE_ID,
        profiles = ProfileModel.fromJson(prefs.getString(K_PROFILES, null)),
        verticalTabs = prefs.getBoolean(K_VERTICAL_TABS, false),
        homeShortcuts = HomeShortcutsModel.fromJson(prefs.getString(K_HOME_SHORTCUTS, null)),
        searchShortcuts = SearchShortcuts.fromJson(prefs.getString(K_SEARCH_SHORTCUTS, null)),
        syncEnabled = prefs.getBoolean(K_SYNC_ENABLED, false),
        lastSyncAt = prefs.getLong(K_LAST_SYNC, 0L),
    )

    fun update(transform: (FeatureSettings) -> FeatureSettings) {
        val next = transform(_state.value)
        prefs.edit()
            .putString(K_BG, next.backgroundPreset)
            .putString(K_TOOLBAR, ToolbarConfig.toJson(next.toolbarActions))
            .putBoolean(K_HIDE_RECENTS, next.hideRecents)
            .putBoolean(K_HTTPS_ONLY, next.httpsOnly)
            .putStringSet(K_HTTPS_EXC, next.httpsExceptions)
            .putLong(K_FOCUS_UNTIL, next.focusModeUntil)
            .putBoolean(K_PRIVATE_LOCK, next.privateLockEnabled)
            .putBoolean(K_LOCAL_SUGGEST, next.localSuggestionsEnabled)
            .putString(K_ACTIVE_PROFILE, next.activeProfileId)
            .putString(K_PROFILES, ProfileModel.toJson(next.profiles))
            .putBoolean(K_VERTICAL_TABS, next.verticalTabs)
            .putString(K_HOME_SHORTCUTS, HomeShortcutsModel.toJson(next.homeShortcuts))
            .putString(K_SEARCH_SHORTCUTS, SearchShortcuts.toJson(next.searchShortcuts))
            .putBoolean(K_SYNC_ENABLED, next.syncEnabled)
            .putLong(K_LAST_SYNC, next.lastSyncAt)
            .apply()
        _state.value = next
    }

    fun allowHttpHost(host: String) {
        val norm = HttpsOnlyPolicy.normalizeHost(host)
        if (norm.isBlank()) return
        update { it.copy(httpsExceptions = it.httpsExceptions + norm) }
    }

    fun removeHttpException(host: String) {
        val norm = HttpsOnlyPolicy.normalizeHost(host)
        update { it.copy(httpsExceptions = it.httpsExceptions - norm) }
    }

    fun setFocusMode(durationMs: Long) {
        val until = if (durationMs <= 0L) 0L else System.currentTimeMillis() + durationMs
        update { it.copy(focusModeUntil = until) }
    }

    private companion object {
        const val K_BG = "bg_preset"
        const val K_TOOLBAR = "toolbar_actions"
        const val K_HIDE_RECENTS = "hide_recents"
        const val K_HTTPS_ONLY = "https_only"
        const val K_HTTPS_EXC = "https_exceptions"
        const val K_FOCUS_UNTIL = "focus_until"
        const val K_PRIVATE_LOCK = "private_lock"
        const val K_LOCAL_SUGGEST = "local_suggestions"
        const val K_ACTIVE_PROFILE = "active_profile"
        const val K_PROFILES = "profiles"
        const val K_VERTICAL_TABS = "vertical_tabs"
        const val K_HOME_SHORTCUTS = "home_shortcuts"
        const val K_SEARCH_SHORTCUTS = "search_shortcuts"
        const val K_SYNC_ENABLED = "sync_enabled"
        const val K_LAST_SYNC = "last_sync"
    }
}
