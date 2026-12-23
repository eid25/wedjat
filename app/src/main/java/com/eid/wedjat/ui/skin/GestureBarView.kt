package com.eid.wedjat.ui.skin

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eid.wedjat.library.CustomGesture
import com.eid.wedjat.library.DrawnGestures
import com.eid.wedjat.library.Gesture
import com.eid.wedjat.library.GestureAction
import com.eid.wedjat.library.GestureBar
import com.eid.wedjat.library.GestureBarConfig
import com.eid.wedjat.library.StrokePoint
import com.eid.wedjat.ui.theme.Almarai

/**
 * The gesture bar: a thin strip under the address capsule where the user's own
 * swipes do what they chose. It reads the direction of the drag and hands the
 * action to the presenter; the mapping itself is `library/GestureBarModel`.
 */
@Composable
internal fun GestureBarView(
    config: GestureBarConfig,
    custom: List<CustomGesture>,
    palette: WedjatColors,
    onGesture: (GestureAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val threshold = with(LocalDensity.current) { 26.dp.toPx() }
    val left = config.bindings[Gesture.SWIPE_RIGHT]?.label.orEmpty()
    val tap = config.bindings[Gesture.TAP]?.label.orEmpty()
    val right = config.bindings[Gesture.SWIPE_LEFT]?.label.orEmpty()
    Row(
        modifier = modifier
            .height(28.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(palette.fill)
            .pointerInput(config) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var total = Offset.Zero
                    val path = ArrayList<StrokePoint>()
                    path += StrokePoint(down.position.x.toDouble(), down.position.y.toDouble())
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        total += change.positionChange()
                        path += StrokePoint(change.position.x.toDouble(), change.position.y.toDouble())
                        val pressed = change.pressed
                        change.consume()
                        if (!pressed) break
                    }
                    // A shape the user drew themselves is looked up first; a plain
                    // swipe still does whatever the bar was set to.
                    val drawn = DrawnGestures.pattern(path)
                    val customAction = DrawnGestures.actionFor(custom, drawn)
                    if (customAction != null) {
                        onGesture(customAction)
                        return@awaitEachGesture
                    }
                    val gesture = when {
                        total.getDistance() < threshold -> Gesture.TAP
                        kotlin.math.abs(total.x) > kotlin.math.abs(total.y) ->
                            if (total.x > 0) Gesture.SWIPE_RIGHT else Gesture.SWIPE_LEFT
                        else -> if (total.y > 0) Gesture.SWIPE_DOWN else Gesture.SWIPE_UP
                    }
                    GestureBar.actionFor(config, gesture)?.let(onGesture)
                }
            }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "‹ $left",
            color = palette.secondary,
            fontFamily = Almarai,
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = "• $tap",
            color = palette.ink,
            fontFamily = Almarai,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = "$right ›",
            color = palette.secondary,
            fontFamily = Almarai,
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
