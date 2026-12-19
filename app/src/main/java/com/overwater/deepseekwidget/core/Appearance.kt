package com.overwater.deepseekwidget.core

import org.json.JSONObject
import kotlin.math.pow

enum class BackgroundMode { MASCOT, CUSTOM, NONE }

enum class TextTone { AUTO, LIGHT, DARK, CUSTOM }

/** Default widget background: DeepSeek blue. */
const val DEFAULT_BACKGROUND_COLOR_ARGB: Int = 0xFF4D6BFE.toInt()
/** Background shipped with v1; migrated to [DEFAULT_BACKGROUND_COLOR_ARGB]. */
const val LEGACY_DEFAULT_BACKGROUND_COLOR_ARGB: Int = 0xFF1F5B4E.toInt()
const val DEFAULT_TEXT_COLOR_ARGB: Int = 0xFFF7FAFF.toInt()

/** What the 2x2 card shows besides the (always visible) balance. */
enum class WidgetContent { STANDARD, BALANCE_ONLY, MONTH_HEATMAP, WEEK_HEATMAP, WEEK_BARS }

enum class WidgetTextAlign { LEFT, CENTER, RIGHT }

/** Typeface families available for widget text (all map to fonts bundled with Android). */
enum class WidgetFont {
    DEFAULT,
    SANS_SERIF,
    MEDIUM,
    LIGHT,
    BLACK,
    CONDENSED,
    SERIF,
    MONOSPACE,
    CURSIVE,
}

/** Colour presets for the heatmap / bar chart (so the chart stays visible on any background). */
enum class HeatmapStyle { DEEPSEEK_BLUE, GLACIER, AURORA, MINT, AMBER, VIOLET, ROSE }

/** Four progressively brighter opaque colours for a heatmap; index 0 is the lowest non-zero level. */
fun heatmapLevels(style: HeatmapStyle): List<Int> = when (style) {
    HeatmapStyle.DEEPSEEK_BLUE -> listOf(0xFF38BDF8, 0xFF60A5FA, 0xFF93C5FD, 0xFFE0F2FE).map { it.toInt() }
    HeatmapStyle.GLACIER -> listOf(0xFF22D3EE, 0xFF67E8F9, 0xFFA5F3FC, 0xFFECFEFF).map { it.toInt() }
    HeatmapStyle.AURORA -> listOf(0xFF2DD4BF, 0xFF5EEAD4, 0xFF99F6E4, 0xFFCCFBF1).map { it.toInt() }
    HeatmapStyle.MINT -> listOf(0xFF34D399, 0xFF6EE7B7, 0xFFA7F3D0, 0xFFD1FAE5).map { it.toInt() }
    HeatmapStyle.AMBER -> listOf(0xFFF59E0B, 0xFFFBBF24, 0xFFFCD34D, 0xFFFEF3C7).map { it.toInt() }
    HeatmapStyle.VIOLET -> listOf(0xFF8B5CF6, 0xFFA78BFA, 0xFFC4B5FD, 0xFFEDE9FE).map { it.toInt() }
    HeatmapStyle.ROSE -> listOf(0xFFEC4899, 0xFFF472B6, 0xFFF9A8D4, 0xFFFCE7F3).map { it.toInt() }
}

/** Independently configurable pieces of the widget. */
enum class WidgetSection { HEADER, BALANCE, TODAY, MONTH, CHART, UPDATED }

data class SectionStyle(
    /** null = automatic (balance shrinks to fit; others use their default size). */
    val fontSizeSp: Float? = null,
    val align: WidgetTextAlign = WidgetTextAlign.LEFT,
    val font: WidgetFont = WidgetFont.DEFAULT,
    val offsetXDp: Float = 0f,
    val offsetYDp: Float = 0f,
    /** Whether this individual text segment gets a rounded background box. */
    val boxEnabled: Boolean = false,
)

data class TextBoxStyle(
    val colorArgb: Int = 0xFF0B1230.toInt(),
    val alpha: Int = 60,
)

const val MIN_IMAGE_SCALE_PERCENT = 30
const val MAX_IMAGE_SCALE_PERCENT = 250
const val MAX_IMAGE_OFFSET_PERCENT = 100

data class Appearance(
    val bgColorArgb: Int = DEFAULT_BACKGROUND_COLOR_ARGB,
    val bgAlpha: Int = 100,
    val backgroundMode: BackgroundMode = BackgroundMode.MASCOT,
    val imageAlpha: Int = 100,
    val textTone: TextTone = TextTone.AUTO,
    val textColorArgb: Int = DEFAULT_TEXT_COLOR_ARGB,
    val textBox: TextBoxStyle = TextBoxStyle(),
    val content: WidgetContent = WidgetContent.STANDARD,
    val sections: Map<WidgetSection, SectionStyle> = emptyMap(),
    /** Size of the background image (mascot or custom) relative to its default size. */
    val imageScalePercent: Int = 100,
    /** Horizontal shift in percent of half the widget width (100 = half a widget to the right). */
    val imageOffsetXPercent: Int = 0,
    /** Vertical shift in percent of half the widget height. */
    val imageOffsetYPercent: Int = 0,
    val heatmapStyle: HeatmapStyle = HeatmapStyle.DEEPSEEK_BLUE,
) {
    fun safe(): Appearance = copy(
        bgColorArgb = bgColorArgb or 0xFF000000.toInt(),
        bgAlpha = bgAlpha.coerceIn(0, 100),
        imageAlpha = imageAlpha.coerceIn(0, 100),
        textColorArgb = textColorArgb or 0xFF000000.toInt(),
        textBox = TextBoxStyle(
            colorArgb = textBox.colorArgb or 0xFF000000.toInt(),
            alpha = textBox.alpha.coerceIn(0, 100),
        ),
        sections = sections.mapValues { (_, style) ->
            SectionStyle(
                fontSizeSp = style.fontSizeSp?.coerceIn(MIN_FONT_SIZE_SP, MAX_FONT_SIZE_SP),
                align = style.align,
                font = style.font,
                offsetXDp = style.offsetXDp.coerceIn(-MAX_OFFSET_DP, MAX_OFFSET_DP),
                offsetYDp = style.offsetYDp.coerceIn(-MAX_OFFSET_DP, MAX_OFFSET_DP),
                boxEnabled = style.boxEnabled,
            )
        },
        imageScalePercent = imageScalePercent.coerceIn(MIN_IMAGE_SCALE_PERCENT, MAX_IMAGE_SCALE_PERCENT),
        imageOffsetXPercent = imageOffsetXPercent.coerceIn(-MAX_IMAGE_OFFSET_PERCENT, MAX_IMAGE_OFFSET_PERCENT),
        imageOffsetYPercent = imageOffsetYPercent.coerceIn(-MAX_IMAGE_OFFSET_PERCENT, MAX_IMAGE_OFFSET_PERCENT),
    )

    fun styleOf(section: WidgetSection): SectionStyle = sections[section] ?: SectionStyle()

    fun activeSections(): List<WidgetSection> = when (content) {
        WidgetContent.STANDARD -> listOf(
            WidgetSection.HEADER, WidgetSection.BALANCE, WidgetSection.TODAY,
            WidgetSection.MONTH, WidgetSection.UPDATED,
        )
        WidgetContent.BALANCE_ONLY -> listOf(
            WidgetSection.HEADER, WidgetSection.BALANCE, WidgetSection.UPDATED,
        )
        WidgetContent.MONTH_HEATMAP, WidgetContent.WEEK_HEATMAP, WidgetContent.WEEK_BARS -> listOf(
            WidgetSection.HEADER, WidgetSection.BALANCE, WidgetSection.CHART, WidgetSection.UPDATED,
        )
    }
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

const val MIN_FONT_SIZE_SP = 6f
const val MAX_FONT_SIZE_SP = 48f
const val MAX_OFFSET_DP = 48f

fun resolveTextPalette(appearance: Appearance): TextPalette {
    if (appearance.textTone == TextTone.CUSTOM) {
        val base = appearance.textColorArgb
        val rgb = base and 0x00FFFFFF
        return TextPalette(
            isLightText = relativeLuminance(base) >= TEXT_TONE_LUMINANCE_THRESHOLD,
            primary = base or 0xFF000000.toInt(),
            secondary = rgb or (0xD9 shl 24),
            tertiary = rgb or (0xB3 shl 24),
        )
    }
    val useLight = when (appearance.textTone) {
        TextTone.LIGHT -> true
        TextTone.DARK -> false
        TextTone.CUSTOM, TextTone.AUTO -> relativeLuminance(appearance.bgColorArgb) < TEXT_TONE_LUMINANCE_THRESHOLD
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

fun defaultFontSizeSp(section: WidgetSection): Float = when (section) {
    WidgetSection.HEADER -> 9f
    WidgetSection.BALANCE -> 29f
    WidgetSection.TODAY -> 10f
    WidgetSection.MONTH -> 10f
    WidgetSection.CHART -> 9f
    WidgetSection.UPDATED -> 9f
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

val PRESET_TEXT_COLORS: List<Int> = listOf(
    0xFFF7FAFF.toInt(), // 冰白 (default light)
    0xFFF7F1E3.toInt(), // 奶油白
    0xFF9EE7FF.toInt(), // 冰川蓝
    0xFFFFC46B.toInt(), // 琥珀
    0xFFFF9B8A.toInt(), // 珊瑚
    0xFF111A33.toInt(), // 墨蓝 (default dark)
    0xFF4D6BFE.toInt(), // DeepSeek 蓝
    0xFF0B1020.toInt(), // 深空
)

val PRESET_TEXT_BOX_COLORS: List<Int> = listOf(
    0xFF0B1230.toInt(), // 深夜蓝 (default box)
    0xFF000000.toInt(), // 纯黑
    0xFF4D6BFE.toInt(), // DeepSeek 蓝
    0xFF1E2F8F.toInt(), // 深海蓝
    0xFF6C4DFF.toInt(), // 电光紫
    0xFF475569.toInt(), // 钛灰
    0xFF7A4EAB.toInt(), // 葡萄紫
    0xFFB3564B.toInt(), // 暖陶红
    0xFFF7FAFF.toInt(), // 冰白
    0xFFF7F1E3.toInt(), // 奶油白
    0xFFF2D7A6.toInt(), // 奶油杏
    0xFFF6C6CE.toInt(), // 樱花粉
)

/** Serializes per-section styles into one JSON string for SharedPreferences. */
fun encodeSectionStyles(styles: Map<WidgetSection, SectionStyle>): String {
    val root = JSONObject()
    styles.forEach { (section, style) ->
        val item = JSONObject()
        if (style.fontSizeSp == null) item.put("fontSizeSp", JSONObject.NULL) else item.put("fontSizeSp", style.fontSizeSp.toDouble())
        item.put("align", style.align.name)
        item.put("font", style.font.name)
        item.put("offsetXDp", style.offsetXDp.toDouble())
        item.put("offsetYDp", style.offsetYDp.toDouble())
        item.put("boxEnabled", style.boxEnabled)
        root.put(section.name, item)
    }
    return root.toString()
}

fun decodeSectionStyles(raw: String?): Map<WidgetSection, SectionStyle> {
    if (raw.isNullOrBlank()) return emptyMap()
    return try {
        val root = JSONObject(raw)
        val result = HashMap<WidgetSection, SectionStyle>()
        root.keys().forEach { key ->
            val section = runCatching { WidgetSection.valueOf(key) }.getOrNull() ?: return@forEach
            val item = root.optJSONObject(key) ?: return@forEach
            val fontSize = if (item.has("fontSizeSp") && !item.isNull("fontSizeSp")) {
                val rawSize = item.optDouble("fontSizeSp", Double.NaN)
                if (rawSize.isFinite()) rawSize.toFloat() else null
            } else {
                null
            }
            result[section] = SectionStyle(
                fontSizeSp = fontSize,
                align = runCatching { WidgetTextAlign.valueOf(item.optString("align", "LEFT")) }.getOrDefault(WidgetTextAlign.LEFT),
                font = runCatching { WidgetFont.valueOf(item.optString("font", "DEFAULT")) }.getOrDefault(WidgetFont.DEFAULT),
                offsetXDp = item.optDouble("offsetXDp", 0.0).let { if (it.isFinite()) it.toFloat() else 0f },
                offsetYDp = item.optDouble("offsetYDp", 0.0).let { if (it.isFinite()) it.toFloat() else 0f },
                boxEnabled = item.optBoolean("boxEnabled", false),
            )
        }
        result
    } catch (_: Exception) {
        emptyMap()
    }
}
