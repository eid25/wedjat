package com.eid.wedjat.engine

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Resume is the part of the download manager that is hardest to see by hand: the
 * answer to "can I continue?" depends entirely on the status line the server sends
 * back. Each case here is one a real host produced.
 */
class ResumePlanTest {

    @Test
    fun `206 continues from the byte we asked for`() {
        val answer = ResumePlan.answer(206, requestedOffset = 1_000, contentLength = 500)
        assertEquals(ResumePlan.Answer.Partial(offset = 1_000, total = 1_500), answer)
    }

    @Test
    fun `206 without a length leaves the total unknown`() {
        val answer = ResumePlan.answer(206, requestedOffset = 1_000, contentLength = -1)
        assertEquals(ResumePlan.Answer.Partial(offset = 1_000, total = -1), answer)
    }

    @Test
    fun `200 means the server ignored the range and the file starts over`() {
        val answer = ResumePlan.answer(200, requestedOffset = 1_000, contentLength = 4_096)
        assertEquals(ResumePlan.Answer.Whole(total = 4_096), answer)
    }

    @Test
    fun `200 without a length still restarts, with an unknown total`() {
        assertEquals(ResumePlan.Answer.Whole(total = -1), ResumePlan.answer(200, 500, -1))
    }

    @Test
    fun `416 means the local copy cannot be continued`() {
        assertEquals(ResumePlan.Answer.Restart, ResumePlan.answer(416, 5_000, 0))
    }

    @Test
    fun `an error status is reported, not treated as a download`() {
        assertEquals(ResumePlan.Answer.Failed(404), ResumePlan.answer(404, 0, -1))
        assertEquals(ResumePlan.Answer.Failed(403), ResumePlan.answer(403, 900, -1))
        assertEquals(ResumePlan.Answer.Failed(500), ResumePlan.answer(500, 0, -1))
    }

    @Test
    fun `another success status is treated as the whole file`() {
        assertEquals(ResumePlan.Answer.Whole(total = 12), ResumePlan.answer(203, 0, 12))
    }
}
