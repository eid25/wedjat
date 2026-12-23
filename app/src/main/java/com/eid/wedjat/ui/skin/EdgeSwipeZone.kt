package com.eid.wedjat.ui.skin

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.unit.dp
import com.eid.wedjat.library.GestureClassifier
import com.eid.wedjat.library.GestureLimits
import kotlin.math.abs

/**
 * The thin strip at the side of the page that reads an edge swipe. It sits over the
 * page but stays out of the way: a touch only counts once it has travelled sideways,
 * so a vertical scroll that starts at the edge still scrolls the page.
 */
@Composable
internal fun EdgeSwipeZone(
    onEdgeSwipe: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val limits = GestureLimits()
    Box(
        modifier = modifier
            .width(18.dp)
            .fillMaxHeight()
            .pointerInput(limits) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val startX = down.position.x
                    var lastX = startX
                    var horizontal = 0f
                    var sideways = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        val delta = change.positionChange()
                        horizontal += delta.x
                        lastX = change.position.x
                        if (!sideways && abs(horizontal) > limits.tapSlop && abs(horizontal) > abs(delta.y) * 2) {
                            sideways = true
                        }
                        if (sideways) change.consume()
                        if (!change.pressed) break
                    }
                    if (sideways && GestureClassifier.isEdgeSwipe(startX, lastX, size.width.toFloat(), limits)) {
                        onEdgeSwipe()
                    }
                }
            },
    )
}
