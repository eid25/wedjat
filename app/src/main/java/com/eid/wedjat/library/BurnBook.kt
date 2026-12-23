package com.eid.wedjat.library

/**
 * Where the burn-tab jars are written down.
 *
 * A burn tab empties its jar when it closes. If the app is killed with one open, the
 * jar is still on disk, so every burn context is recorded as it opens and struck off
 * when it is emptied; the next launch sweeps whatever is left.
 */
interface BurnBook {

    fun remember(contextId: String)

    fun forget(contextId: String)

    /** Contexts that were open and were never emptied. */
    fun pending(): List<String>

    /** For a build with no store of its own (tests, previews). */
    object None : BurnBook {
        override fun remember(contextId: String) = Unit
        override fun forget(contextId: String) = Unit
        override fun pending(): List<String> = emptyList()
    }
}
