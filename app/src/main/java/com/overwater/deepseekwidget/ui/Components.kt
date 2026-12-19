package com.overwater.deepseekwidget.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.overwater.deepseekwidget.R
import com.overwater.deepseekwidget.core.Appearance
import com.overwater.deepseekwidget.core.BadgeStyle
import com.overwater.deepseekwidget.core.DailyUsage
import com.overwater.deepseekwidget.core.HomeCardStyle
import com.overwater.deepseekwidget.core.MascotMood
import com.overwater.deepseekwidget.core.WidgetSection
import com.overwater.deepseekwidget.core.WidgetSnapshot
import com.overwater.deepseekwidget.core.WidgetStatus
import com.overwater.deepseekwidget.core.WidgetStatusInfo
import com.overwater.deepseekwidget.data.HomeImageStore
import com.overwater.deepseekwidget.widget.WidgetRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

@DrawableRes
fun mascotRes(mood: MascotMood): Int = when (mood) {
    MascotMood.HAPPY -> R.drawable.mascot_happy
    MascotMood.SLEEPY -> R.drawable.mascot_sleepy
    MascotMood.DIZZY -> R.drawable.mascot_dizzy
}

@Composable
fun BackHeader(
    title: String,
    onBack: () -> Unit,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(start = 4.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回", tint = AppColors.Ink)
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = AppColors.Ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        trailing()
    }
}

@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = AppColors.Card),
        border = BorderStroke(1.dp, AppColors.Outline.copy(alpha = 0.65f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

@Composable
fun SoftTag(
    text: String,
    background: Color,
    foreground: Color = AppColors.Ink,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(background)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, color = foreground, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/**
 * Live preview of the 2x2 widget. It calls the same [WidgetRenderer] as the
 * launcher widget (with sample data), so fonts, boxes, charts and per-section
 * offsets match the home screen. Pass [onSectionDrag] to drag the selected
 * section; returned deltas are in the renderer's virtual dp units.
 */
@Composable
fun WidgetPreview(
    appearance: Appearance,
    customImageVersion: Int,
    modifier: Modifier = Modifier,
    size: Dp = 184.dp,
    highlight: WidgetSection? = null,
    onSectionDrag: ((Float, Float) -> Unit)? = null,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val sizePx = with(density) { size.toPx() }
    val now = remember { System.currentTimeMillis() }
    val preview by produceState<ImageBitmap?>(
        initialValue = null,
        appearance,
        customImageVersion,
        highlight,
        sizePx,
    ) {
        value = withContext(Dispatchers.Default) {
            try {
                val px = sizePx.roundToInt().coerceIn(1, 512)
                WidgetRenderer.render(
                    context = context,
                    appearance = appearance,
                    snapshot = samplePreviewSnapshot(now),
                    hasCredentials = true,
                    hasPlatformCredential = true,
                    statusInfo = WidgetStatusInfo(
                        status = WidgetStatus.NORMAL,
                        badgeText = "",
                        badgeStyle = BadgeStyle.NONE,
                        mascotMood = MascotMood.HAPPY,
                        showRefresh = true,
                    ),
                    widthPx = px,
                    heightPx = px,
                    nowMillis = now,
                    refreshingSince = 0L,
                    highlight = highlight,
                ).asImageBitmap()
            } catch (_: Throwable) {
                null
            }
        }
    }

    val dragModifier = if (onSectionDrag != null && sizePx > 0f) {
        val scale = sizePx / WidgetRenderer.REFERENCE_DP
        Modifier.pointerInput(onSectionDrag, scale) {
            detectDragGestures { change, dragAmount ->
                change.consume()
                onSectionDrag(dragAmount.x / scale, dragAmount.y / scale)
            }
        }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(22.dp))
            .then(dragModifier),
    ) {
        preview?.let {
            Image(
                bitmap = it,
                contentDescription = "小组件外观预览",
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.FillBounds,
            )
        }
    }
}

private fun samplePreviewSnapshot(now: Long): WidgetSnapshot {
    val today = LocalDate.now(ZoneId.of("Asia/Shanghai"))
    val weekTokens = listOf(42000L, 18000L, 96000L, 54000L, 30000L, 88000L, 120000L)
    val daily = weekTokens.mapIndexed { index, tokens ->
        val date = today.minusDays((weekTokens.lastIndex - index).toLong())
        DailyUsage(date.toString(), tokens, BigDecimal(tokens).movePointLeft(5))
    }
    val monthDaily = (1..today.dayOfMonth).map { day ->
        val tokens = if (day == today.dayOfMonth) 120000L else 24000L + ((day * 7919L) % 46000L)
        DailyUsage(today.withDayOfMonth(day).toString(), tokens, BigDecimal(tokens).movePointLeft(5))
    }
    return WidgetSnapshot(
        configured = true,
        balance = BigDecimal("12.34"),
        currency = "CNY",
        granted = BigDecimal("0.00"),
        toppedUp = BigDecimal("12.34"),
        todayTokens = 120000L,
        todayCost = BigDecimal("1.20"),
        monthTokens = 860000L,
        monthCost = BigDecimal("7.80"),
        email = "",
        daily = daily,
        monthDaily = monthDaily,
        updatedAt = now - 120_000L,
        lastAttemptAt = now - 120_000L,
    )
}

@Composable
fun HeroGradient(): Brush = Brush.linearGradient(
    colors = listOf(Color(0xFF4D6BFE), Color(0xFF3448D8), Color(0xFF1E2F8F)),
)

/**
 * Background for the home-screen balance card (and its live preview): a solid
 * colour plus an optional user picture. No mascot is drawn here.
 */
@Composable
fun HomeCardBackground(
    style: HomeCardStyle,
    imageVersion: Int,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val image by produceState<ImageBitmap?>(
        initialValue = null,
        style.imageEnabled,
        imageVersion,
    ) {
        value = if (!style.imageEnabled) {
            null
        } else {
            withContext(Dispatchers.IO) {
                HomeImageStore.loadBitmap(context, HomeImageStore.MAX_DIMENSION)?.asImageBitmap()
            }
        }
    }
    Box(modifier = modifier.background(Color(style.bgColorArgb))) {
        val bitmap = image
        if (style.imageEnabled && bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        val factor = style.imageScalePercent / 100f
                        scaleX = factor
                        scaleY = factor
                        translationX = style.imageOffsetXPercent / 100f * size.width * 0.5f
                        translationY = style.imageOffsetYPercent / 100f * size.height * 0.5f
                        alpha = style.imageAlpha / 100f
                    },
            )
        }
    }
}

@Composable
fun VerticalSpacer(height: Dp) {
    Spacer(Modifier.height(height))
}

@Composable
fun HorizontalGap(width: Dp) {
    Spacer(Modifier.width(width))
}

@Composable
fun RowGap() {
    Spacer(Modifier.width(10.dp))
}

@Composable
fun LabelValue(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = AppColors.Muted)
        Text(value, style = MaterialTheme.typography.titleMedium, color = AppColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
