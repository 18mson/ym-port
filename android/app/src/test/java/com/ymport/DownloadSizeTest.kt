package com.ymport

import org.junit.Assert.assertEquals
import org.junit.Test

class DownloadSizeTest {

    @Test
    fun formatsBytesKbMb() {
        assertEquals("0 B", formatDownloadSize(0))
        assertEquals("512 B", formatDownloadSize(512))
        assertEquals("1 KB", formatDownloadSize(1024))
        assertEquals("1.0 MB", formatDownloadSize(1024 * 1024))
        assertEquals("4.2 MB", formatDownloadSize(4_500_000))
        assertEquals("11.7 MB", formatDownloadSize(12_345_678))
    }
}
