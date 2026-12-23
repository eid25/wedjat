package com.eid.wedjat.core

import android.content.Context
import com.eid.wedjat.library.CustomGesture
import com.eid.wedjat.library.DrawnGestures
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The settings the third feature batch added: one-tap zoom, the gestures the user
 * draws themselves, and voice commands.
 *
 * Own prefs file and own class, for the same reason [BatchOneSettings] has one: a
 * batch does not rewrite `SettingsStore` while another change is editing it. The
 * rules behind the values live in `library/`, where the unit tests reach them.
 */
class BatchThreeSettings(context: Context) {

    private val prefs = context.getSharedPreferences("wedjat_batch3", Context.MODE_PRIVATE)

    private val _zoom = MutableStateFlow(prefs.getBoolean(KEY_ZOOM, false))
    val zoom: StateFlow<Boolean> = _zoom.asStateFlow()

    private val _gestures = MutableStateFlow(DrawnGestures.parse(prefs.getString(KEY_GESTURES, null)))
    val gestures: StateFlow<List<CustomGesture>> = _gestures.asStateFlow()

    private val _voice = MutableStateFlow(prefs.getBoolean(KEY_VOICE, true))
    val voice: StateFlow<Boolean> = _voice.asStateFlow()

    fun setZoom(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ZOOM, enabled).apply()
        _zoom.value = enabled
    }

    fun setGestures(gestures: List<CustomGesture>) {
        prefs.edit().putString(KEY_GESTURES, DrawnGestures.serialize(gestures)).apply()
        _gestures.value = gestures
    }

    fun setVoice(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_VOICE, enabled).apply()
        _voice.value = enabled
    }

    private companion object {
        const val KEY_ZOOM = "tap_zoom"
        const val KEY_GESTURES = "drawn_gestures"
        const val KEY_VOICE = "voice_commands"
    }
}
