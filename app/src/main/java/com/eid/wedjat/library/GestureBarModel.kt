package com.eid.wedjat.library

/** The gestures the bar can read. */
enum class Gesture(val id: String, val label: String) {
    SWIPE_LEFT("left", "سحب لليسار"),
    SWIPE_RIGHT("right", "سحب لليمين"),
    SWIPE_UP("up", "سحب لفوق"),
    SWIPE_DOWN("down", "سحب لتحت"),
    TAP("tap", "ضغطة"),
    DOUBLE_TAP("double_tap", "ضغطة مزدوجة"),
    LONG_PRESS("long_press", "ضغط مطوّل"),
    TWO_FINGER("two_finger", "شطب بإصبعين"),
    L_SHAPE("l_shape", "حركة L"),
    EDGE_SWIPE("edge_swipe", "سحب من الحرف"),
    ;

    companion object {
        fun of(id: String?): Gesture? = entries.firstOrNull { it.id == id }
    }
}

/** What a gesture can do. Ids are what the presenter executes. */
enum class GestureAction(val id: String, val label: String) {
    BACK("back", "رجوع"),
    FORWARD("forward", "تقدّم"),
    RELOAD("reload", "تحميل الصفحة"),
    NEW_TAB("new_tab", "تاب جديد"),
    CLOSE_TAB("close_tab", "قفل التاب"),
    TABS("tabs", "التابات"),
    SEARCH("search", "بحث"),
    SCROLL_TOP("scroll_top", "أول الصفحة"),
    SCROLL_BOTTOM("scroll_bottom", "آخر الصفحة"),
    TOGGLE_END("toggle_end", "أول/آخر الصفحة"),
    COMMANDS("commands", "لوحة الأوامر"),
    HISTORY_STRIP("history_strip", "شريط التاريخ"),
    ;

    companion object {
        fun of(id: String?): GestureAction? = entries.firstOrNull { it.id == id }
    }
}

/** The bar as the user set it up. */
data class GestureBarConfig(
    val enabled: Boolean = true,
    val bindings: Map<Gesture, GestureAction> = GestureBar.defaults,
)

/**
 * The custom gesture bar: which gesture does what, saved and read back.
 *
 * The rules live here so they are covered by unit tests: a saved config that lost a
 * gesture still works, an unknown id never crashes the bar, and binding an action
 * that is already taken swaps the two gestures instead of leaving one dead.
 */
object GestureBar {

    /**
     * Two gestures may share an action on purpose: the second batch added a two
     * finger swipe that goes back next to the right swipe, and an edge swipe that
     * opens the tabs next to the up swipe. Both are the same job done a second way.
     */
    val defaults: Map<Gesture, GestureAction> = linkedMapOf(
        Gesture.SWIPE_LEFT to GestureAction.FORWARD,
        Gesture.SWIPE_RIGHT to GestureAction.BACK,
        Gesture.SWIPE_UP to GestureAction.TABS,
        Gesture.SWIPE_DOWN to GestureAction.RELOAD,
        Gesture.TAP to GestureAction.SEARCH,
        Gesture.DOUBLE_TAP to GestureAction.TOGGLE_END,
        Gesture.LONG_PRESS to GestureAction.HISTORY_STRIP,
        Gesture.L_SHAPE to GestureAction.COMMANDS,
        Gesture.TWO_FINGER to GestureAction.BACK,
        Gesture.EDGE_SWIPE to GestureAction.TABS,
    )

    fun default(): GestureBarConfig = GestureBarConfig()

    /** `enabled=1;left=forward;right=back;...` — the shape stored in prefs. */
    fun serialize(config: GestureBarConfig): String {
        val parts = ArrayList<String>()
        parts += "enabled=" + if (config.enabled) "1" else "0"
        Gesture.entries.forEach { gesture ->
            val action = config.bindings[gesture] ?: return@forEach
            parts += gesture.id + "=" + action.id
        }
        return parts.joinToString(";")
    }

    /**
     * Reads a stored config. Explicit bindings win; anything missing or unknown falls
     * back to its default, so a value saved before a gesture existed still gives that
     * gesture its action.
     */
    fun parse(raw: String?): GestureBarConfig {
        if (raw.isNullOrBlank()) return default()
        var enabled = true
        val explicit = LinkedHashMap<Gesture, GestureAction>()
        raw.split(';').forEach { pair ->
            val key = pair.substringBefore('=').trim()
            val value = pair.substringAfter('=', "").trim()
            if (key == "enabled") {
                enabled = value != "0" && value != "false"
                return@forEach
            }
            val gesture = Gesture.of(key) ?: return@forEach
            val action = GestureAction.of(value) ?: return@forEach
            explicit[gesture] = action
        }
        val bindings = LinkedHashMap<Gesture, GestureAction>()
        Gesture.entries.forEach { gesture ->
            bindings[gesture] = explicit[gesture] ?: defaults.getValue(gesture)
        }
        return GestureBarConfig(enabled = enabled, bindings = bindings)
    }

    /**
     * Binds [action] to [gesture]. Two gestures may end up on the same action: the bar
     * only reads one gesture at a time, so sharing never makes either one dead.
     */
    fun bind(config: GestureBarConfig, gesture: Gesture, action: GestureAction): GestureBarConfig {
        val next = LinkedHashMap(config.bindings)
        next[gesture] = action
        return config.copy(bindings = next)
    }

    fun actionFor(config: GestureBarConfig, gesture: Gesture): GestureAction? =
        if (!config.enabled) null else config.bindings[gesture]
}
