package com.ymport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AccentHexTest {

    @Test
    fun normalizesWithAndWithoutHash() {
        assertEquals("#12AB34", normalizeAccentHex("#12ab34"))
        assertEquals("#12AB34", normalizeAccentHex("12AB34"))
        assertEquals("#FF0033", normalizeAccentHex("  #ff0033 "))
    }

    @Test
    fun rejectsInvalidInput() {
        assertNull(normalizeAccentHex(""))
        assertNull(normalizeAccentHex("#12345"))
        assertNull(normalizeAccentHex("#1234567"))
        assertNull(normalizeAccentHex("#GGGGGG"))
        assertNull(normalizeAccentHex("red"))
    }
}
