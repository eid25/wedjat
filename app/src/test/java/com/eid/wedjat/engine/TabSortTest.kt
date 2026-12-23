package com.eid.wedjat.engine

import org.junit.Assert.assertEquals
import org.junit.Test

class TabSortTest {

    @Test
    fun sortsPinnedFirstAndNumericallyByTabSequence() {
        val input = listOf(
            Tab(id = "tab-10"),
            Tab(id = "tab-2"),
            Tab(id = "tab-1"),
            Tab(id = "tab-11", pinned = true),
            Tab(id = "tab-3", pinned = true),
            Tab(id = "tab-20"),
        )
        val ordered = TabManager.sortTabs(input).map { it.id }
        assertEquals(
            listOf("tab-3", "tab-11", "tab-1", "tab-2", "tab-10", "tab-20"),
            ordered,
        )
    }
}
