package com.eid.wedjat.core

import android.content.Context
import com.eid.wedjat.library.BurnBook
import com.eid.wedjat.library.BurnTabs
import com.eid.wedjat.library.GestureHaptics
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The settings the fourth feature batch added: the smart back button, one-handed mode,
 * the per-gesture buzz, and the list of burn-tab jars still to be emptied.
 *
 * They live in their own prefs file, like the first batch's, so this change does not
 * fight another one over `SettingsStore`. The rules behind each value are in
 * `library/`, where the unit tests reach them.
 */
class BatchFourSettings(context: Context) : BurnBook {

    private val prefs = context.getSharedPreferences(PrefsFiles.BATCH4, Context.MODE_PRIVATE)

    private val _smartBack = MutableStateFlow(prefs.getBoolean(KEY_SMART_BACK, true))
    val smartBack: StateFlow<Boolean> = _smartBack.asStateFlow()

    private val _oneHanded = MutableStateFlow(prefs.getBoolean(KEY_ONE_HANDED, false))
    val oneHanded: StateFlow<Boolean> = _oneHanded.asStateFlow()

    private val _haptics = MutableStateFlow(GestureHaptics.parse(prefs.getString(KEY_HAPTICS, null)))
    val haptics: StateFlow<Boolean> = _haptics.asStateFlow()

    fun setSmartBack(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SMART_BACK, enabled).apply()
        _smartBack.value = enabled
    }

    fun setOneHanded(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ONE_HANDED, enabled).apply()
        _oneHanded.value = enabled
    }

    fun setHaptics(enabled: Boolean) {
        prefs.edit().putString(KEY_HAPTICS, if (enabled) "1" else "0").apply()
        _haptics.value = enabled
    }

    /* ------------------------------ burn tabs ------------------------------ */

    /**
     * The burn jars that were open the last time the app wrote this down. A jar on this
     * list has not been emptied yet, so the next launch empties it.
     */
    override fun pending(): List<String> = BurnTabs.parse(prefs.getString(KEY_BURNS, null))

    override fun remember(contextId: String) {
        saveBurns(BurnTabs.add(pending(), contextId))
    }

    override fun forget(contextId: String) {
        saveBurns(BurnTabs.remove(pending(), contextId))
    }

    fun clearBurns() = saveBurns(emptyList())

    private fun saveBurns(ids: List<String>) {
        prefs.edit().putString(KEY_BURNS, BurnTabs.serialize(ids)).apply()
    }

    private companion object {
        const val KEY_SMART_BACK = "smart_back"
        const val KEY_ONE_HANDED = "one_handed"
        const val KEY_HAPTICS = "gesture_haptics"
        const val KEY_BURNS = "pending_burns"
    }
}
