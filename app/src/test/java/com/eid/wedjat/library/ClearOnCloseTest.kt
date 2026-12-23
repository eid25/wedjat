package com.eid.wedjat.library

import com.eid.wedjat.library.ClearOnClose.Action
import com.eid.wedjat.library.ClearOnClose.Event
import org.junit.Assert.assertEquals
import org.junit.Test

/** "Clear on close" means closing the app, not switching away from it. */
class ClearOnCloseTest {

    @Test
    fun goingToAnotherAppDoesNotClearAnything() {
        assertEquals(Action.REMEMBER, ClearOnClose.decide(Event.BACKGROUNDED, settingOn = true, pending = false))
        assertEquals(Action.NONE, ClearOnClose.decide(Event.BACKGROUNDED, settingOn = false, pending = false))
    }

    @Test
    fun comingBackToTheSameProcessForgetsTheBackgroundVisit() {
        assertEquals(Action.FORGET_REMEMBERED, ClearOnClose.decide(Event.FOREGROUNDED, settingOn = true, pending = true))
        assertEquals(Action.NONE, ClearOnClose.decide(Event.FOREGROUNDED, settingOn = true, pending = false))
    }

    @Test
    fun closingTheAppClears() {
        assertEquals(Action.CLEAR, ClearOnClose.decide(Event.CLOSED, settingOn = true, pending = true))
        assertEquals(Action.CLEAR, ClearOnClose.decide(Event.CLOSED, settingOn = true, pending = false))
    }

    @Test
    fun aStartAfterTheProcessWasKilledInTheBackgroundClears() {
        assertEquals(Action.CLEAR, ClearOnClose.decide(Event.COLD_START, settingOn = true, pending = true))
    }

    @Test
    fun aNormalStartClearsNothing() {
        assertEquals(Action.NONE, ClearOnClose.decide(Event.COLD_START, settingOn = true, pending = false))
    }

    @Test
    fun theSwitchBeingOffNeverClears() {
        assertEquals(Action.NONE, ClearOnClose.decide(Event.CLOSED, settingOn = false, pending = false))
        assertEquals(Action.NONE, ClearOnClose.decide(Event.COLD_START, settingOn = false, pending = false))
        assertEquals(Action.FORGET_REMEMBERED, ClearOnClose.decide(Event.COLD_START, settingOn = false, pending = true))
    }
}
