package com.overwater.deepseekwidget.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.overwater.deepseekwidget.core.Appearance
import com.overwater.deepseekwidget.core.BackgroundMode
import com.overwater.deepseekwidget.core.HeatmapStyle
import com.overwater.deepseekwidget.core.MAX_IMAGE_OFFSET_PERCENT
import com.overwater.deepseekwidget.core.MAX_IMAGE_SCALE_PERCENT
import com.overwater.deepseekwidget.core.MIN_IMAGE_SCALE_PERCENT
import com.overwater.deepseekwidget.core.PRESET_BACKGROUND_COLORS
import com.overwater.deepseekwidget.core.PRESET_TEXT_BOX_COLORS
import com.overwater.deepseekwidget.core.PRESET_TEXT_COLORS
import com.overwater.deepseekwidget.core.TextTone
import com.overwater.deepseekwidget.core.WidgetContent
import com.overwater.deepseekwidget.core.colorToHex
import com.overwater.deepseekwidget.core.heatmapLevels
import com.overwater.deepseekwidget.core.parseHexColor
import com.overwater.deepseekwidget.core.resolveTextPalette
import kotlin.math.roundToInt

/** Widget content picker + heatmap preset palette swatches. Shown as its own collapsible card. */
@Composable
fun WidgetContentControls(
    appearance: Appearance,
    onChange: (Appearance) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            "余额始终显示；可以选择精简卡片，或在余额下方显示热力图 / 柱状图（图表需要平台登录数据）。",
            style = MaterialTheme.typography.labelSmall,
            color = AppColors.Muted,
            lineHeight = 16.sp,
        )
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            WidgetContent.entries.forEach { content ->
                FilterChip(
                    selected = appearance.content == content,
                    onClick = { onChange(appearance.copy(content = content)) },
                    label = { Text(widgetContentLabel(content)) },
                )
            }
        }
        Text(
            widgetContentDescription(appearance.content),
            style = MaterialTheme.typography.labelSmall,
            color = AppColors.Muted,
            lineHeight = 16.sp,
        )

        Spacer(Modifier.height(12.dp))
        Text("图表配色", style = MaterialTheme.typography.titleSmall, color = AppColors.Ink)
        Spacer(Modifier.height(2.dp))
        Text(
            "热力图和周柱状图用同一套配色，用量越大颜色越亮；未使用的格子会显示为半透明空色。",
            style = MaterialTheme.typography.labelSmall,
            color = AppColors.Muted,
            lineHeight = 16.sp,
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            HeatmapStyle.entries.forEach { style ->
                val selected = appearance.heatmapStyle == style
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onChange(appearance.copy(heatmapStyle = style)) }
                        .padding(4.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) AppColors.Blue else AppColors.Outline,
                                shape = RoundedCornerShape(10.dp),
                            )
                            .padding(3.dp),
                    ) {
                        heatmapLevels(style).forEach { level ->
                            Box(
                                modifier = Modifier
                                    .size(width = 13.dp, height = 26.dp)
                                    .background(Color(level)),
                            )
                        }
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        heatmapStyleLabel(style),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) AppColors.Blue else AppColors.Muted,
                    )
                }
            }
        }
    }
}

/** Background colour, pattern, picture and picture transform. */
@Composable
fun BackgroundControls(
    appearance: Appearance,
    onChange: (Appearance) -> Unit,
    customImageAvailable: Boolean,
    onPickImage: () -> Unit,
    onRemoveCustomImage: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text("背景颜色", style = MaterialTheme.typography.titleSmall, color = AppColors.Ink)
        Spacer(Modifier.height(3.dp))
        Text(
            "选一个预设色，或在下方输入 HEX 色值。",
            style = MaterialTheme.typography.labelSmall,
            color = AppColors.Muted,
            lineHeight = 16.sp,
        )
        Spacer(Modifier.height(8.dp))
        ColorSwatchGrid(PRESET_BACKGROUND_COLORS, appearance.bgColorArgb) { argb ->
            onChange(appearance.copy(bgColorArgb = argb))
        }
        Spacer(Modifier.height(4.dp))
        HexColorField(
            label = "自定义背景颜色（HEX）",
            example = "#4D6BFE",
            colorArgb = appearance.bgColorArgb,
            onColor = { onChange(appearance.copy(bgColorArgb = it)) },
        )
        Spacer(Modifier.height(6.dp))
        AppearanceSlider(
            label = "背景不透明度",
            value = appearance.bgAlpha,
            hint = "0% 时背景完全透明，透出桌面壁纸；100% 时完全不透明。",
            onChange = { onChange(appearance.copy(bgAlpha = it)) },
        )

        Spacer(Modifier.height(8.dp))
        Text("背景图案", style = MaterialTheme.typography.titleSmall, color = AppColors.Ink)
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = appearance.backgroundMode == BackgroundMode.MASCOT,
                onClick = { onChange(appearance.copy(backgroundMode = BackgroundMode.MASCOT)) },
                label = { Text("鲸鱼娘") },
            )
            FilterChip(
                selected = appearance.backgroundMode == BackgroundMode.CUSTOM,
                onClick = {
                    if (customImageAvailable) {
                        onChange(appearance.copy(backgroundMode = BackgroundMode.CUSTOM))
                    } else {
                        onPickImage()
                    }
                },
                label = { Text("自选图片") },
            )
            FilterChip(
                selected = appearance.backgroundMode == BackgroundMode.NONE,
                onClick = { onChange(appearance.copy(backgroundMode = BackgroundMode.NONE)) },
                label = { Text("无背景图") },
            )
        }
        Spacer(Modifier.height(4.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Button(
                onClick = onPickImage,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Text(if (customImageAvailable) "选择/更换图片" else "选择图片", fontSize = 13.sp)
            }
            if (customImageAvailable) {
                TextButton(onClick = onRemoveCustomImage) {
                    Text("移除图片", color = AppColors.Error, fontSize = 13.sp)
                }
            }
        }
        Text(
            when {
                appearance.backgroundMode == BackgroundMode.CUSTOM && !customImageAvailable ->
                    "还没有可选图片，请先点“选择图片”。"
                customImageAvailable ->
                    "选图后会进入裁剪页，按 2×2 的正方形比例裁好再保存；图片只保存在本机应用目录，小组件不会读取相册。"
                else ->
                    "可以从系统相册选一张图，裁剪成正方形后作为背景；图片只会保存在本机。"
            },
            style = MaterialTheme.typography.labelSmall,
            color = AppColors.Muted,
            lineHeight = 16.sp,
        )

        if (appearance.backgroundMode != BackgroundMode.NONE) {
            Spacer(Modifier.height(8.dp))
            AppearanceSlider(
                label = "图片不透明度",
                value = appearance.imageAlpha,
                hint = if (appearance.backgroundMode == BackgroundMode.MASCOT) {
                    "控制鲸鱼娘的可见程度。"
                } else {
                    "控制自选背景图的可见程度。"
                },
                onChange = { onChange(appearance.copy(imageAlpha = it)) },
            )

            Spacer(Modifier.height(6.dp))
            Text("图片大小与位置", style = MaterialTheme.typography.titleSmall, color = AppColors.Ink)
            Spacer(Modifier.height(2.dp))
            Text(
                "100% 为默认大小；位置 0% 居中，正数向右/向下，负数向左/向上。自选图片在 100% 时正好铺满卡片，小于 100% 会露出底色。",
                style = MaterialTheme.typography.labelSmall,
                color = AppColors.Muted,
                lineHeight = 16.sp,
            )
            FloatSlider(
                label = "图片大小：${appearance.imageScalePercent}%",
                value = appearance.imageScalePercent.toFloat(),
                valueRange = MIN_IMAGE_SCALE_PERCENT.toFloat()..MAX_IMAGE_SCALE_PERCENT.toFloat(),
                onChange = { onChange(appearance.copy(imageScalePercent = it.roundToInt())) },
            )
            FloatSlider(
                label = "水平位置：${signedPercent(appearance.imageOffsetXPercent)}",
                value = appearance.imageOffsetXPercent.toFloat(),
                valueRange = -MAX_IMAGE_OFFSET_PERCENT.toFloat()..MAX_IMAGE_OFFSET_PERCENT.toFloat(),
                onChange = { onChange(appearance.copy(imageOffsetXPercent = it.roundToInt())) },
            )
            FloatSlider(
                label = "垂直位置：${signedPercent(appearance.imageOffsetYPercent)}",
                value = appearance.imageOffsetYPercent.toFloat(),
                valueRange = -MAX_IMAGE_OFFSET_PERCENT.toFloat()..MAX_IMAGE_OFFSET_PERCENT.toFloat(),
                onChange = { onChange(appearance.copy(imageOffsetYPercent = it.roundToInt())) },
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(
                    onClick = {
                        onChange(
                            appearance.copy(
                                imageScalePercent = 100,
                                imageOffsetXPercent = 0,
                                imageOffsetYPercent = 0,
                            ),
                        )
                    },
                ) {
                    Text("重置图片大小和位置", fontSize = 12.sp)
                }
            }
        }
    }
}

/** Text colour mode + custom palette. */
@Composable
fun TextControls(
    appearance: Appearance,
    onChange: (Appearance) -> Unit,
) {
    val palette = resolveTextPalette(appearance)
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = appearance.textTone == TextTone.AUTO,
                onClick = { onChange(appearance.copy(textTone = TextTone.AUTO)) },
                label = { Text("自动") },
            )
            FilterChip(
                selected = appearance.textTone == TextTone.LIGHT,
                onClick = { onChange(appearance.copy(textTone = TextTone.LIGHT)) },
                label = { Text("浅色文字") },
            )
            FilterChip(
                selected = appearance.textTone == TextTone.DARK,
                onClick = { onChange(appearance.copy(textTone = TextTone.DARK)) },
                label = { Text("深色文字") },
            )
            FilterChip(
                selected = appearance.textTone == TextTone.CUSTOM,
                onClick = { onChange(appearance.copy(textTone = TextTone.CUSTOM)) },
                label = { Text("自定义颜色") },
            )
        }
        if (appearance.textTone == TextTone.CUSTOM) {
            Spacer(Modifier.height(4.dp))
            ColorSwatchGrid(PRESET_TEXT_COLORS, appearance.textColorArgb) { argb ->
                onChange(appearance.copy(textTone = TextTone.CUSTOM, textColorArgb = argb))
            }
            HexColorField(
                label = "自定义文字颜色（HEX）",
                example = "#F7FAFF",
                colorArgb = appearance.textColorArgb,
                onColor = { onChange(appearance.copy(textTone = TextTone.CUSTOM, textColorArgb = it)) },
            )
        }
        Text(
            when (appearance.textTone) {
                TextTone.CUSTOM -> "当前文字颜色：${colorToHex(appearance.textColorArgb)}（可继续微调，确保和背景/图片有足够对比）。"
                else -> "自动模式会根据背景色亮度选择浅色或深色文字；当前文字颜色：${if (palette.isLightText) "浅色" else "深色"}。如果和背景重合，可以切到“自定义颜色”。"
            },
            style = MaterialTheme.typography.labelSmall,
            color = AppColors.Muted,
            lineHeight = 16.sp,
        )
    }
}

/** Shared text-box colour/opacity; which sections get a box is chosen per section. */
@Composable
fun TextBoxControls(
    appearance: Appearance,
    onChange: (Appearance) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            "这里统一设置文字底框的颜色和不透明度。哪些段落使用底框，请到“逐段样式 → 文字背景框”里按段开启。",
            style = MaterialTheme.typography.labelSmall,
            color = AppColors.Muted,
            lineHeight = 16.sp,
        )
        Spacer(Modifier.height(8.dp))
        Text("背景框颜色", style = MaterialTheme.typography.titleSmall, color = AppColors.Ink)
        Spacer(Modifier.height(6.dp))
        ColorSwatchGrid(PRESET_TEXT_BOX_COLORS, appearance.textBox.colorArgb) { argb ->
            onChange(appearance.copy(textBox = appearance.textBox.copy(colorArgb = argb)))
        }
        HexColorField(
            label = "自定义背景框颜色（HEX）",
            example = "#0B1230",
            colorArgb = appearance.textBox.colorArgb,
            onColor = { onChange(appearance.copy(textBox = appearance.textBox.copy(colorArgb = it))) },
        )
        Spacer(Modifier.height(4.dp))
        AppearanceSlider(
            label = "背景框不透明度",
            value = appearance.textBox.alpha,
            hint = "0% 完全透明，100% 完全不透明；文字会画在底框上方。",
            onChange = { onChange(appearance.copy(textBox = appearance.textBox.copy(alpha = it))) },
        )
    }
}

private fun filterHexInput(raw: String): String = raw.take(9).filter {
    it == '#' || it.isDigit() || it.lowercaseChar() in 'a'..'f'
}

private fun signedPercent(value: Int): String = if (value > 0) "+${value}%" else "${value}%"

@Composable
private fun HexColorField(
    label: String,
    example: String,
    colorArgb: Int,
    onColor: (Int) -> Unit,
) {
    var hex by rememberSaveable { mutableStateOf(colorToHex(colorArgb)) }
    var invalid by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(colorArgb) {
        if (parseHexColor(hex) != colorArgb) {
            hex = colorToHex(colorArgb)
            invalid = false
        }
    }
    OutlinedTextField(
        value = hex,
        onValueChange = { raw ->
            val filtered = filterHexInput(raw)
            hex = filtered
            val parsed = parseHexColor(filtered)
            if (parsed != null) {
                invalid = false
                if (parsed != colorArgb) onColor(parsed)
            } else {
                invalid = filtered.isNotBlank()
            }
        },
        label = { Text(label) },
        singleLine = true,
        isError = invalid,
        supportingText = {
            if (invalid) {
                Text("请输入 3 位或 6 位十六进制色值，例如 $example")
            }
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun ColorSwatchGrid(
    colors: List<Int>,
    selectedColor: Int,
    onSelect: (Int) -> Unit,
) {
    colors.chunked(6).forEach { rowColors ->
        Row(modifier = Modifier.fillMaxWidth()) {
            rowColors.forEach { argb ->
                val selected = (argb and 0xFFFFFF) == (selectedColor and 0xFFFFFF)
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .border(
                                width = if (selected) 3.dp else 1.dp,
                                color = if (selected) AppColors.Blue else AppColors.Outline,
                                shape = CircleShape,
                            )
                            .padding(4.dp)
                            .clip(CircleShape)
                            .background(Color(argb))
                            .clickable { onSelect(argb) },
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

private fun widgetContentLabel(content: WidgetContent): String = when (content) {
    WidgetContent.STANDARD -> "标准"
    WidgetContent.BALANCE_ONLY -> "仅余额"
    WidgetContent.MONTH_HEATMAP -> "月热力图"
    WidgetContent.WEEK_HEATMAP -> "周热力图"
    WidgetContent.WEEK_BARS -> "周柱状图"
}

private fun widgetContentDescription(content: WidgetContent): String = when (content) {
    WidgetContent.STANDARD -> "显示标题、余额、今日/本月用量和更新时间。"
    WidgetContent.BALANCE_ONLY -> "只显示标题、余额和更新时间，卡片更清爽。"
    WidgetContent.MONTH_HEATMAP -> "余额下方显示本月每日 Token 热力图，颜色越亮用量越多。"
    WidgetContent.WEEK_HEATMAP -> "余额下方显示最近 7 天 Token 热力图。"
    WidgetContent.WEEK_BARS -> "余额下方显示最近 7 天 Token 柱状图，今天高亮。"
}

fun heatmapStyleLabel(style: HeatmapStyle): String = when (style) {
    HeatmapStyle.DEEPSEEK_BLUE -> "DeepSeek 蓝"
    HeatmapStyle.GLACIER -> "冰川青"
    HeatmapStyle.AURORA -> "极光"
    HeatmapStyle.MINT -> "薄荷"
    HeatmapStyle.AMBER -> "琥珀"
    HeatmapStyle.VIOLET -> "紫罗兰"
    HeatmapStyle.ROSE -> "玫瑰"
}

@Composable
private fun AppearanceSlider(
    label: String,
    value: Int,
    hint: String,
    onChange: (Int) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = MaterialTheme.typography.titleSmall, color = AppColors.Ink, modifier = Modifier.weight(1f))
            Text("${value}%", style = MaterialTheme.typography.labelMedium, color = AppColors.Muted)
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.roundToInt().coerceIn(0, 100)) },
            valueRange = 0f..100f,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            hint,
            style = MaterialTheme.typography.labelSmall,
            color = AppColors.Muted,
            lineHeight = 16.sp,
        )
    }
}

@Composable
private fun FloatSlider(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = AppColors.Ink)
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = { onChange(it.roundToInt().toFloat()) },
            valueRange = valueRange,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
