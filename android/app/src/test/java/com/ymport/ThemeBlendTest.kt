package com.ymport

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

class ThemeBlendTest {

    @Test
    fun blendIsPerChannelLerp() {
        val black = Color(0f, 0f, 0f)
        val white = Color(1f, 1f, 1f)
        // Compose Color quantizes to 8-bit, hence the loose tolerance.
        assertEquals(0f, blendColor(black, white, 0f).red, 0.01f)
        assertEquals(0.5f, blendColor(black, white, 0.5f).red, 0.01f)
        assertEquals(1f, blendColor(black, white, 1f).red, 0.01f)
        val red = Color(1f, 0f, 0f)
        val mixed = blendColor(red, white, 0.92f)
        assertEquals(1f, mixed.red, 0.01f)
        assertEquals(0.92f, mixed.green, 0.01f)
    }

    @Test
    fun lightDerivationInvertsDarkPalette() {
        // Dark preset background pulled to light, text pulled to dark.
        val lightBg = blendColor(Color(0xFF030303), Color.White, 0.92f)
        assertEquals(0.92f, lightBg.red, 0.02f)
        val lightOn = blendColor(Color.White, Color.Black, 0.85f)
        assertEquals(0.15f, lightOn.red, 0.02f)
    }
}
