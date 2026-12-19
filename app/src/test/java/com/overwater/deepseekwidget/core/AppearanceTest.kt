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

    @Test
    fun customTextToneDerivesFadingShadesFromPickedColor() {
        val light = resolveTextPalette(
            Appearance(textTone = TextTone.CUSTOM, textColorArgb = 0xFF9EE7FF.toInt()),
        )
        assertTrue(light.isLightText)
        assertEquals(0xFF9EE7FF.toInt(), light.primary)
        assertEquals(0xD99EE7FF.toInt(), light.secondary)
        assertEquals(0xB39EE7FF.toInt(), light.tertiary)

        val dark = resolveTextPalette(
            Appearance(textTone = TextTone.CUSTOM, textColorArgb = 0xFF111A33.toInt()),
        )
        assertFalse(dark.isLightText)
        assertEquals(0xFF111A33.toInt(), dark.primary)
        assertEquals(0xD9111A33.toInt(), dark.secondary)
    }

    @Test
    fun safeClampsTextBoxAndSectionValues() {
        val safe = Appearance(
            textColorArgb = 0x00112233,
            textBox = TextBoxStyle(colorArgb = 0x00123456, alpha = 150),
            sections = mapOf(
                WidgetSection.HEADER to SectionStyle(fontSizeSp = 2f, offsetXDp = 100f, offsetYDp = -100f, boxEnabled = true),
                WidgetSection.BALANCE to SectionStyle(fontSizeSp = 99f),
            ),
            imageScalePercent = 900,
            imageOffsetXPercent = -900,
            imageOffsetYPercent = 900,
        ).safe()
        assertEquals(0xFF112233.toInt(), safe.textColorArgb)
        assertTrue(safe.styleOf(WidgetSection.HEADER).boxEnabled)
        assertFalse(safe.styleOf(WidgetSection.BALANCE).boxEnabled)
        assertEquals(250, safe.imageScalePercent)
        assertEquals(-100, safe.imageOffsetXPercent)
        assertEquals(100, safe.imageOffsetYPercent)
        assertEquals(0xFF123456.toInt(), safe.textBox.colorArgb)
        assertEquals(100, safe.textBox.alpha)
        assertEquals(6f, safe.styleOf(WidgetSection.HEADER).fontSizeSp)
        assertEquals(48f, safe.styleOf(WidgetSection.HEADER).offsetXDp)
        assertEquals(-48f, safe.styleOf(WidgetSection.HEADER).offsetYDp)
        assertEquals(48f, safe.styleOf(WidgetSection.BALANCE).fontSizeSp)
        assertNull(safe.styleOf(WidgetSection.TODAY).fontSizeSp)
    }

    @Test
    fun sectionStylesRoundTripAndIgnoreBadValues() {
        val styles = mapOf(
            WidgetSection.HEADER to SectionStyle(
                fontSizeSp = 14f,
                align = WidgetTextAlign.CENTER,
                font = WidgetFont.MONOSPACE,
                offsetXDp = 3.5f,
                offsetYDp = -2f,
                boxEnabled = true,
            ),
            WidgetSection.BALANCE to SectionStyle(
                fontSizeSp = null,
                align = WidgetTextAlign.RIGHT,
                font = WidgetFont.SERIF,
            ),
        )
        val decoded = decodeSectionStyles(encodeSectionStyles(styles))
        assertEquals(styles, decoded)
        assertTrue(decodeSectionStyles(null).isEmpty())
        assertTrue(decodeSectionStyles("").isEmpty())
        assertTrue(decodeSectionStyles("not-json").isEmpty())
        assertTrue(decodeSectionStyles("{}").isEmpty())

        val raw = """{"HEADER":{"fontSizeSp":12,"align":"CENTER","font":"MONOSPACE","offsetXDp":1.5,"offsetYDp":-1},"NOPE":{"fontSizeSp":9},"TODAY":{"fontSizeSp":"oops","align":"X","font":"X"}}"""
        val parsed = decodeSectionStyles(raw)
        assertEquals(setOf(WidgetSection.HEADER, WidgetSection.TODAY), parsed.keys)
        val header = parsed.getValue(WidgetSection.HEADER)
        assertEquals(12f, header.fontSizeSp)
        assertEquals(WidgetTextAlign.CENTER, header.align)
        assertEquals(WidgetFont.MONOSPACE, header.font)
        assertEquals(1.5f, header.offsetXDp)
        assertEquals(-1f, header.offsetYDp)
        val bad = parsed.getValue(WidgetSection.TODAY)
        assertNull(bad.fontSizeSp)
        assertEquals(WidgetTextAlign.LEFT, bad.align)
        assertEquals(WidgetFont.DEFAULT, bad.font)
        assertFalse(bad.boxEnabled)
    }

    @Test
    fun moreFontsAndHeatmapStylesExist() {
        assertTrue(WidgetFont.entries.size >= 9)
        assertTrue(WidgetFont.entries.toSet().size == WidgetFont.entries.size)
        assertEquals(7, HeatmapStyle.entries.size)
        HeatmapStyle.entries.forEach { style ->
            val levels = heatmapLevels(style)
            assertEquals(4, levels.size)
            assertTrue(levels.all { (it ushr 24) == 0xFF })
            assertEquals(4, levels.toSet().size)
        }
    }

    @Test
    fun imageTransformClampsToSupportedRange() {
        val safe = Appearance(
            imageScalePercent = 1,
            imageOffsetXPercent = 200,
            imageOffsetYPercent = -200,
        ).safe()
        assertEquals(30, safe.imageScalePercent)
        assertEquals(100, safe.imageOffsetXPercent)
        assertEquals(-100, safe.imageOffsetYPercent)
        assertEquals(HeatmapStyle.DEEPSEEK_BLUE, Appearance().heatmapStyle)
    }

    @Test
    fun activeSectionsFollowWidgetContent() {
        assertEquals(
            listOf(
                WidgetSection.HEADER, WidgetSection.BALANCE, WidgetSection.TODAY,
                WidgetSection.MONTH, WidgetSection.UPDATED,
            ),
            Appearance().activeSections(),
        )
        assertEquals(
            listOf(WidgetSection.HEADER, WidgetSection.BALANCE, WidgetSection.UPDATED),
            Appearance(content = WidgetContent.BALANCE_ONLY).activeSections(),
        )
        listOf(WidgetContent.MONTH_HEATMAP, WidgetContent.WEEK_HEATMAP, WidgetContent.WEEK_BARS).forEach {
            assertEquals(
                listOf(WidgetSection.HEADER, WidgetSection.BALANCE, WidgetSection.CHART, WidgetSection.UPDATED),
                Appearance(content = it).activeSections(),
            )
        }
    }
}
