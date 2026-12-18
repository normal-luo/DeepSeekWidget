package com.overwater.deepseekwidget.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppearanceTest {
    @Test
    fun autoToneFollowsBackgroundLuminance() {
        assertTrue(resolveTextPalette(Appearance(bgColorArgb = 0xFF1F5B4E.toInt())).isLightText)
        assertFalse(resolveTextPalette(Appearance(bgColorArgb = 0xFFF7F1E3.toInt())).isLightText)
        assertTrue(resolveTextPalette(Appearance(bgColorArgb = 0xFF000000.toInt())).isLightText)
        assertFalse(resolveTextPalette(Appearance(bgColorArgb = 0xFFFFFFFF.toInt())).isLightText)
    }

    @Test
    fun manualToneOverridesBackground() {
        assertTrue(resolveTextPalette(Appearance(bgColorArgb = 0xFFFFFFFF.toInt(), textTone = TextTone.LIGHT)).isLightText)
        assertFalse(resolveTextPalette(Appearance(bgColorArgb = 0xFF000000.toInt(), textTone = TextTone.DARK)).isLightText)
    }

    @Test
    fun paletteColorsAreOpaquePrimaryAndFadingSecondary() {
        val light = resolveTextPalette(Appearance(textTone = TextTone.LIGHT))
        assertEquals(0xFFF7FAFF.toInt(), light.primary)
        assertEquals(0xD9F7FAFF.toInt(), light.secondary)
        assertEquals(0xB3F7FAFF.toInt(), light.tertiary)
        val dark = resolveTextPalette(Appearance(textTone = TextTone.DARK))
        assertEquals(0xFF111A33.toInt(), dark.primary)
        assertEquals(0xCC111A33.toInt(), dark.secondary)
        assertEquals(0x99111A33.toInt(), dark.tertiary)
    }

    @Test
    fun luminanceExtremes() {
        assertEquals(0.0, relativeLuminance(0xFF000000.toInt()), 0.0001)
        assertEquals(1.0, relativeLuminance(0xFFFFFFFF.toInt()), 0.0001)
        assertTrue(relativeLuminance(0xFF1F5B4E.toInt()) < TEXT_TONE_LUMINANCE_THRESHOLD)
        assertTrue(relativeLuminance(0xFFF7F1E3.toInt()) > TEXT_TONE_LUMINANCE_THRESHOLD)
    }

    @Test
    fun safeClampsAndForcesOpaqueColor() {
        val safe = Appearance(bgColorArgb = 0x001F5B4E, bgAlpha = 150, imageAlpha = -5).safe()
        assertEquals(0xFF1F5B4E.toInt(), safe.bgColorArgb)
        assertEquals(100, safe.bgAlpha)
        assertEquals(0, safe.imageAlpha)
    }

    @Test
    fun hexParsing() {
        assertEquals(0xFF1F5B4E.toInt(), parseHexColor("#1F5B4E"))
        assertEquals(0xFF1F5B4E.toInt(), parseHexColor("1f5b4e"))
        assertEquals(0xFFAABBCC.toInt(), parseHexColor("abc"))
        assertEquals(0xFF345678.toInt(), parseHexColor("12345678"))
        assertEquals(0xFF123456.toInt(), parseHexColor("#FF123456"))
        assertNull(parseHexColor("#12345"))
        assertNull(parseHexColor("xyz"))
        assertNull(parseHexColor(""))
        assertEquals("#1F5B4E", colorToHex(0xFF1F5B4E.toInt()))
        assertEquals("#1F5B4E", colorToHex(0x001F5B4E))
    }

    @Test
    fun defaultsToDeepSeekBlueWithLightText() {
        val appearance = Appearance()
        assertEquals(0xFF4D6BFE.toInt(), appearance.bgColorArgb)
        assertTrue(resolveTextPalette(appearance).isLightText)
    }

    @Test
    fun presetsExist() {
        assertEquals(12, PRESET_BACKGROUND_COLORS.size)
        assertEquals(12, PRESET_BACKGROUND_COLORS.toSet().size)
        assertTrue(PRESET_BACKGROUND_COLORS.all { (it ushr 24) == 0xFF })
        assertEquals(0xFF4D6BFE.toInt(), PRESET_BACKGROUND_COLORS.first())
    }
}
