package com.eid.wedjat.ui.skin

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eid.wedjat.core.UiLang
import com.eid.wedjat.library.DrawnGestures
import com.eid.wedjat.library.GestureAction
import com.eid.wedjat.library.StrokePoint
import com.eid.wedjat.ui.BrowserActions
import com.eid.wedjat.ui.model.BrowserUiState
import com.eid.wedjat.ui.theme.Almarai

/**
 * The gesture studio: draw a shape, the app reads the directions, and the user
 * says what it does. What was drawn is read by `library/DrawnGestures`, where the
 * rules (too short, too complicated, one action per gesture) are unit tested.
 */
@Composable
internal fun GestureStudioScreen(
    state: BrowserUiState,
    actions: BrowserActions,
    palette: WedjatColors,
) {
    val arabic = state.lang == UiLang.AR
    val studio = state.gestureStudio
    var picked by remember { mutableStateOf(GestureAction.BACK) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.ground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (arabic) "ارسم إيماءتك" else "Draw your gesture",
                color = palette.ink,
                fontFamily = Almarai,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 18.sp,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = if (arabic) "تم" else "Done",
                color = palette.lapiz,
                fontFamily = Almarai,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { actions.closeGestureStudio() }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }

        Text(
            text = if (arabic) {
                "ارسم الحركة بإيدك في المربع. أي حركة فيها اتجاهين (زي L أو V) تبقى بتاعتك، " +
                    "والخمسة الجاهزة في شريط الإيماءات تفضل زي ما هي."
            } else {
                "Draw the shape in the box. Anything with two directions (an L, a V) is yours; " +
                    "the five built-in swipes on the gesture bar stay as they are."
            },
            color = palette.secondary,
            fontFamily = Almarai,
            fontSize = 11.5.sp,
        )

        DrawingPad(palette = palette, onDrawn = { points -> actions.drawGesture(points) })

        Text(
            text = when {
                studio.drawnArrows.isNotBlank() -> {
                    val arrows = studio.drawnArrows
                    if (arabic) "الحركة: $arrows — ${studio.strokes} اتجاه" else "Read as $arrows (${studio.strokes})"
                }
                else -> if (arabic) "لسه مفيش حركة" else "Nothing drawn yet"
            },
            color = if (studio.drawnCode.isBlank()) palette.secondary else palette.ink,
            fontFamily = Almarai,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
        )

        studio.message?.let { note ->
            Text(
                text = note,
                color = palette.turquoise,
                fontFamily = Almarai,
                fontSize = 11.5.sp,
            )
        }

        Text(
            text = if (arabic) "الحركة تعمل إيه؟" else "What should it do?",
            color = palette.ink,
            fontFamily = Almarai,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
        )
        GestureAction.entries.chunked(3).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                row.forEach { action ->
                    ActionPill(
                        label = action.label,
                        selected = picked == action,
                        palette = palette,
                        modifier = Modifier.weight(1f),
                    ) { picked = action }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .clip(RoundedCornerShape(23.dp))
                .background(if (studio.drawnCode.isBlank()) palette.fill else palette.lapiz)
                .clickable(enabled = studio.drawnCode.isNotBlank()) { actions.saveDrawnGesture(picked) },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (arabic) "احفظ الحركة" else "Save this gesture",
                color = if (studio.drawnCode.isBlank()) palette.secondary else palette.ground,
                fontFamily = Almarai,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 13.sp,
            )
        }

        Text(
            text = if (arabic) "إيماءاتك المحفوظة" else "Your gestures",
            color = palette.ink,
            fontFamily = Almarai,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
        )
        if (studio.saved.isEmpty()) {
            Text(
                text = if (arabic) {
                    "مفيش حركة محفوظة. أول ما تحفظ واحدة هتشتغل جوه شريط الإيماءات."
                } else {
                    "None saved yet. A saved one runs from the gesture bar."
                },
                color = palette.secondary,
                fontFamily = Almarai,
                fontSize = 11.5.sp,
            )
        }
        studio.saved.forEach { gesture ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(palette.fill)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = gesture.pattern.arrows,
                    color = palette.ink,
                    fontFamily = Almarai,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 16.sp,
                    modifier = Modifier.width(60.dp),
                )
                Text(
                    text = gesture.action.label,
                    color = palette.ink,
                    fontFamily = Almarai,
                    fontSize = 12.5.sp,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = if (arabic) "امسح" else "Delete",
                    color = palette.secondary,
                    fontFamily = Almarai,
                    fontSize = 11.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { actions.deleteDrawnGesture(gesture.code) }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
        Text(
            text = if (arabic) {
                "الحد ${DrawnGestures.MAX_GESTURES} إيماءات، وكل وظيفة لحركة واحدة بس."
            } else {
                "Up to ${DrawnGestures.MAX_GESTURES} gestures, one action each."
            },
            color = palette.secondary,
            fontFamily = Almarai,
            fontSize = 10.sp,
        )
    }
}

/** The pad: draws what the finger draws, and hands the path over when it lifts. */
@Composable
private fun DrawingPad(palette: WedjatColors, onDrawn: (List<StrokePoint>) -> Unit) {
    var points by remember { mutableStateOf<List<Offset>>(emptyList()) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(200.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(palette.fill)
            .border(1.dp, palette.ink.copy(alpha = 0.08f), RoundedCornerShape(24.dp))
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { start -> points = listOf(start) },
                    onDragEnd = {
                        onDrawn(points.map { StrokePoint(it.x.toDouble(), it.y.toDouble()) })
                        points = emptyList()
                    },
                    onDragCancel = { points = emptyList() },
                ) { change, _ ->
                    points = points + change.position
                    change.consume()
                }
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(12.dp)) {
            if (points.size > 1) {
                val path = androidx.compose.ui.graphics.Path()
                path.moveTo(points.first().x, points.first().y)
                points.drop(1).forEach { path.lineTo(it.x, it.y) }
                drawPath(
                    path = path,
                    color = palette.ink,
                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round),
                )
            }
        }
        if (points.isEmpty()) {
            Text(
                text = "ارسم هنا",
                color = palette.secondary,
                fontFamily = Almarai,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.Center),
            )
        }
    }
}

@Composable
private fun ActionPill(
    label: String,
    selected: Boolean,
    palette: WedjatColors,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(19.dp))
            .background(if (selected) palette.lapiz else palette.fill)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (selected) palette.ground else palette.ink,
            fontFamily = Almarai,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Bold,
            fontSize = 11.sp,
            maxLines = 1,
        )
    }
}
