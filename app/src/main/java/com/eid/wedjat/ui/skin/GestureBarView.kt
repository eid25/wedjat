package com.eid.wedjat.ui.skin

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eid.wedjat.library.Gesture
import com.eid.wedjat.library.GestureAction
import com.eid.wedjat.library.GestureBar
import com.eid.wedjat.library.GestureBarConfig
import com.eid.wedjat.library.GestureClassifier
import com.eid.wedjat.library.GestureLimits
import com.eid.wedjat.library.GestureSample
import com.eid.wedjat.library.GestureStroke
import com.eid.wedjat.ui.theme.Almarai
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The gesture bar: a thin strip under the address capsule where the user's own
 * gestures do what they chose. It records the stroke and hands it to
 * `library/GestureClassifier`, which decides which gesture it was; the mapping from
 * gesture to action is `library/GestureBarModel`.
 *
 * The stroke is sampled on a timer as well as on movement, because a finger that is
 * held still produces no events and a long press would otherwise look like a tap.
 */
@Composable
internal fun GestureBarView(
    config: GestureBarConfig,
    palette: WedjatColors,
    onGesture: (GestureAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val limits = remember { GestureLimits() }
    val holdLimitMs = remember { 1_600L }
    val sampleEveryMs = remember { 80L }
    var lastTapAt by remember { mutableLongStateOf(-1L) }
    var lastTapX by remember { mutableFloatStateOf(0f) }
    var lastTapY by remember { mutableFloatStateOf(0f) }

    val left = config.bindings[Gesture.SWIPE_RIGHT]?.label.orEmpty()
    val tap = config.bindings[Gesture.TAP]?.label.orEmpty()
    val right = config.bindings[Gesture.SWIPE_LEFT]?.label.orEmpty()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(28.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(palette.fill)
            .pointerInput(config) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val startedAt = System.currentTimeMillis()
                    val samples = ArrayList<GestureSample>()
                    var x = down.position.x
                    var y = down.position.y
                    var pointers = 1
                    samples += GestureSample(x, y, pointers, startedAt)
                    while (true) {
                        val event = withTimeoutOrNull(sampleEveryMs) { awaitPointerEvent() }
                        if (event == null) {
                            val now = System.currentTimeMillis()
                            samples += GestureSample(x, y, pointers, now)
                            if (now - startedAt >= holdLimitMs) break
                            continue
                        }
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        pointers = maxOf(pointers, event.changes.count { it.pressed })
                        x = change.position.x
                        y = change.position.y
                        samples += GestureSample(x, y, pointers, System.currentTimeMillis())
                        change.consume()
                        if (!change.pressed) break
                    }
                    val stroke = GestureStroke(samples, lastTapAt, lastTapX, lastTapY)
                    val gesture = GestureClassifier.classify(stroke, limits)
                    if (gesture == Gesture.TAP || gesture == Gesture.DOUBLE_TAP) {
                        lastTapAt = samples.last().timeMs
                        lastTapX = samples.last().x
                        lastTapY = samples.last().y
                    } else {
                        lastTapAt = -1L
                    }
                    GestureBar.actionFor(config, gesture)?.let(onGesture)
                }
            }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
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
