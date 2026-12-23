package com.eid.wedjat.engine

import android.content.Context
import com.eid.wedjat.core.PrefsFiles

/**
 * Where the reader's display choices live between launches: the font size and the
 * paper/sepia/dark theme the reader was last left in.
 *
 * It has a store of its own (`wedjat_reader`) rather than riding on the settings file,
 * and that name is in `PrefsFiles.BACKED_UP` so a backup carries it and a restore
 * writes it back.
 */
class ReaderSettingsStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PrefsFiles.READER, Context.MODE_PRIVATE)

    fun load(): ReaderDisplay = ReaderDisplay.of(
        scale = prefs.getString(ReaderDisplay.KEY_SCALE, null),
        theme = prefs.getString(ReaderDisplay.KEY_THEME, null),
    )

    fun save(display: ReaderDisplay) {
        val record = ReaderDisplay.record(display)
        prefs.edit()
            .putString(ReaderDisplay.KEY_SCALE, record[ReaderDisplay.KEY_SCALE])
            .putString(ReaderDisplay.KEY_THEME, record[ReaderDisplay.KEY_THEME])
            .apply()
    }
}
