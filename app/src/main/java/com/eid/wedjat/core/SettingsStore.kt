package com.eid.wedjat.core

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Small persisted settings store: everything the settings screen changes lives here.
 */
class SettingsStore(context: Context) {

    private val prefs = context.getSharedPreferences("wedjat_settings", Context.MODE_PRIVATE)

    private val _searchEngine = MutableStateFlow(SearchEngine.of(prefs.getString(KEY_ENGINE, null)))
    val searchEngine: StateFlow<SearchEngine> = _searchEngine.asStateFlow()

    private val _blocking = MutableStateFlow(prefs.getBoolean(KEY_BLOCKING, true))
    val blocking: StateFlow<Boolean> = _blocking.asStateFlow()

    private val _disabledExtensions = MutableStateFlow(
        prefs.getStringSet(KEY_DISABLED, emptySet())?.toSet() ?: emptySet(),
    )
    val disabledExtensions: StateFlow<Set<String>> = _disabledExtensions.asStateFlow()

    private val _clearOnClose = MutableStateFlow(prefs.getBoolean(KEY_CLEAR_ON_CLOSE, false))
    val clearOnClose: StateFlow<Boolean> = _clearOnClose.asStateFlow()

    /**
     * Set when the app went to the background with "clear on close" on. A start that
     * still finds it means the process died in the background instead of coming back,
     * which is the one close Android gives no callback for.
     */
    var clearOnClosePending: Boolean
        get() = prefs.getBoolean(KEY_CLEAR_PENDING, false)
        set(value) = prefs.edit().putBoolean(KEY_CLEAR_PENDING, value).apply()

    private val _blockScripts = MutableStateFlow(prefs.getBoolean(KEY_BLOCK_SCRIPTS, false))
    val blockScripts: StateFlow<Boolean> = _blockScripts.asStateFlow()

    private val _forceDark = MutableStateFlow(prefs.getBoolean(KEY_FORCE_DARK, false))
    val forceDark: StateFlow<Boolean> = _forceDark.asStateFlow()

    fun setClearOnClose(value: Boolean) {
        prefs.edit().putBoolean(KEY_CLEAR_ON_CLOSE, value).apply()
        _clearOnClose.value = value
    }

    fun setBlockScripts(value: Boolean) {
        prefs.edit().putBoolean(KEY_BLOCK_SCRIPTS, value).apply()
        _blockScripts.value = value
    }

    fun setForceDark(value: Boolean) {
        prefs.edit().putBoolean(KEY_FORCE_DARK, value).apply()
        _forceDark.value = value
    }

    var notificationsAsked: Boolean
        get() = prefs.getBoolean(KEY_NOTIF_ASKED, false)
        set(value) = prefs.edit().putBoolean(KEY_NOTIF_ASKED, value).apply()

    fun setSearchEngine(engine: SearchEngine) {
        prefs.edit().putString(KEY_ENGINE, engine.id).apply()
        _searchEngine.value = engine
    }

    fun setBlocking(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BLOCKING, enabled).apply()
        _blocking.value = enabled
    }

    fun setExtensionEnabled(id: String, enabled: Boolean) {
        val next = _disabledExtensions.value.toMutableSet()
        if (enabled) next.remove(id) else next.add(id)
        prefs.edit().putStringSet(KEY_DISABLED, next).apply()
        _disabledExtensions.value = next
    }

    fun isExtensionEnabled(id: String): Boolean = id !in _disabledExtensions.value

    private companion object {
        const val KEY_ENGINE = "search_engine"
        const val KEY_BLOCKING = "blocking_enabled"
        const val KEY_DISABLED = "disabled_extensions"
        const val KEY_NOTIF_ASKED = "notifications_asked"
        const val KEY_CLEAR_ON_CLOSE = "clear_on_close"
        const val KEY_CLEAR_PENDING = "clear_on_close_pending"
        const val KEY_BLOCK_SCRIPTS = "block_scripts"
        const val KEY_FORCE_DARK = "force_dark"
    }
}
