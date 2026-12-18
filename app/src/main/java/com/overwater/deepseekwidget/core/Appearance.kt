package com.overwater.deepseekwidget.core

import kotlin.math.pow

enum class BackgroundMode { MASCOT, CUSTOM, NONE }

enum class TextTone { AUTO, LIGHT, DARK }

/** Default widget background: DeepSeek blue. */
const val DEFAULT_BACKGROUND_COLOR_ARGB: Int = 0xFF4D6BFE.toInt()
/** Background shipped with v1; migrated to [DEFAULT_BACKGROUND_COLOR_ARGB]. */
const val LEGACY_DEFAULT_BACKGROUND_COLOR_ARGB: Int = 0xFF1F5B4E.toInt()

data class Appearance(
    val bgColorArgb: Int = DEFAULT_BACKGROUND_COLOR_ARGB,
    val bgAlpha: Int = 100,
    val backgroundMode: BackgroundMode = BackgroundMode.MASCOT,
    val imageAlpha: Int = 100,
    val textTone: TextTone = TextTone.AUTO,
) {
    fun safe(): Appearance = copy(
        bgColorArgb = bgColorArgb or 0xFF000000.toInt(),
        bgAlpha = bgAlpha.coerceIn(0, 100),
        imageAlpha = imageAlpha.coerceIn(0, 100),
    )
}

data class TextPalette(
    val isLightText: Boolean,
    val primary: Int,
    val secondary: Int,
    val tertiary: Int,
)

fun relativeLuminance(argb: Int): Double {
    fun channel(shift: Int): Double {
        val c = ((argb shr shift) and 0xFF) / 255.0
        return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }
    return 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)
}

/** Luminance threshold: darker backgrounds get light text, lighter get dark text. */
const val TEXT_TONE_LUMINANCE_THRESHOLD = 0.45

fun resolveTextPalette(appearance: Appearance): TextPalette {
    val useLight = when (appearance.textTone) {
        TextTone.LIGHT -> true
        TextTone.DARK -> false
        TextTone.AUTO -> relativeLuminance(appearance.bgColorArgb) < TEXT_TONE_LUMINANCE_THRESHOLD
    }
    return if (useLight) {
        TextPalette(
            isLightText = true,
            primary = 0xFFF7FAFF.toInt(),
            secondary = 0xD9F7FAFF.toInt(),
            tertiary = 0xB3F7FAFF.toInt(),
        )
    } else {
        TextPalette(
            isLightText = false,
            primary = 0xFF111A33.toInt(),
            secondary = 0xCC111A33.toInt(),
            tertiary = 0x99111A33.toInt(),
        )
    }
}

/** Opaque #RRGGBB / #AARRGGBB; alpha is handled separately by Appearance.bgAlpha. */
fun parseHexColor(input: String): Int? {
    var value = input.trim().removePrefix("#")
    if (value.length == 3 && value.all { it.isLetterOrDigit() }) {
        value = value.map { "$it$it" }.joinToString("")
    }
    if (value.length != 6 && value.length != 8) return null
    if (!value.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) return null
    val parsed = runCatching { value.toLong(16) }.getOrNull() ?: return null
    return (parsed and 0xFFFFFFFFL).toInt() or 0xFF000000.toInt()
}

fun colorToHex(argb: Int): String = "#%06X".format(argb and 0xFFFFFF)

val PRESET_BACKGROUND_COLORS: List<Int> = listOf(
    0xFF4D6BFE.toInt(), // DeepSeek 蓝 (default)
    0xFF2B3FD8.toInt(), // 星际蓝
    0xFF1B2A78.toInt(), // 深海蓝
    0xFF6C4DFF.toInt(), // 电光紫
    0xFF1FB6FF.toInt(), // 极光青
    0xFF9EE7FF.toInt(), // 冰川蓝
    0xFF0F1730.toInt(), // 极夜黑
    0xFF475569.toInt(), // 钛灰
    0xFF8B5CF6.toInt(), // 葡萄紫
    0xFFF6C6CE.toInt(), // 樱花粉
    0xFFF2D7A6.toInt(), // 奶油杏
    0xFFF7F4EC.toInt(), // 奶油白
)
