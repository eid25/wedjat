package com.eid.wedjat.ui.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadUiStateTest {

    private fun row(
        state: DownloadRowState,
        bytes: Long = 0,
        total: Long = 0,
        id: String = "1",
    ) = DownloadRow(id = id, name = "file.zip", host = "example.com", state = state, bytes = bytes, total = total)

    @Test
    fun progressIsAPercentageOfWhatIsKnown() {
        assertEquals(0, row(DownloadRowState.RUNNING, bytes = 0, total = 200).percent)
        assertEquals(50, row(DownloadRowState.RUNNING, bytes = 100, total = 200).percent)
        assertEquals(100, row(DownloadRowState.DONE, bytes = 200, total = 200).percent)
    }

    @Test
    fun progressIsUnknownUntilTheSizeIsKnown() {
        assertEquals(-1, row(DownloadRowState.RUNNING, bytes = 10, total = 0).percent)
        assertEquals(-1, row(DownloadRowState.RUNNING, bytes = 10, total = -5).percent)
    }

    @Test
    fun progressNeverLeavesTheBar() {
        assertEquals(100, row(DownloadRowState.RUNNING, bytes = 300, total = 200).percent)
        assertEquals(0, row(DownloadRowState.RUNNING, bytes = -20, total = 200).percent)
    }

    @Test
    fun aRowKnowsWhetherItIsMovingOrStopped() {
        assertTrue(row(DownloadRowState.RUNNING).active)
        assertFalse(row(DownloadRowState.PAUSED).active)
        assertTrue(row(DownloadRowState.PAUSED).stopped)
        assertTrue(row(DownloadRowState.FAILED).stopped)
        assertFalse(row(DownloadRowState.DONE).stopped)
    }

    @Test
    fun theScreenSplitsTheRowsIntoRunningStoppedAndFinished() {
        val state = DownloadUiState(
            rows = listOf(
                row(DownloadRowState.RUNNING, id = "a"),
                row(DownloadRowState.PAUSED, id = "b"),
                row(DownloadRowState.FAILED, id = "c"),
                row(DownloadRowState.DONE, id = "d"),
                row(DownloadRowState.CANCELED, id = "e"),
            ),
        )
        assertEquals(listOf("a"), state.running.map { it.id })
        assertEquals(listOf("b", "c"), state.stopped.map { it.id })
        assertEquals(listOf("d"), state.finished.map { it.id })
    }

    @Test
    fun aCanceledRowIsNotCountedButStillListed() {
        val state = DownloadUiState(
            rows = listOf(row(DownloadRowState.DONE, id = "a"), row(DownloadRowState.CANCELED, id = "b")),
        )
        assertEquals(1, state.count)
        assertEquals(2, state.rows.size)
    }

    @Test
    fun pageActionsOnlyMakeSenseWithAPageOpen() {
        assertTrue(DownloadUiState(pageUrl = "https://example.com/").hasPage)
        assertFalse(DownloadUiState(pageUrl = "").hasPage)
        assertFalse(DownloadUiState(pageUrl = "about:blank").hasPage)
    }

    @Test
    fun theScreenStartsEmptyAndInArabic() {
        val state = DownloadUiState()
        assertTrue(state.rows.isEmpty())
        assertEquals(0, state.count)
        assertEquals("Wedjat", state.folder)
        assertEquals(com.eid.wedjat.core.UiLang.AR, state.lang)
    }
}
