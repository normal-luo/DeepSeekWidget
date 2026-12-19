package com.overwater.deepseekwidget.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import android.util.TypedValue
import com.overwater.deepseekwidget.R
import com.overwater.deepseekwidget.core.Appearance
import com.overwater.deepseekwidget.core.BadgeStyle
import com.overwater.deepseekwidget.core.BackgroundMode
import com.overwater.deepseekwidget.core.DailyUsage
import com.overwater.deepseekwidget.core.HeatmapStyle
import com.overwater.deepseekwidget.core.MascotMood
import com.overwater.deepseekwidget.core.TEXT_TONE_LUMINANCE_THRESHOLD
import com.overwater.deepseekwidget.core.TextPalette
import com.overwater.deepseekwidget.core.WidgetContent
import com.overwater.deepseekwidget.core.WidgetFont
import com.overwater.deepseekwidget.core.WidgetSection
import com.overwater.deepseekwidget.core.WidgetSnapshot
import com.overwater.deepseekwidget.core.WidgetStatus
import com.overwater.deepseekwidget.core.WidgetStatusInfo
import com.overwater.deepseekwidget.core.WidgetTextAlign
import com.overwater.deepseekwidget.core.heatmapLevels
import com.overwater.deepseekwidget.core.defaultFontSizeSp
import com.overwater.deepseekwidget.core.formatMoney
import com.overwater.deepseekwidget.core.formatRelativeTime
import com.overwater.deepseekwidget.core.formatTokens
import com.overwater.deepseekwidget.core.relativeLuminance
import com.overwater.deepseekwidget.core.resolveTextPalette
import com.overwater.deepseekwidget.data.CustomImageStore
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Draws the ENTIRE widget (backdrop + every text section + charts + badge +
 * refresh button) into one bitmap. The same renderer feeds the launcher
 * RemoteViews and the in-app live preview, so what the user arranges is what
 * the home screen shows. All layout is done in a virtual 140dp-min-side
 * coordinate system and scaled to the target size.
 */
object WidgetRenderer {
    const val REFERENCE_DP = 140f
    const val MASCOT_ASPECT = 144f / 176f
    const val REFRESH_RADIUS_DP = 13f
    const val HEADER_TEXT = "DeepSeek · 余额"

    private const val PAD_LEFT = 12f
    private const val PAD_RIGHT = 10f
    private const val HEADER_TOP = 9f
    private const val BALANCE_TOP = 24f
    private const val TODAY_TOP = 62f
    private const val MONTH_TOP = 76f
    private const val CHART_TOP = 58f
    private const val FOOTER_MARGIN = 7f
    private const val BADGE_TEXT_COLOR = 0xFF16211E.toInt()

    fun render(
        context: Context,
        appearance: Appearance,
        snapshot: WidgetSnapshot,
        hasCredentials: Boolean,
        hasPlatformCredential: Boolean,
        statusInfo: WidgetStatusInfo,
        widthPx: Int,
        heightPx: Int,
        customImage: Bitmap? = null,
        nowMillis: Long = System.currentTimeMillis(),
        refreshingSince: Long = 0L,
        highlight: WidgetSection? = null,
    ): Bitmap {
        val safe = appearance.safe()
        val width = widthPx.coerceAtLeast(1)
        val height = heightPx.coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val scale = min(width, height).toFloat() / REFERENCE_DP
        val virtualW = width / scale
        val virtualH = height / scale
        val palette = resolveTextPalette(safe)
        val status = statusInfo.status

        var ownedImage: Bitmap? = null
        try {
            canvas.save()
            canvas.scale(scale, scale)
            val rect = RectF(0f, 0f, virtualW, virtualH)
            val minSide = min(virtualW, virtualH)

            val imageAlpha = (safe.imageAlpha.coerceIn(0, 100) * 255f / 100f).roundToInt()
            var drawableImage: Bitmap? = null
            if (safe.backgroundMode == BackgroundMode.MASCOT && imageAlpha > 0) {
                drawableImage = decodeSampledResource(context, mascotRes(statusInfo.mascotMood), max(width, height))
                ownedImage = drawableImage
            } else if (safe.backgroundMode == BackgroundMode.CUSTOM && imageAlpha > 0) {
                drawableImage = customImage ?: CustomImageStore.loadBitmap(context, max(width, height))?.also {
                    ownedImage = it
                }
            }
            drawBackdrop(canvas, rect, minSide, safe, palette, drawableImage, imageAlpha)

            val badge = computeBadge(statusInfo)
            val showRefresh = statusInfo.showRefresh
            val footerReserve = footerReserveVirtual(virtualW, virtualH)
            val active = safe.activeSections()

            val updatedStyle = safe.styleOf(WidgetSection.UPDATED)
            val updatedSize = updatedStyle.fontSizeSp ?: defaultFontSizeSp(WidgetSection.UPDATED)
            val updatedHeight = textHeight(updatedSize)
            val updatedTop = virtualH - FOOTER_MARGIN - updatedHeight

            val chartLane = RectF(
                PAD_LEFT,
                CHART_TOP,
                (virtualW - PAD_RIGHT - footerReserve).coerceAtLeast(PAD_LEFT + 20f),
                (updatedTop - 7f).coerceAtLeast(CHART_TOP + 20f),
            )

            val boldSections = setOf(WidgetSection.HEADER, WidgetSection.BALANCE)
            val textSections = active.filter { it != WidgetSection.CHART }
            val bounds = HashMap<WidgetSection, RectF>()
            val draws = ArrayList<Pair<WidgetSection, TextDraw>>()

            // 1) Lay out every text section first.
            for (section in textSections) {
                val text = sectionText(section, snapshot, hasCredentials, hasPlatformCredential, status, safe, nowMillis, refreshingSince)
                val baseTop = baseTopFor(section, updatedTop)
                val lane = laneFor(section, virtualW, virtualH, badge, footerReserve, showRefresh)
                val style = safe.styleOf(section)
                val draw = layoutText(text, section, style, baseTop, lane, palette, section in boldSections) ?: continue
                draws.add(section to draw)
                bounds[section] = draw.bounds
            }

            // 2) Optional per-section boxes, drawn behind all text so an
            // overlapping box can never cover a neighbouring segment.
            for ((section, draw) in draws) {
                if (safe.styleOf(section).boxEnabled) drawTextBox(canvas, draw.bounds, safe)
            }

            // 3) Text sections.
            for ((_, draw) in draws) {
                canvas.drawText(draw.text.toString(), draw.x, draw.baseline, draw.paint)
            }

            // 3) Chart section.
            if (active.contains(WidgetSection.CHART)) {
                val chartBounds = drawChart(
                    canvas = canvas,
                    lane = chartLane,
                    style = safe.styleOf(WidgetSection.CHART),
                    content = safe.content,
                    palette = palette,
                    heatmapStyle = safe.heatmapStyle,
                    snapshot = snapshot,
                    hasPlatformCredential = hasPlatformCredential,
                    notConfigured = status == WidgetStatus.NOT_CONFIGURED,
                )
                if (chartBounds != null) bounds[WidgetSection.CHART] = chartBounds
            }

            // 4) Status badge.
            if (badge != null) drawBadge(canvas, badge, virtualW, palette)

            // 5) Refresh button glyph (the clickable target is a native overlay).
            if (showRefresh) {
                val c = refreshCenterVirtual(virtualW, virtualH, footerReserve)
                drawRefreshGlyph(canvas, c.first, c.second, palette)
            }

            // 6) Highlight overlay (in-app preview only).
            if (highlight != null) {
                val b = bounds[highlight]
                if (b != null) drawHighlight(canvas, b)
            }

            canvas.restore()
        } finally {
            ownedImage?.let { if (!it.isRecycled) it.recycle() }
        }
        return bitmap
    }

    /** Centre of the refresh glyph as a fraction (0..1) of the bitmap size. */
    fun refreshCenterFraction(widthPx: Int, heightPx: Int): Pair<Float, Float> {
        val width = widthPx.coerceAtLeast(1).toFloat()
        val height = heightPx.coerceAtLeast(1).toFloat()
        val scale = min(width, height) / REFERENCE_DP
        val w = width / scale
        val h = height / scale
        val reserve = footerReserveVirtual(w, h)
        val c = refreshCenterVirtual(w, h, reserve)
        return (c.first * scale / width) to (c.second * scale / height)
    }

    // ------------------------------------------------------------------ data

    private fun sectionText(
        section: WidgetSection,
        snapshot: WidgetSnapshot,
        hasCredentials: Boolean,
        hasPlatformCredential: Boolean,
        status: WidgetStatus,
        appearance: Appearance,
        nowMillis: Long,
        refreshingSince: Long,
    ): String {
        val notConfigured = status == WidgetStatus.NOT_CONFIGURED
        val currency = snapshot.currency.ifBlank { "CNY" }
        return when (section) {
            WidgetSection.HEADER -> HEADER_TEXT
            WidgetSection.BALANCE -> when {
                !hasCredentials || notConfigured -> "—"
                snapshot.balance != null -> formatMoney(snapshot.balance, currency)
                else -> "—"
            }
            WidgetSection.TODAY -> when {
                notConfigured -> "今日 —"
                snapshot.todayTokens != null && snapshot.todayCost != null ->
                    "今日 ${formatTokens(snapshot.todayTokens)} tokens · ${formatMoney(snapshot.todayCost, currency)}"
                !hasPlatformCredential -> "今日 — · 需登录平台"
                else -> "今日 —"
            }
            WidgetSection.MONTH -> if (snapshot.monthTokens != null && snapshot.monthCost != null) {
                "本月 ${formatTokens(snapshot.monthTokens)} tokens · ${formatMoney(snapshot.monthCost, currency)}"
            } else {
                "本月 —"
            }
            WidgetSection.UPDATED -> when {
                notConfigured -> "点按打开应用完成配置"
                status == WidgetStatus.NEEDS_RELOGIN -> "登录已过期，点按重新登录"
                else -> formatRelativeTime(
                    updatedAt = snapshot.updatedAt,
                    now = nowMillis,
                    refreshingSince = refreshingSince,
                    zone = ZoneId.systemDefault(),
                )
            }
            WidgetSection.CHART -> ""
        }
    }

    private fun baseTopFor(section: WidgetSection, updatedTop: Float): Float = when (section) {
        WidgetSection.HEADER -> HEADER_TOP
        WidgetSection.BALANCE -> BALANCE_TOP
        WidgetSection.TODAY -> TODAY_TOP
        WidgetSection.MONTH -> MONTH_TOP
        WidgetSection.UPDATED -> updatedTop
        WidgetSection.CHART -> CHART_TOP
    }

    private fun laneFor(
        section: WidgetSection,
        virtualW: Float,
        virtualH: Float,
        badge: BadgeInfo?,
        footerReserve: Float,
        showRefresh: Boolean,
    ): RectF {
        val left = PAD_LEFT
        val right = when (section) {
            WidgetSection.HEADER -> if (badge != null) virtualW - PAD_RIGHT - badge.width - 3f else virtualW - PAD_RIGHT
            WidgetSection.UPDATED -> {
                val reservedRefresh = if (showRefresh) REFRESH_RADIUS_DP * 2f + 4f else 0f
                virtualW - PAD_RIGHT - footerReserve - reservedRefresh
            }
            else -> virtualW - PAD_RIGHT
        }
        return RectF(left, 0f, right.coerceAtLeast(left + 8f), virtualH)
    }

    private data class TextDraw(
        val text: CharSequence,
        val x: Float,
        val baseline: Float,
        val paint: TextPaint,
        val bounds: RectF,
    )

    private fun layoutText(
        raw: String,
        section: WidgetSection,
        style: com.overwater.deepseekwidget.core.SectionStyle,
        baseTop: Float,
        lane: RectF,
        palette: TextPalette,
        bold: Boolean,
    ): TextDraw? {
        val sizeSp = style.fontSizeSp ?: when (section) {
            WidgetSection.BALANCE -> when {
                raw.length <= 7 -> 29f
                raw.length <= 10 -> 23f
                else -> 19f
            }
            else -> defaultFontSizeSp(section)
        }
        val paint = textPaint(sizeSp, style.font, bold, colorFor(section, palette))
        val maxWidth = (lane.right - lane.left).coerceAtLeast(1f)
        var tw = paint.measureText(raw)
        val text: CharSequence = if (tw > maxWidth) {
            TextUtils.ellipsize(raw, paint, maxWidth, TextUtils.TruncateAt.END).also {
                tw = paint.measureText(it, 0, it.length)
            }
        } else {
            raw
        }
        val fm = paint.fontMetrics
        val textH = fm.bottom - fm.top
        val top = baseTop + style.offsetYDp
        val left = when (style.align) {
            WidgetTextAlign.LEFT -> lane.left + style.offsetXDp
            WidgetTextAlign.CENTER -> lane.left + (lane.width() - tw) / 2f + style.offsetXDp
            WidgetTextAlign.RIGHT -> lane.right - tw + style.offsetXDp
        }
        val baseline = top - fm.top
        val bounds = RectF(left, top, left + tw, top + textH)
        return TextDraw(text, left, baseline, paint, bounds)
    }

    private fun drawTextBox(canvas: Canvas, textBounds: RectF, appearance: Appearance) {
        val box = appearance.textBox
        val alpha = (box.alpha.coerceIn(0, 100) * 255f / 100f).roundToInt()
        val fill = withAlpha(box.colorArgb, alpha)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fill }
        val expanded = RectF(
            textBounds.left - 4f,
            textBounds.top - 2.5f,
            textBounds.right + 4f,
            textBounds.bottom + 2.5f,
        )
        canvas.drawRoundRect(expanded, 6f, 6f, paint)
    }

    private fun textPaint(sizeSp: Float, font: com.overwater.deepseekwidget.core.WidgetFont, bold: Boolean, color: Int): TextPaint {
        return TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            textSize = sizeSp
            this.color = color
            typeface = typefaceFor(font, bold)
            isFilterBitmap = true
            setShadowLayer(1.6f, 0f, 0.8f, 0x55000000)
        }
    }

    private fun typefaceFor(font: WidgetFont, bold: Boolean): Typeface {
        val style = if (bold) Typeface.BOLD else Typeface.NORMAL
        return when (font) {
            WidgetFont.DEFAULT -> if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            WidgetFont.SANS_SERIF -> Typeface.create(Typeface.SANS_SERIF, style)
            WidgetFont.MEDIUM -> Typeface.create("sans-serif-medium", style)
            WidgetFont.LIGHT -> Typeface.create("sans-serif-light", style)
            WidgetFont.BLACK -> Typeface.create("sans-serif-black", style)
            WidgetFont.CONDENSED -> Typeface.create("sans-serif-condensed", style)
            WidgetFont.MONOSPACE -> Typeface.create(Typeface.MONOSPACE, style)
            WidgetFont.SERIF -> Typeface.create(Typeface.SERIF, style)
            WidgetFont.CURSIVE -> Typeface.create("casual", style)
        }
    }

    private fun colorFor(section: WidgetSection, palette: TextPalette): Int = when (section) {
        WidgetSection.BALANCE -> palette.primary
        WidgetSection.UPDATED -> palette.tertiary
        else -> palette.secondary
    }

    private fun textHeight(sizeSp: Float): Float {
        val paint = TextPaint().apply { textSize = sizeSp }
        val fm = paint.fontMetrics
        return fm.bottom - fm.top
    }

    // ----------------------------------------------------------------- badge

    private data class BadgeInfo(val text: String, val width: Float, val height: Float, val style: BadgeStyle)

    private fun computeBadge(statusInfo: WidgetStatusInfo): BadgeInfo? {
        if (statusInfo.badgeStyle == BadgeStyle.NONE || statusInfo.badgeText.isBlank()) return null
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 9f
            typeface = Typeface.DEFAULT_BOLD
        }
        val fm = paint.fontMetrics
        val width = paint.measureText(statusInfo.badgeText) + 12f
        val height = (fm.bottom - fm.top) + 6f
        return BadgeInfo(statusInfo.badgeText, width, height, statusInfo.badgeStyle)
    }

    private fun drawBadge(canvas: Canvas, badge: BadgeInfo, virtualW: Float, palette: TextPalette) {
        val fill = when (badge.style) {
            BadgeStyle.NEUTRAL -> 0xFFF7F1E3.toInt()
            BadgeStyle.WARN -> 0xFFFFC46B.toInt()
            BadgeStyle.STALE -> 0xFFF3E7CB.toInt()
            BadgeStyle.DANGER -> 0xFFFF9B8A.toInt()
            BadgeStyle.NONE -> 0xFFF7F1E3.toInt()
        }
        val right = virtualW - PAD_RIGHT
        val top = HEADER_TOP
        val rect = RectF(right - badge.width, top, right, top + badge.height)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fill }
        canvas.drawRoundRect(rect, badge.height / 2f, badge.height / 2f, paint)
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 9f
            typeface = Typeface.DEFAULT_BOLD
            color = BADGE_TEXT_COLOR
        }
        val fm = tp.fontMetrics
        val baseline = rect.centerY() - (fm.ascent + fm.descent) / 2f
        canvas.drawText(badge.text, rect.left + 6f, baseline, tp)
    }

    // --------------------------------------------------------------- refresh

    private fun footerReserveVirtual(virtualW: Float, virtualH: Float): Float {
        val minSide = min(virtualW, virtualH)
        val mascotH = min(virtualH * 0.36f, minSide * 0.55f)
        return mascotH * MASCOT_ASPECT + minSide * 0.03f
    }

    private fun refreshCenterVirtual(virtualW: Float, virtualH: Float, footerReserve: Float): Pair<Float, Float> {
        val x = virtualW - PAD_RIGHT - footerReserve - REFRESH_RADIUS_DP
        val y = virtualH - FOOTER_MARGIN - REFRESH_RADIUS_DP
        return x.coerceAtLeast(REFRESH_RADIUS_DP + 1f) to y
    }

    private fun drawRefreshGlyph(canvas: Canvas, cx: Float, cy: Float, palette: TextPalette) {
        val r = REFRESH_RADIUS_DP
        val circle = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(Color.WHITE, 46) }
        canvas.drawCircle(cx, cy, r, circle)
        val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1f
            color = withAlpha(Color.WHITE, 50)
        }
        canvas.drawCircle(cx, cy, r - 0.5f, ring)

        val arcR = r * 0.42f
        val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.9f
            strokeCap = Paint.Cap.ROUND
            color = palette.secondary
        }
        val oval = RectF(cx - arcR, cy - arcR, cx + arcR, cy + arcR)
        val startAngle = -55f
        val sweep = 250f
        canvas.drawArc(oval, startAngle, sweep, false, arcPaint)

        // Arrow head at the end of the arc (clockwise tangent).
        val endDeg = startAngle + sweep
        val rad = Math.toRadians(endDeg.toDouble())
        val tipX = cx + (arcR * cos(rad)).toFloat()
        val tipY = cy + (arcR * sin(rad)).toFloat()
        val tangentX = -sin(rad).toFloat()
        val tangentY = cos(rad).toFloat()
        val radialX = cos(rad).toFloat()
        val radialY = sin(rad).toFloat()
        val headLen = 2.4f
        val headHalf = 2.1f
        val path = Path().apply {
            moveTo(tipX + tangentX * 1.2f, tipY + tangentY * 1.2f)
            lineTo(
                tipX - tangentX * headLen + radialX * headHalf,
                tipY - tangentY * headLen + radialY * headHalf,
            )
            lineTo(
                tipX - tangentX * headLen - radialX * headHalf,
                tipY - tangentY * headLen - radialY * headHalf,
            )
            close()
        }
        val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = palette.secondary
        }
        canvas.drawPath(path, arrowPaint)
    }

    // ----------------------------------------------------------------- chart

    private fun drawChart(
        canvas: Canvas,
        lane: RectF,
        style: com.overwater.deepseekwidget.core.SectionStyle,
        content: WidgetContent,
        palette: TextPalette,
        heatmapStyle: HeatmapStyle,
        snapshot: WidgetSnapshot,
        hasPlatformCredential: Boolean,
        notConfigured: Boolean,
    ): RectF? {
        val baseLabelSize = style.fontSizeSp ?: defaultFontSizeSp(WidgetSection.CHART)
        val labelSize = baseLabelSize.coerceIn(6f, 20f)
        val moved = RectF(
            lane.left + style.offsetXDp,
            lane.top + style.offsetYDp,
            lane.right + style.offsetXDp,
            lane.bottom + style.offsetYDp,
        )
        val message = when {
            notConfigured -> "完成配置后显示"
            !hasPlatformCredential -> "登录平台后显示"
            else -> null
        }
        if (message != null) {
            drawChartMessage(canvas, message, moved, style.align, labelSize, palette)
            return messageBounds(message, moved, style.align, labelSize)
        }
        return when (content) {
            WidgetContent.MONTH_HEATMAP -> drawMonthHeatmap(canvas, moved, snapshot.monthDaily, style.align, labelSize, palette, heatmapStyle)
            WidgetContent.WEEK_HEATMAP -> drawWeekHeatmap(canvas, moved, snapshot.daily, style.align, labelSize, palette, heatmapStyle)
            WidgetContent.WEEK_BARS -> drawWeekBars(canvas, moved, snapshot.daily, style.align, labelSize, palette, heatmapStyle)
            else -> null
        }
    }

    private fun drawChartMessage(canvas: Canvas, text: String, area: RectF, align: WidgetTextAlign, size: Float, palette: TextPalette) {
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            color = palette.secondary
            typeface = Typeface.DEFAULT
        }
        val fm = paint.fontMetrics
        val textH = fm.bottom - fm.top
        val tw = paint.measureText(text).coerceAtMost(area.width())
        val x = when (align) {
            WidgetTextAlign.LEFT -> area.left
            WidgetTextAlign.CENTER -> area.left + (area.width() - tw) / 2f
            WidgetTextAlign.RIGHT -> area.right - tw
        }
        val top = area.top + (area.height() - textH) / 2f
        canvas.drawText(text, x, top - fm.top, paint)
    }

    private fun messageBounds(text: String, area: RectF, align: WidgetTextAlign, size: Float): RectF {
        val paint = TextPaint().apply { textSize = size }
        val fm = paint.fontMetrics
        val tw = paint.measureText(text)
        val left = when (align) {
            WidgetTextAlign.LEFT -> area.left
            WidgetTextAlign.CENTER -> area.left + (area.width() - tw) / 2f
            WidgetTextAlign.RIGHT -> area.right - tw
        }
        val top = area.top + (area.height() - (fm.bottom - fm.top)) / 2f
        return RectF(left, top, left + tw, top + fm.bottom - fm.top)
    }

    private fun heatColor(tokens: Long, maxTokens: Long, style: HeatmapStyle, palette: TextPalette): Int {
        if (tokens <= 0L || maxTokens <= 0L) {
            return withAlpha(if (palette.isLightText) Color.WHITE else Color.BLACK, 46)
        }
        val fraction = sqrt(tokens.toDouble() / maxTokens.toDouble()).toFloat().coerceIn(0f, 1f)
        val levels = heatmapLevels(style)
        val index = (fraction * (levels.size - 1) + 0.5f).toInt().coerceIn(0, levels.lastIndex)
        return levels[index]
    }

    private fun cellStrokePaint(palette: TextPalette, cell: Float): Paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(0.7f, cell * 0.055f)
            color = withAlpha(if (palette.isLightText) Color.WHITE else Color.BLACK, 100)
        }

    private fun drawWeekHeatmap(
        canvas: Canvas,
        area: RectF,
        daily: List<DailyUsage>,
        align: WidgetTextAlign,
        labelSize: Float,
        palette: TextPalette,
        heatmapStyle: HeatmapStyle,
    ): RectF? {
        val days = daily.takeLast(7)
        if (days.isEmpty()) {
            drawChartMessage(canvas, "暂无数据", area, align, labelSize, palette)
            return messageBounds("暂无数据", area, align, labelSize)
        }
        val gap = max(1.6f, labelSize * 0.24f)
        val labelHeight = labelTextHeight(labelSize)
        val cellW = (area.width() - gap * 6f) / 7f
        val cellH = min(cellW, (area.height() - labelHeight - gap * 2f).coerceAtLeast(6f))
        val cell = max(4f, min(cellW, cellH))
        val totalW = cell * 7f + gap * 6f
        val totalH = cell + gap + labelHeight
        val left = when (align) {
            WidgetTextAlign.LEFT -> area.left
            WidgetTextAlign.CENTER -> area.left + (area.width() - totalW) / 2f
            WidgetTextAlign.RIGHT -> area.right - totalW
        }
        val top = area.top
        val maxTokens = days.maxOfOrNull { it.tokens } ?: 0L
        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val cellStroke = cellStrokePaint(palette, cell)
        val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = labelSize
            color = palette.tertiary
            textAlign = Paint.Align.CENTER
        }
        days.forEachIndexed { index, day ->
            val x = left + index * (cell + gap)
            cellPaint.color = heatColor(day.tokens, maxTokens, heatmapStyle, palette)
            val cellRect = RectF(x, top, x + cell, top + cell)
            canvas.drawRoundRect(cellRect, 2.5f, 2.5f, cellPaint)
            if (day.tokens <= 0L) canvas.drawRoundRect(cellRect, 2.5f, 2.5f, cellStroke)
            val label = dayLabel(day.date)
            if (label.isNotEmpty()) {
                val baseline = top + cell + gap - labelPaint.fontMetrics.top
                canvas.drawText(label, x + cell / 2f, baseline, labelPaint)
            }
        }
        return RectF(left, top, left + totalW, top + totalH)
    }

    private fun drawMonthHeatmap(
        canvas: Canvas,
        area: RectF,
        monthDaily: List<DailyUsage>,
        align: WidgetTextAlign,
        labelSize: Float,
        palette: TextPalette,
        heatmapStyle: HeatmapStyle,
    ): RectF? {
        val days = monthDaily
        if (days.isEmpty()) {
            drawChartMessage(canvas, "暂无数据", area, align, labelSize, palette)
            return messageBounds("暂无数据", area, align, labelSize)
        }
        val firstDate = runCatching { LocalDate.parse(days.first().date) }.getOrNull()
        val lead = firstDate?.dayOfWeek?.value?.minus(1) ?: 0
        val total = lead + days.size
        val rows = ceil(total / 7.0).toInt().coerceAtLeast(1)
        val gap = max(1.5f, labelSize * 0.22f)
        val cellByWidth = (area.width() - gap * 6f) / 7f
        val cellByHeight = (area.height() - gap * (rows - 1)) / rows
        val cell = max(3.5f, min(cellByWidth, cellByHeight))
        val totalW = cell * 7f + gap * 6f
        val totalH = cell * rows + gap * (rows - 1)
        val left = when (align) {
            WidgetTextAlign.LEFT -> area.left
            WidgetTextAlign.CENTER -> area.left + (area.width() - totalW) / 2f
            WidgetTextAlign.RIGHT -> area.right - totalW
        }
        val top = area.top
        val maxTokens = days.maxOfOrNull { it.tokens } ?: 0L
        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val cellStroke = cellStrokePaint(palette, cell)
        days.forEachIndexed { index, day ->
            val position = lead + index
            val col = position % 7
            val row = position / 7
            val x = left + col * (cell + gap)
            val y = top + row * (cell + gap)
            cellPaint.color = heatColor(day.tokens, maxTokens, heatmapStyle, palette)
            val cellRect = RectF(x, y, x + cell, y + cell)
            canvas.drawRoundRect(cellRect, 2f, 2f, cellPaint)
            if (day.tokens <= 0L) canvas.drawRoundRect(cellRect, 2f, 2f, cellStroke)
        }
        return RectF(left, top, left + totalW, top + totalH)
    }

    private fun drawWeekBars(
        canvas: Canvas,
        area: RectF,
        daily: List<DailyUsage>,
        align: WidgetTextAlign,
        labelSize: Float,
        palette: TextPalette,
        heatmapStyle: HeatmapStyle,
    ): RectF? {
        val days = daily.takeLast(7)
        if (days.isEmpty()) {
            drawChartMessage(canvas, "暂无数据", area, align, labelSize, palette)
            return messageBounds("暂无数据", area, align, labelSize)
        }
        val gap = max(2f, labelSize * 0.28f)
        val labelHeight = labelTextHeight(labelSize)
        val barW = (area.width() - gap * 6f) / 7f
        val chartH = (area.height() - labelHeight - gap * 2f).coerceAtLeast(8f)
        val totalW = barW * 7f + gap * 6f
        val left = when (align) {
            WidgetTextAlign.LEFT -> area.left
            WidgetTextAlign.CENTER -> area.left + (area.width() - totalW) / 2f
            WidgetTextAlign.RIGHT -> area.right - totalW
        }
        val bottom = area.top + chartH
        val maxTokens = days.maxOfOrNull { it.tokens } ?: 0L
        val barLevels = heatmapLevels(heatmapStyle)
        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = labelSize
            color = palette.tertiary
            textAlign = Paint.Align.CENTER
        }
        days.forEachIndexed { index, day ->
            val x = left + index * (barW + gap)
            val fraction = if (maxTokens <= 0L) 0f else (day.tokens.toDouble() / maxTokens).toFloat().coerceIn(0f, 1f)
            val barH = max(2f, chartH * fraction)
            val isToday = index == days.lastIndex
            barPaint.color = when {
                day.tokens <= 0L -> withAlpha(if (palette.isLightText) Color.WHITE else Color.BLACK, 46)
                isToday -> barLevels.last()
                else -> barLevels[1]
            }
            canvas.drawRoundRect(RectF(x, bottom - barH, x + barW, bottom), 2f, 2f, barPaint)
            val label = dayLabel(day.date)
            if (label.isNotEmpty()) {
                val baseline = bottom + gap - labelPaint.fontMetrics.top
                canvas.drawText(label, x + barW / 2f, baseline, labelPaint)
            }
        }
        return RectF(left, area.top, left + totalW, bottom + gap + labelHeight)
    }

    private fun labelTextHeight(size: Float): Float {
        val paint = TextPaint().apply { textSize = size }
        val fm = paint.fontMetrics
        return fm.bottom - fm.top
    }

    private fun dayLabel(date: String): String = runCatching {
        val d = LocalDate.parse(date)
        d.dayOfMonth.toString()
    }.getOrDefault("")

    private fun drawHighlight(canvas: Canvas, bounds: RectF) {
        val expanded = RectF(bounds.left - 3f, bounds.top - 2f, bounds.right + 3f, bounds.bottom + 2f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
            color = 0xFFFFC46B.toInt()
            pathEffect = DashPathEffect(floatArrayOf(4f, 3f), 0f)
        }
        canvas.drawRoundRect(expanded, 5f, 5f, paint)
    }

    // -------------------------------------------------------------- backdrop

    private fun drawBackdrop(
        canvas: Canvas,
        rect: RectF,
        minSide: Float,
        appearance: Appearance,
        palette: TextPalette,
        drawableImage: Bitmap?,
        imageAlpha: Int,
    ) {
        val radius = min(22f, minSide / 2f)
        val bgAlpha = (appearance.bgAlpha.coerceIn(0, 100) * 255f / 100f).roundToInt()
        val hasBg = bgAlpha > 0
        val hasImage = drawableImage != null && imageAlpha > 0
        if (!hasBg && !hasImage) return

        val path = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(path)
        val base = Color.rgb(
            Color.red(appearance.bgColorArgb),
            Color.green(appearance.bgColorArgb),
            Color.blue(appearance.bgColorArgb),
        )
        val darkBase = relativeLuminance(base) < TEXT_TONE_LUMINANCE_THRESHOLD
        if (hasBg) {
            val top = withAlpha(
                if (darkBase) mix(base, Color.WHITE, 0.12f) else mix(base, Color.WHITE, 0.05f),
                bgAlpha,
            )
            val middle = withAlpha(base, bgAlpha)
            val bottom = withAlpha(
                if (darkBase) mix(base, Color.rgb(8, 14, 52), 0.58f) else mix(base, Color.BLACK, 0.16f),
                bgAlpha,
            )
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, rect.right, rect.bottom,
                    intArrayOf(top, middle, bottom),
                    floatArrayOf(0f, 0.45f, 1f),
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRect(rect, paint)
        }

        if (hasBg && appearance.backgroundMode == BackgroundMode.MASCOT) {
            drawDecorations(canvas, rect, minSide, base, bgAlpha, appearance)
        }

        if (hasImage && drawableImage != null) {
            drawImage(canvas, drawableImage, appearance.backgroundMode, rect, imageAlpha, appearance)
        }

        val strength = if (hasBg) 1f else 0.45f
        val scrim = if (palette.isLightText) Color.BLACK else Color.WHITE
        val topAlpha = (0.20f * strength * 255f).roundToInt()
        val bottomAlpha = (0.22f * strength * 255f).roundToInt()
        val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, rect.bottom,
                intArrayOf(
                    withAlpha(scrim, topAlpha),
                    withAlpha(scrim, 0),
                    withAlpha(scrim, 0),
                    withAlpha(scrim, bottomAlpha),
                ),
                floatArrayOf(0f, 0.45f, 0.60f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(rect, scrimPaint)
        canvas.restore()

        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1f
            color = withAlpha(scrim, if (hasBg) 42 else 28)
        }
        val inset = stroke.strokeWidth / 2f
        canvas.drawRoundRect(
            RectF(inset, inset, rect.right - inset, rect.bottom - inset),
            (radius - inset).coerceAtLeast(0f),
            (radius - inset).coerceAtLeast(0f),
            stroke,
        )
    }

    private fun drawDecorations(
        canvas: Canvas,
        rect: RectF,
        minSide: Float,
        base: Int,
        bgAlpha: Int,
        appearance: Appearance,
    ) {
        val scale = bgAlpha / 255f
        val mascotRect = transformedMascotRect(rect, appearance)
        val glowAlpha = (95f * scale).roundToInt().coerceIn(0, 255)
        if (glowAlpha > 0) {
            val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    mascotRect.centerX(), mascotRect.centerY(), minSide * 0.55f,
                    intArrayOf(withAlpha(mix(base, Color.WHITE, 0.55f), glowAlpha), withAlpha(Color.WHITE, 0)),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawCircle(mascotRect.centerX(), mascotRect.centerY(), minSide * 0.55f, glowPaint)
        }
        val dotAlpha = (24f * scale).roundToInt().coerceIn(0, 255)
        if (dotAlpha > 0) {
            val spacing = max(minSide * 0.085f, 5f)
            val dotRadius = max(minSide * 0.0062f, 0.6f)
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(Color.WHITE, dotAlpha) }
            var y = spacing * 0.55f
            while (y < rect.bottom) {
                var x = spacing * 0.55f
                while (x < rect.right) {
                    canvas.drawCircle(x, y, dotRadius, dotPaint)
                    x += spacing
                }
                y += spacing
            }
        }
        val sparklePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(Color.WHITE, (85f * scale).roundToInt())
        }
        val r1 = minSide * 0.034f
        val sx1 = (mascotRect.left + mascotRect.width() * 0.02f).coerceIn(r1 + 2f, rect.right - r1 - 2f)
        val sy1 = (mascotRect.top - mascotRect.height() * 0.05f).coerceIn(r1 + 2f, rect.bottom - r1 - 2f)
        val r2 = minSide * 0.019f
        val sx2 = (mascotRect.left + mascotRect.width() * 0.62f).coerceIn(r2 + 2f, rect.right - r2 - 2f)
        val sy2 = (mascotRect.top - mascotRect.height() * 0.18f).coerceIn(r2 + 2f, rect.bottom - r2 - 2f)
        drawSparkle(canvas, sx1, sy1, r1, sparklePaint)
        drawSparkle(canvas, sx2, sy2, r2, sparklePaint)
    }

    private fun mascotRectFor(rect: RectF, aspect: Float = MASCOT_ASPECT): RectF {
        val width = rect.width()
        val height = rect.height()
        val minSide = min(width, height)
        val mascotH = min(height * 0.36f, minSide * 0.55f)
        val mascotW = mascotH * aspect
        val right = rect.right - width * 0.035f
        val bottom = rect.bottom - height * 0.03f
        return RectF(right - mascotW, bottom - mascotH, right, bottom)
    }

    /** Applies the user's image size / position to a base rectangle. */
    private fun transformedRect(base: RectF, widgetRect: RectF, appearance: Appearance): RectF {
        val factor = appearance.imageScalePercent / 100f
        val width = base.width() * factor
        val height = base.height() * factor
        val centerX = base.centerX() + appearance.imageOffsetXPercent / 100f * widgetRect.width() * 0.5f
        val centerY = base.centerY() + appearance.imageOffsetYPercent / 100f * widgetRect.height() * 0.5f
        return RectF(centerX - width / 2f, centerY - height / 2f, centerX + width / 2f, centerY + height / 2f)
    }

    private fun transformedMascotRect(rect: RectF, appearance: Appearance): RectF =
        transformedRect(mascotRectFor(rect), rect, appearance)

    private fun drawSparkle(canvas: Canvas, cx: Float, cy: Float, radius: Float, paint: Paint) {
        val inner = radius * 0.26f
        val path = Path().apply {
            moveTo(cx, cy - radius)
            lineTo(cx + inner, cy - inner)
            lineTo(cx + radius, cy)
            lineTo(cx + inner, cy + inner)
            lineTo(cx, cy + radius)
            lineTo(cx - inner, cy + inner)
            lineTo(cx - radius, cy)
            lineTo(cx - inner, cy - inner)
            close()
        }
        canvas.drawPath(path, paint)
    }

    private fun drawImage(
        canvas: Canvas,
        bitmap: Bitmap,
        mode: BackgroundMode,
        rect: RectF,
        alpha: Int,
        appearance: Appearance,
    ) {
        if (bitmap.width <= 0 || bitmap.height <= 0) return
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { this.alpha = alpha }
        val dst: RectF
        if (mode == BackgroundMode.CUSTOM) {
            // "cover" at 100%, then the user's size and position are applied.
            val coverScale = max(rect.width() / bitmap.width, rect.height() / bitmap.height)
            val sampleScale = coverScale * (appearance.imageScalePercent / 100f)
            val drawW = bitmap.width * sampleScale
            val drawH = bitmap.height * sampleScale
            val centerX = rect.centerX() + appearance.imageOffsetXPercent / 100f * rect.width() * 0.5f
            val centerY = rect.centerY() + appearance.imageOffsetYPercent / 100f * rect.height() * 0.5f
            dst = RectF(centerX - drawW / 2f, centerY - drawH / 2f, centerX + drawW / 2f, centerY + drawH / 2f)
        } else {
            val aspect = bitmap.width.toFloat() / bitmap.height.toFloat()
            dst = transformedRect(mascotRectFor(rect, aspect), rect, appearance)
            paint.isFilterBitmap = false
            paint.isAntiAlias = false
        }
        canvas.drawBitmap(bitmap, null, dst, paint)
    }

    private fun mascotRes(mood: MascotMood): Int = when (mood) {
        MascotMood.HAPPY -> R.drawable.mascot_happy
        MascotMood.SLEEPY -> R.drawable.mascot_sleepy
        MascotMood.DIZZY -> R.drawable.mascot_dizzy
    }

    private fun decodeSampledResource(context: Context, resId: Int, maxDim: Int): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeResource(context.resources, resId, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            val longest = max(bounds.outWidth, bounds.outHeight)
            while (longest / (sample * 2) > maxDim) sample *= 2
            val options = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeResource(context.resources, resId, options)
        } catch (_: Throwable) {
            null
        }
    }

    private fun mix(color: Int, other: Int, fraction: Float): Int {
        fun channel(value: Int, target: Int): Int =
            (value * (1f - fraction) + target * fraction).roundToInt().coerceIn(0, 255)
        return Color.rgb(
            channel(Color.red(color), Color.red(other)),
            channel(Color.green(color), Color.green(other)),
            channel(Color.blue(color), Color.blue(other)),
        )
    }

    private fun withAlpha(color: Int, alpha: Int): Int {
        val a = alpha.coerceIn(0, 255)
        return (a shl 24) or (color and 0x00FFFFFF)
    }
}
