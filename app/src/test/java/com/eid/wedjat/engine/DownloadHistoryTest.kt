package com.eid.wedjat.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The download list has to survive the process dying mid-transfer: a row that was
 * running comes back paused, a canceled row is gone, and a row written by an older
 * build still loads.
 */
class DownloadHistoryTest {

    private val now = 1_700_000_000_000L

    private fun item(
        id: String = "dl-1",
        state: DownloadState = DownloadState.DONE,
        kind: DownloadItem.Kind = DownloadItem.Kind.FILE,
        total: Long = 2048,
        bytes: Long = 2048,
    ) = DownloadItem(
        id = id,
        name = "report.pdf",
        url = "https://host/report.pdf",
        mime = "application/pdf",
        state = state,
        kind = kind,
        bytes = bytes,
        total = total,
        error = null,
        savedUri = "content://downloads/1",
        referer = "https://host/page",
        etag = "\"abc\"",
        lastModified = "Wed, 23 Dec 2026 10:00:00 GMT",
        startedAt = now - 60_000,
        endedAt = now,
    )

    @Test
    fun `a running download is stored as paused`() {
        val record = DownloadHistory.encode(listOf(item(state = DownloadState.RUNNING))).single()
        assertEquals(DownloadState.PAUSED.name, record["state"])
    }

    @Test
    fun `canceled downloads are not remembered`() {
        val kept = DownloadHistory.encode(
            listOf(item(id = "a", state = DownloadState.DONE), item(id = "b", state = DownloadState.CANCELED)),
        )
        assertEquals(listOf("a"), kept.map { it["id"] })
    }

    @Test
    fun `the list is capped at the newest entries`() {
        val many = (1..DownloadHistory.LIMIT + 5).map { item(id = "dl-$it") }
        assertEquals(DownloadHistory.LIMIT, DownloadHistory.encode(many).size)
        assertEquals("dl-1", DownloadHistory.encode(many).first()["id"])
    }

    @Test
    fun `a record comes back as the same download`() {
        val original = item()
        val restored = DownloadHistory.decode(DownloadHistory.encode(listOf(original)), now).single()
        assertEquals(original, restored)
    }

    @Test
    fun `a page and a pdf keep their kind`() {
        listOf(DownloadItem.Kind.PAGE, DownloadItem.Kind.PDF).forEach { kind ->
            val restored = DownloadHistory.decode(
                DownloadHistory.encode(listOf(item(kind = kind))),
                now,
            ).single()
            assertEquals(kind, restored.kind)
        }
    }

    @Test
    fun `blank optional fields come back as null, not as empty text`() {
        val restored = DownloadHistory.decode(
            DownloadHistory.encode(
                listOf(item().copy(mime = null, savedUri = null, referer = null, etag = null, lastModified = null, endedAt = null)),
            ),
            now,
        ).single()
        assertNull(restored.mime)
        assertNull(restored.savedUri)
        assertNull(restored.referer)
        assertNull(restored.etag)
        assertNull(restored.lastModified)
        assertNull(restored.endedAt)
    }

    @Test
    fun `an unknown state or kind falls back instead of failing the whole list`() {
        val restored = DownloadHistory.decode(
            listOf(
                mapOf(
                    "id" to "dl-9",
                    "name" to "x.bin",
                    "url" to "https://host/x.bin",
                    "state" to "SOMETHING_NEW",
                    "kind" to "SOMETHING_ELSE",
                ),
            ),
            now,
        ).single()
        assertEquals(DownloadState.PAUSED, restored.state)
        assertEquals(DownloadItem.Kind.FILE, restored.kind)
        assertEquals(0L, restored.bytes)
        assertEquals(-1L, restored.total)
        assertEquals(now, restored.startedAt)
    }

    @Test
    fun `a row with no id is dropped`() {
        assertTrue(DownloadHistory.decode(listOf(mapOf("name" to "x"), emptyMap()), now).isEmpty())
    }
}
