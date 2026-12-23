package com.eid.wedjat.ui.model

import com.eid.wedjat.library.CustomGesture

/** One-tap zoom: whether the mode is on, and whether the page is enlarged right now. */
data class ZoomUi(
    val mode: Boolean = false,
    val zoomed: Boolean = false,
    val scale: Double = 1.0,
)

/**
 * The gesture studio: what the last drawing was read as, and what is saved.
 *
 * `code` is empty when the drawing was too short or too complicated to be a
 * gesture, and `message` says why in words.
 */
data class GestureStudioUi(
    val drawnCode: String = "",
    val drawnArrows: String = "",
    val strokes: Int = 0,
    val message: String? = null,
    val saved: List<CustomGesture> = emptyList(),
)
