package com.overwater.deepseekwidget.core

/**
 * Style of the large balance card on the app's home screen. It is intentionally
 * simpler than the widget appearance: a background colour and one optional
 * image whose size/position the user can adjust. The desktop widget has its
 * own, richer [Appearance].
 */
data class HomeCardStyle(
    val bgColorArgb: Int = DEFAULT_BACKGROUND_COLOR_ARGB,
    val imageEnabled: Boolean = false,
    val imageAlpha: Int = 100,
    val imageScalePercent: Int = 100,
    val imageOffsetXPercent: Int = 0,
    val imageOffsetYPercent: Int = 0,
) {
    fun safe(): HomeCardStyle = copy(
        bgColorArgb = bgColorArgb or 0xFF000000.toInt(),
        imageAlpha = imageAlpha.coerceIn(0, 100),
        imageScalePercent = imageScalePercent.coerceIn(MIN_IMAGE_SCALE_PERCENT, MAX_IMAGE_SCALE_PERCENT),
        imageOffsetXPercent = imageOffsetXPercent.coerceIn(-MAX_IMAGE_OFFSET_PERCENT, MAX_IMAGE_OFFSET_PERCENT),
        imageOffsetYPercent = imageOffsetYPercent.coerceIn(-MAX_IMAGE_OFFSET_PERCENT, MAX_IMAGE_OFFSET_PERCENT),
    )
}
