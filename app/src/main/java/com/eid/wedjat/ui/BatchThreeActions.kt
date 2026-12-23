package com.eid.wedjat.ui

import com.eid.wedjat.library.GestureAction
import com.eid.wedjat.library.StrokePoint

/**
 * The third feature batch: the quick menu, one-tap zoom, the gestures the user
 * draws, and voice commands. Kept out of [BrowserActions] so a batch does not have
 * to rewrite the whole interface.
 */
interface BatchThreeActions {
    fun openQuickMenu()
    fun closeQuickMenu()
    fun quickCommand(id: String)

    /** The home button: back to the start page. */
    fun goHome()

    fun setZoomMode(enabled: Boolean)
    fun tapZoom(x: Float, y: Float, width: Int, height: Int)

    fun openGestureStudio()
    fun closeGestureStudio()
    fun drawGesture(points: List<StrokePoint>)
    fun saveDrawnGesture(action: GestureAction)
    fun deleteDrawnGesture(code: String)
    fun runDrawnGesture(code: String)

    fun startVoiceCommand()
    fun setVoiceCommandsEnabled(enabled: Boolean)
}
