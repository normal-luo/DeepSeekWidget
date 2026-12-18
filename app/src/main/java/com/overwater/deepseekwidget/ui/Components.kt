package com.overwater.deepseekwidget.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.overwater.deepseekwidget.R
import com.overwater.deepseekwidget.core.Appearance
import com.overwater.deepseekwidget.core.MascotMood
import com.overwater.deepseekwidget.core.resolveTextPalette
import com.overwater.deepseekwidget.data.CustomImageStore
import com.overwater.deepseekwidget.widget.WidgetBackgroundRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
 * Preview used in the appearance editor and the widget configuration screen.
 * It renders the exact same bitmap as the home-screen widget (same renderer),
 * with sample texts overlaid in Compose.
 */
@Composable
fun WidgetPreview(
    appearance: Appearance,
    mood: MascotMood,
    customImageVersion: Int,
    pendingImageBytes: ByteArray?,
    modifier: Modifier = Modifier,
    size: Dp = 184.dp,
) {
    val context = LocalContext.current
    val palette = resolveTextPalette(appearance)
    val primary = Color(palette.primary)
    val secondary = Color(palette.secondary)
    val tertiary = Color(palette.tertiary)
    val background by produceState<ImageBitmap?>(
        initialValue = null,
        appearance,
        mood,
        customImageVersion,
        pendingImageBytes?.contentHashCode(),
        size,
    ) {
        value = withContext(Dispatchers.Default) {
            val px = (size.value * context.resources.displayMetrics.density).roundToInt().coerceAtLeast(1)
            val pending = pendingImageBytes?.let { CustomImageStore.decodeSampledBytes(it, px) }
            try {
                WidgetBackgroundRenderer.render(
                    context = context,
                    appearance = appearance,
                    mood = mood,
                    widthPx = px,
                    heightPx = px,
                    customImage = pending,
                ).asImageBitmap()
            } catch (_: Throwable) {
                null
            } finally {
                pending?.recycle()
            }
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(22.dp)),
    ) {
        background?.let {
            Image(
                bitmap = it,
                contentDescription = "小组件外观预览",
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.FillBounds,
            )
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 12.dp, top = 9.dp, end = 10.dp, bottom = 7.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "DeepSeek · 余额",
                    color = secondary,
                    fontSize = 9.sp,
                    lineHeight = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
                SoftTag(text = "预览", background = AppColors.Ice)
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = "¥ 12.34",
                color = primary,
                fontSize = 28.sp,
                lineHeight = 32.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            Text(
                text = "今日 1.2万 tokens · ¥1.20",
                color = secondary,
                fontSize = 10.sp,
                lineHeight = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "本月 8.6万 tokens · ¥7.80",
                color = secondary,
                fontSize = 10.sp,
                lineHeight = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.weight(1f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "刚刚更新",
                    color = tertiary,
                    fontSize = 9.sp,
                    lineHeight = 11.sp,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("↻", color = secondary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun HeroGradient(): Brush = Brush.linearGradient(
    colors = listOf(Color(0xFF4D6BFE), Color(0xFF3448D8), Color(0xFF1E2F8F)),
)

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
