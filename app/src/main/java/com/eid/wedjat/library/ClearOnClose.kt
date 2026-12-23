package com.eid.wedjat.library

/**
 * When "clear cookies when the app closes" actually clears.
 *
 * 0.6.1 ran the clear from `onStop`, and `onStop` is what Android calls when the app
 * merely goes out of sight: opening the notification shade, taking a call, or switching
 * to another app signed the person out of every site. That is not what the setting says
 * and not what the switch under it promises.
 *
 * Closing is the app ending. The app can end two ways:
 *
 *  - the person leaves it for good (Back, then Back) - the activity is finishing;
 *  - the system kills the process while it sits in the background - there is no
 *    callback for that, so the background visit is remembered and the next cold start
 *    sees the note still there and clears then.
 *
 * Coming back to the foreground in the same process means the app was never closed, so
 * the note is dropped.
 *
 * Pure Kotlin, so the whole table is covered by `ClearOnCloseTest`.
 */
object ClearOnClose {

    enum class Event {
        /** The app went out of sight but is still running. */
        BACKGROUNDED,

        /** The app is in front again, same process. */
        FOREGROUNDED,

        /** The app is ending: the activity is finishing. */
        CLOSED,

        /** A fresh start: the process was not running before this. */
        COLD_START,
    }

    enum class Action {
        NONE,

        /** Remember that the app is in the background, for a start that never resumes. */
        REMEMBER,

        /** The app is back in front: forget the note, it was never closed. */
        FORGET_REMEMBERED,

        /** Clear cookies and site storage now. */
        CLEAR,
    }

    fun decide(event: Event, settingOn: Boolean, pending: Boolean): Action = when {
        // Off means off, and a note left from when it was on is dropped.
        !settingOn -> if (pending) Action.FORGET_REMEMBERED else Action.NONE
        event == Event.CLOSED -> Action.CLEAR
        // A start that still sees the note: the process died in the background.
        event == Event.COLD_START && pending -> Action.CLEAR
        event == Event.BACKGROUNDED -> Action.REMEMBER
        event == Event.FOREGROUNDED && pending -> Action.FORGET_REMEMBERED
        else -> Action.NONE
    }
}
