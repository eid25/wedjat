package com.eid.wedjat.core

import android.content.Context
import com.eid.wedjat.library.ClipboardPolicy
import com.eid.wedjat.library.Gesture
import com.eid.wedjat.library.GestureAction
import com.eid.wedjat.library.GestureBar
import com.eid.wedjat.library.GestureBarConfig
import com.eid.wedjat.library.VaultLockTimeouts
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The settings the first feature batch added: cookie containers, the gesture bar,
 * the vault lock, the clipboard timer and the lookalike-domain warning.
 *
 * They live in their own prefs file and their own class so the batch does not edit
 * `SettingsStore`, which another change is rewriting at the same time. The rules
 * behind each value are in `library/`, where the unit tests reach them.
 */
class BatchOneSettings(context: Context) {

    private val prefs = context.getSharedPreferences("wedjat_batch1", Context.MODE_PRIVATE)

    private val _gestures = MutableStateFlow(GestureBar.parse(prefs.getString(KEY_GESTURES, null)))
    val gestures: StateFlow<GestureBarConfig> = _gestures.asStateFlow()

    private val _containers = MutableStateFlow(prefs.getBoolean(KEY_CONTAINERS, false))
    val containers: StateFlow<Boolean> = _containers.asStateFlow()

    private val _clipboardSeconds =
        MutableStateFlow(ClipboardPolicy.parse(prefs.getString(KEY_CLIPBOARD, null)))
    val clipboardSeconds: StateFlow<Int> = _clipboardSeconds.asStateFlow()

    private val _typosquat = MutableStateFlow(prefs.getBoolean(KEY_TYPOSQUAT, true))
    val typosquat: StateFlow<Boolean> = _typosquat.asStateFlow()

    private val _vaultTimeout =
        MutableStateFlow(VaultLockTimeouts.parse(prefs.getString(KEY_VAULT_TIMEOUT, null)))
    val vaultTimeout: StateFlow<Long> = _vaultTimeout.asStateFlow()

    fun setGestureBarEnabled(enabled: Boolean) {
        saveGestures(_gestures.value.copy(enabled = enabled))
    }

    fun setGesture(gesture: Gesture, action: GestureAction) {
        saveGestures(GestureBar.bind(_gestures.value, gesture, action))
    }

    private fun saveGestures(config: GestureBarConfig) {
        prefs.edit().putString(KEY_GESTURES, GestureBar.serialize(config)).apply()
        _gestures.value = config
    }

    fun setContainers(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_CONTAINERS, enabled).apply()
        _containers.value = enabled
    }

    fun setClipboardSeconds(seconds: Int) {
        val clean = ClipboardPolicy.parse(seconds.toString())
        prefs.edit().putString(KEY_CLIPBOARD, clean.toString()).apply()
        _clipboardSeconds.value = clean
    }

    fun setTyposquat(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_TYPOSQUAT, enabled).apply()
        _typosquat.value = enabled
    }

    fun setVaultTimeout(seconds: Long) {
        val clean = VaultLockTimeouts.parse(seconds.toString())
        prefs.edit().putString(KEY_VAULT_TIMEOUT, clean.toString()).apply()
        _vaultTimeout.value = clean
    }

    private companion object {
        const val KEY_GESTURES = "gesture_bar"
        const val KEY_CONTAINERS = "site_containers"
        const val KEY_CLIPBOARD = "clipboard_seconds"
        const val KEY_TYPOSQUAT = "typosquat_warning"
        const val KEY_VAULT_TIMEOUT = "vault_lock_timeout"
    }
}
