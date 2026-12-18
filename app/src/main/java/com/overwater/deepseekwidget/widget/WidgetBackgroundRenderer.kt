package com.overwater.deepseekwidget.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import com.overwater.deepseekwidget.R
import com.overwater.deepseekwidget.core.Appearance
import com.overwater.deepseekwidget.core.BackgroundMode
import com.overwater.deepseekwidget.core.MascotMood
import com.overwater.deepseekwidget.core.TEXT_TONE_LUMINANCE_THRESHOLD
import com.overwater.deepseekwidget.core.relativeLuminance
import com.overwater.deepseekwidget.core.resolveTextPalette
import com.overwater.deepseekwidget.data.CustomImageStore
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Draws the whole widget backdrop (rounded colour/gradient, tech decorations,
 * optional image and scrim) into one bitmap. RemoteViews then only overlays
 * native TextViews, so dynamic corner radii/alpha work on every launcher.
 */
object WidgetBackgroundRenderer {
    /** Aspect ratio of the DeepSeek Whale Pet frames (144x176). */
    const val MASCOT_ASPECT = 144f / 176f

    fun render(
        context: Context,
        appearance: Appearance,
        mood: MascotMood,
        widthPx: Int,
        heightPx: Int,
        customImage: Bitmap? = null,
    ): Bitmap {
        val safe = appearance.safe()
        val width = widthPx.coerceAtLeast(1)
        val height = heightPx.coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val density = context.resources.displayMetrics.density
        val radius = min(22f * density, min(width, height) / 2f)
        val rect = RectF(0f, 0f, width.toFloat(), height.toFloat())
        val palette = resolveTextPalette(safe)
        val bgAlpha = (safe.bgAlpha.coerceIn(0, 100) * 255f / 100f).roundToInt()
        val imageAlpha = (safe.imageAlpha.coerceIn(0, 100) * 255f / 100f).roundToInt()
        val hasBg = bgAlpha > 0
        val imageMode = safe.backgroundMode
        val minSide = min(width, height).toFloat()

        var ownedImage: Bitmap? = null
        try {
            var drawableImage: Bitmap? = null
            if (imageMode == BackgroundMode.MASCOT && imageAlpha > 0) {
                drawableImage = decodeSampledResource(context, mascotRes(mood), max(width, height))
                ownedImage = drawableImage
            } else if (imageMode == BackgroundMode.CUSTOM && imageAlpha > 0) {
                drawableImage = customImage ?: CustomImageStore.loadBitmap(context, max(width, height))?.also {
                    ownedImage = it
                }
            }
            val hasImage = drawableImage != null && imageAlpha > 0

            val path = Path().apply {
                addRoundRect(rect, radius, radius, Path.Direction.CW)
            }
            if (hasImage || hasBg) {
                canvas.save()
                canvas.clipPath(path)
                val base = Color.rgb(
                    Color.red(safe.bgColorArgb),
                    Color.green(safe.bgColorArgb),
                    Color.blue(safe.bgColorArgb),
                )
                val darkBase = relativeLuminance(base) < TEXT_TONE_LUMINANCE_THRESHOLD
                if (hasBg) {
                    // DeepSeek-blue tech look: lighter top, saturated middle, deep bottom.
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
                            0f, 0f, width.toFloat(), height.toFloat(),
                            intArrayOf(top, middle, bottom),
                            floatArrayOf(0f, 0.45f, 1f),
                            Shader.TileMode.CLAMP,
                        )
                    }
                    canvas.drawRect(rect, paint)
                }

                // Tech decorations only for the built-in mascot, so user images stay untouched.
                if (hasBg && imageMode == BackgroundMode.MASCOT) {
                    drawDecorations(canvas, rect, minSide, base, bgAlpha)
                }

                if (hasImage && drawableImage != null) {
                    drawImage(canvas, drawableImage, imageMode, rect, imageAlpha)
                }

                // Subtle readability scrim; weaker when there is no colour layer.
                val strength = if (hasBg) 1f else 0.45f
                val scrim = if (palette.isLightText) Color.BLACK else Color.WHITE
                val topAlpha = (0.20f * strength * 255f).roundToInt()
                val bottomAlpha = (0.22f * strength * 255f).roundToInt()
                val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f, 0f, 0f, height.toFloat(),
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

                // Hairline rounded border for definition on busy wallpapers.
                val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = max(1f, density)
                    color = withAlpha(scrim, if (hasBg) 42 else 28)
                }
                val inset = stroke.strokeWidth / 2f
                canvas.drawRoundRect(
                    RectF(inset, inset, width - inset, height - inset),
                    (radius - inset).coerceAtLeast(0f),
                    (radius - inset).coerceAtLeast(0f),
                    stroke,
                )
            }
        } finally {
            ownedImage?.let { if (!it.isRecycled) it.recycle() }
        }
        return bitmap
    }

    /** Width in pixels that the bottom row should leave free for the mascot. */
    fun footerReservePx(widthPx: Int, heightPx: Int): Int {
        val width = widthPx.coerceAtLeast(1).toFloat()
        val height = heightPx.coerceAtLeast(1).toFloat()
        val minSide = min(width, height)
        val mascotH = min(height * 0.36f, minSide * 0.55f)
        return (mascotH * MASCOT_ASPECT + minSide * 0.03f).roundToInt()
    }

    private fun mascotRes(mood: MascotMood): Int = when (mood) {
        MascotMood.HAPPY -> R.drawable.mascot_happy
        MascotMood.SLEEPY -> R.drawable.mascot_sleepy
        MascotMood.DIZZY -> R.drawable.mascot_dizzy
    }

    private fun drawDecorations(canvas: Canvas, rect: RectF, minSide: Float, base: Int, bgAlpha: Int) {
        val scale = bgAlpha / 255f
        val mascotRect = mascotRectFor(rect, MASCOT_ASPECT)

        // Soft white-blue bloom behind the mascot.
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

        // Dot matrix: a subtle "circuit / data" texture.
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

        // Two four-point sparkles above the mascot.
        val sparklePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(Color.WHITE, (85f * scale).roundToInt()) }
        val r1 = minSide * 0.034f
        val sx1 = (mascotRect.left + mascotRect.width() * 0.02f).coerceIn(r1 + 2f, rect.right - r1 - 2f)
        val sy1 = (mascotRect.top - mascotRect.height() * 0.05f).coerceIn(r1 + 2f, rect.bottom - r1 - 2f)
        val r2 = minSide * 0.019f
        val sx2 = (mascotRect.left + mascotRect.width() * 0.62f).coerceIn(r2 + 2f, rect.right - r2 - 2f)
        val sy2 = (mascotRect.top - mascotRect.height() * 0.18f).coerceIn(r2 + 2f, rect.bottom - r2 - 2f)
        drawSparkle(canvas, sx1, sy1, r1, sparklePaint)
        drawSparkle(canvas, sx2, sy2, r2, sparklePaint)
    }

    private fun mascotRectFor(rect: RectF, aspect: Float): RectF {
        val width = rect.width()
        val height = rect.height()
        val minSide = min(width, height)
        val mascotH = min(height * 0.36f, minSide * 0.55f)
        val mascotW = mascotH * aspect
        val right = rect.right - width * 0.035f
        val bottom = rect.bottom - height * 0.03f
        return RectF(right - mascotW, bottom - mascotH, right, bottom)
    }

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

    private fun drawImage(canvas: Canvas, bitmap: Bitmap, mode: BackgroundMode, rect: RectF, alpha: Int) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { this.alpha = alpha }
        if (mode == BackgroundMode.CUSTOM) {
            if (bitmap.width <= 0 || bitmap.height <= 0) return
            val width = rect.width()
            val height = rect.height()
            val scale = max(width / bitmap.width, height / bitmap.height)
            val srcW = (width / scale).roundToInt().coerceIn(1, bitmap.width)
            val srcH = (height / scale).roundToInt().coerceIn(1, bitmap.height)
            val srcLeft = ((bitmap.width - srcW) / 2f).roundToInt()
            val srcTop = ((bitmap.height - srcH) / 2f).roundToInt()
            canvas.drawBitmap(
                bitmap,
                Rect(srcLeft, srcTop, srcLeft + srcW, srcTop + srcH),
                Rect(0, 0, rect.width().roundToInt(), rect.height().roundToInt()),
                paint,
            )
        } else {
            if (bitmap.width <= 0 || bitmap.height <= 0) return
            // Mascot: bottom-right sticker, original aspect, nearest-neighbour for pixel art.
            val mascotH = min(rect.height() * 0.36f, min(rect.width(), rect.height()) * 0.55f)
            val aspect = bitmap.width.toFloat() / bitmap.height.toFloat()
            val mascotW = mascotH * aspect
            val right = rect.right - rect.width() * 0.035f
            val bottom = rect.bottom - rect.height() * 0.03f
            val dst = RectF(right - mascotW, bottom - mascotH, right, bottom)
            paint.isFilterBitmap = false
            paint.isAntiAlias = false
            canvas.drawBitmap(bitmap, null, dst, paint)
        }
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
