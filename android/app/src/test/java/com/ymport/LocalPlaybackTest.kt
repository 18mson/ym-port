package com.ymport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LocalPlaybackTest {

    @Test
    fun mimeTypeByExtension() {
        assertEquals("audio/mp4", localMimeType("file:///data/a.m4a"))
        assertEquals("audio/ogg", localMimeType("file:///data/a.opus"))
        assertEquals("audio/mpeg", localMimeType("file:///data/a.mp3"))
        assertEquals("audio/wav", localMimeType("file:///data/a.wav"))
        assertEquals("audio/flac", localMimeType("file:///data/a.flac"))
        assertEquals("video/mp2t", localMimeType("file:///data/a.ts"))
        assertNull(localMimeType("file:///data/a.unknown"))
        assertNull(localMimeType("https://example.com/a"))
    }

    @Test
    fun detectsMissingLocalFile() {
        val present = File.createTempFile("song", ".m4a")
        try {
            assertFalse(localFileMissing("file://" + present.absolutePath))
            assertTrue(localFileMissing("file:///nonexistent-dir-xyz/song.m4a"))
            assertFalse(localFileMissing(null))
            assertFalse(localFileMissing("https://example.com/a.m4a"))
        } finally {
            present.delete()
        }
    }
}
