package com.eid.wedjat.library

/** The gestures the bar can read. */
enum class Gesture(val id: String, val label: String) {
    SWIPE_LEFT("left", "سحب لليسار"),
    SWIPE_RIGHT("right", "سحب لليمين"),
    SWIPE_UP("up", "سحب لفوق"),
    SWIPE_DOWN("down", "سحب لتحت"),
    TAP("tap", "ضغطة"),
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

    val defaults: Map<Gesture, GestureAction> = linkedMapOf(
        Gesture.SWIPE_LEFT to GestureAction.FORWARD,
        Gesture.SWIPE_RIGHT to GestureAction.BACK,
        Gesture.SWIPE_UP to GestureAction.TABS,
        Gesture.SWIPE_DOWN to GestureAction.RELOAD,
        Gesture.TAP to GestureAction.SEARCH,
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
     * Reads a stored config. Explicit bindings win; anything missing, unknown or
     * duplicated falls back to a free default, so an older or corrupted value never
     * leaves a gesture without an action or two gestures doing the same thing.
     */
    fun parse(raw: String?): GestureBarConfig {
        if (raw.isNullOrBlank()) return default()
        var enabled = true
        val explicit = LinkedHashMap<Gesture, GestureAction>()
        val taken = HashSet<GestureAction>()
        raw.split(';').forEach { pair ->
            val key = pair.substringBefore('=').trim()
            val value = pair.substringAfter('=', "").trim()
            if (key == "enabled") {
                enabled = value != "0" && value != "false"
                return@forEach
            }
            val gesture = Gesture.of(key) ?: return@forEach
            val action = GestureAction.of(value) ?: return@forEach
            if (!taken.add(action)) return@forEach
            explicit[gesture] = action
        }
        val bindings = LinkedHashMap<Gesture, GestureAction>()
        Gesture.entries.forEach { gesture -> explicit[gesture]?.let { bindings[gesture] = it } }
        Gesture.entries.forEach { gesture ->
            if (bindings.containsKey(gesture)) return@forEach
            val preferred = defaults.getValue(gesture)
            val pick = if (taken.add(preferred)) {
                preferred
            } else {
                GestureAction.entries.firstOrNull { taken.add(it) } ?: preferred
            }
            bindings[gesture] = pick
        }
        return GestureBarConfig(enabled = enabled, bindings = bindings)
    }

    /**
     * Binds [action] to [gesture]. If another gesture already owns that action the two
     * swap, so every gesture keeps working and nothing is silently dropped.
     */
    fun bind(config: GestureBarConfig, gesture: Gesture, action: GestureAction): GestureBarConfig {
        val next = LinkedHashMap(config.bindings)
        val previous = next[gesture]
        val owner = next.entries.firstOrNull { it.value == action && it.key != gesture }?.key
        if (owner != null) next[owner] = previous ?: defaults.getValue(owner)
        next[gesture] = action
        return config.copy(bindings = next)
    }

    fun actionFor(config: GestureBarConfig, gesture: Gesture): GestureAction? =
        if (!config.enabled) null else config.bindings[gesture]
}
