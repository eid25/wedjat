package com.eid.wedjat.library

import kotlin.math.abs
import kotlin.math.hypot

/** One point of a finger's path, in the bar's own pixels. */
data class StrokePoint(val x: Double, val y: Double)

/** A direction the finger travelled. */
enum class StrokeDirection(val id: Char, val arrow: String) {
    UP('u', "↑"),
    DOWN('d', "↓"),
    LEFT('l', "←"),
    RIGHT('r', "→"),
    ;

    companion object {
        fun of(id: Char): StrokeDirection? = entries.firstOrNull { it.id == id }
    }
}

/**
 * A gesture the user drew, written as the directions the finger took, in order:
 * a right-then-down L is `rd`.
 */
data class DrawnPattern(val strokes: List<StrokeDirection>) {

    val code: String = strokes.joinToString("") { it.id.toString() }

    /** `→↓` for the screen, so the user sees what the app recognised. */
    val arrows: String = strokes.joinToString("") { it.arrow }

    val isCustom: Boolean get() = strokes.size >= 2

    companion object {
        fun of(code: String?): DrawnPattern? {
            if (code.isNullOrEmpty()) return null
            val strokes = code.map { StrokeDirection.of(it) ?: return null }
            return DrawnPattern(strokes)
        }
    }
}

/** A drawn gesture and what it does. */
data class CustomGesture(val pattern: DrawnPattern, val action: GestureAction) {
    val code: String get() = pattern.code
}

/**
 * The gestures the user draws themselves.
 *
 * The five built-in gestures in [GestureBar] are single swipes; anything with two
 * directions in it (an L, a V, a right-then-left) is free for the user to claim
 * and give a job. The rules live here so they are covered by unit tests:
 *
 * - a path shorter than [MIN_LENGTH] is a tap, not a gesture, and draws nothing;
 * - a path with more than [MAX_STROKES] directions is refused, because a gesture
 *   nobody can repeat on purpose is not a gesture;
 * - one action belongs to one gesture: claiming an action moves it, exactly like
 *   [GestureBar.bind] does for the built-in bar;
 * - the list is capped at [MAX_GESTURES]; a new gesture at the cap pushes the
 *   oldest one out rather than silently doing nothing.
 */
object DrawnGestures {

    /** Shorter than this and the finger was tapping, not drawing. */
    const val MIN_LENGTH = 60.0

    /** How far the finger must travel before it counts as a new direction. */
    const val STEP = 22.0

    const val MAX_STROKES = 4
    const val MAX_GESTURES = 6

    /**
     * Turns a finger's path into directions. Returns null when the path is too
     * short to mean anything or too complicated to repeat.
     */
    fun pattern(points: List<StrokePoint>): DrawnPattern? {
        if (points.size < 2) return null
        var length = 0.0
        for (index in 1 until points.size) {
            length += hypot(
                points[index].x - points[index - 1].x,
                points[index].y - points[index - 1].y,
            )
        }
        if (length < MIN_LENGTH) return null

        val strokes = ArrayList<StrokeDirection>()
        var anchor = points.first()
        for (point in points.drop(1)) {
            val dx = point.x - anchor.x
            val dy = point.y - anchor.y
            if (hypot(dx, dy) < STEP) continue
            val direction = if (abs(dx) >= abs(dy)) {
                if (dx > 0) StrokeDirection.RIGHT else StrokeDirection.LEFT
            } else {
                if (dy > 0) StrokeDirection.DOWN else StrokeDirection.UP
            }
            if (strokes.lastOrNull() != direction) strokes += direction
            anchor = point
        }
        if (strokes.isEmpty() || strokes.size > MAX_STROKES) return null
        return DrawnPattern(strokes)
    }

    /** `rd=back;dl=new_tab` — the shape stored in prefs. */
    fun serialize(gestures: List<CustomGesture>): String =
        gestures.joinToString(";") { it.code + "=" + it.action.id }

    /**
     * Reads the stored list. Unknown directions, unknown actions, a repeated code
     * and a second gesture claiming an action already taken are all dropped, so a
     * corrupted value never leaves two gestures fighting over one action.
     */
    fun parse(raw: String?): List<CustomGesture> {
        if (raw.isNullOrBlank()) return emptyList()
        val out = ArrayList<CustomGesture>()
        val codes = HashSet<String>()
        val actions = HashSet<GestureAction>()
        raw.split(';').forEach { pair ->
            if (out.size >= MAX_GESTURES) return@forEach
            val code = pair.substringBefore('=').trim()
            val actionId = pair.substringAfter('=', "").trim()
            val pattern = DrawnPattern.of(code) ?: return@forEach
            if (pattern.strokes.size > MAX_STROKES) return@forEach
            val action = GestureAction.of(actionId) ?: return@forEach
            if (!codes.add(pattern.code)) return@forEach
            if (!actions.add(action)) return@forEach
            out += CustomGesture(pattern, action)
        }
        return out
    }

    /**
     * Gives [action] to [pattern]. An action already bound to another gesture is
     * taken away from it, and at [MAX_GESTURES] the oldest gesture makes room.
     */
    fun bind(
        gestures: List<CustomGesture>,
        pattern: DrawnPattern,
        action: GestureAction,
    ): List<CustomGesture> {
        val next = gestures.filter { it.code != pattern.code && it.action != action }.toMutableList()
        next += CustomGesture(pattern, action)
        while (next.size > MAX_GESTURES) next.removeAt(0)
        return next
    }

    fun remove(gestures: List<CustomGesture>, code: String): List<CustomGesture> =
        gestures.filter { it.code != code }

    /**
     * Finds the gesture a drawn path means. An exact code wins; failing that, a
     * gesture with the same number of directions that starts and ends the same way
     * is accepted, because a hand never draws the same shape twice.
     */
    fun match(gestures: List<CustomGesture>, drawn: DrawnPattern?): CustomGesture? {
        if (drawn == null) return null
        gestures.firstOrNull { it.code == drawn.code }?.let { return it }
        val strokes = drawn.strokes
        if (strokes.size < 2) return null
        return gestures.firstOrNull { saved ->
            val other = saved.pattern.strokes
            other.size == strokes.size &&
                other.first() == strokes.first() &&
                other.last() == strokes.last()
        }
    }

    fun actionFor(gestures: List<CustomGesture>, drawn: DrawnPattern?): GestureAction? =
        match(gestures, drawn)?.action
}
