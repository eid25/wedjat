package com.eid.wedjat.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Naming is where downloads break quietly: a name with a slash in it fails to save,
 * an encoded Arabic name arrives as %D8%AA%D9%82..., and a missing name still has to
 * become something the phone can open. The clock is passed in, so every expectation
 * here is exact.
 */
class DownloadNamesTest {

    private val now = 1_700_000_000_000L

    @Test
    fun `safe removes the characters a file system refuses`() {
        assertEquals("report_2026.pdf", DownloadNames.safe("report/2026.pdf"))
        assertEquals("a_b_c_d_e_f_g_h_i", DownloadNames.safe("a\\b:c*d?e\"f<g>h|i"))
        assertEquals("invoice", DownloadNames.safe("  invoice...  "))
    }

    @Test
    fun `safe keeps Arabic names and caps the length`() {
        assertEquals("محمد.pdf", DownloadNames.safe("محمد.pdf"))
        assertEquals(DownloadNames.MAX_NAME, DownloadNames.safe("x".repeat(400)).length)
    }

    @Test
    fun `safe never returns a blank name`() {
        assertEquals("wedjat-$now", DownloadNames.safe("   ", now))
    }

    @Test
    fun `the name comes from the last piece of the URL`() {
        assertEquals("photo.jpg", DownloadNames.fromUrl("https://host/a/b/photo.jpg?x=1#y", 0, now))
        assertEquals("photo.jpg", DownloadNames.fromUrl("https://host/a/photo.jpg", 0, now))
    }

    @Test
    fun `a percent-encoded URL name is decoded`() {
        assertEquals(
            "تقرير.pdf",
            DownloadNames.fromUrl("https://host/%D8%AA%D9%82%D8%B1%D9%8A%D8%B1.pdf", 0, now),
        )
    }

    @Test
    fun `a URL with no file name falls back to a numbered name`() {
        assertEquals("wedjat-$now-0", DownloadNames.fromUrl("https://host/", 0, now))
        assertEquals("wedjat-$now-3", DownloadNames.fromUrl("https://host/", 3, now))
        // A bare host has a last path piece, so it is the name rather than a fallback.
        assertEquals("host", DownloadNames.fromUrl("https://host", 0, now))
    }

    @Test
    fun `a UTF-8 disposition name is decoded`() {
        val header = "attachment; filename*=UTF-8''%D8%AA%D9%82%D8%B1%D9%8A%D8%B1.pdf"
        assertEquals("تقرير.pdf", DownloadNames.fromDisposition(header, "https://host/x", now))
    }

    @Test
    fun `a quoted disposition name is unquoted`() {
        val header = "attachment; filename=\"Annual Report.pdf\""
        assertEquals("Annual Report.pdf", DownloadNames.fromDisposition(header, "https://host/x", now))
    }

    @Test
    fun `the UTF-8 form wins when both forms are present`() {
        val header = "attachment; filename=\"fallback.pdf\"; filename*=UTF-8''real%20name.pdf"
        assertEquals("real name.pdf", DownloadNames.fromDisposition(header, "https://host/x", now))
    }

    @Test
    fun `without a disposition the URL names the file`() {
        assertEquals("file.zip", DownloadNames.fromDisposition(null, "https://host/dir/file.zip", now))
        assertEquals("file.zip", DownloadNames.fromDisposition("inline", "https://host/dir/file.zip", now))
    }

    @Test
    fun `page assets are numbered and kept sortable`() {
        assertEquals("001-image.png", DownloadNames.assetName("https://host/image.png", 1, now))
        assertEquals("012-style.css", DownloadNames.assetName("https://host/style.css", 12, now))
    }

    @Test
    fun `a saved page is named from its title, Arabic included`() {
        assertEquals("مقال-عن-القراءة", DownloadNames.slug("مقال عن القراءة", "https://host/x", now))
        assertEquals("host-com-page", DownloadNames.slug("", "https://host.com/page?q=1", now))
        assertEquals("page-$now", DownloadNames.slug("", "https://", now))
    }

    @Test
    fun `the folder is one path segment`() {
        assertEquals("Wedjat", DownloadNames.folder(""))
        assertEquals("My_Downloads", DownloadNames.folder("/My/Downloads/"))
        assertEquals("PDFs", DownloadNames.folder(" PDFs "))
    }

    @Test
    fun `the relative path sits under the public Downloads`() {
        assertEquals("Download/Wedjat", DownloadNames.relativePath("Download", "Wedjat", null))
        assertEquals(
            "Download/Wedjat/my-page",
            DownloadNames.relativePath("Download/", "Wedjat", "/my-page/"),
        )
        assertEquals("Download/Wedjat", DownloadNames.relativePath("Download", "", null))
    }

    @Test
    fun `mime comes from the extension`() {
        assertEquals("application/pdf", DownloadNames.guessMime("a.pdf"))
        assertEquals("image/jpeg", DownloadNames.guessMime("A.JPG"))
        assertEquals("video/mp4", DownloadNames.guessMime("clip.mp4"))
        assertEquals("application/octet-stream", DownloadNames.guessMime("mystery"))
        assertTrue(DownloadNames.guessMime("x.pdf").isNotBlank())
    }
}
