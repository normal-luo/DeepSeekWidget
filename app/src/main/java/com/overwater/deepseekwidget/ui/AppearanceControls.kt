package com.overwater.deepseekwidget.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.runtime.remember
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
import com.overwater.deepseekwidget.core.PRESET_BACKGROUND_COLORS
import com.overwater.deepseekwidget.core.TextTone
import com.overwater.deepseekwidget.core.colorToHex
import com.overwater.deepseekwidget.core.parseHexColor
import com.overwater.deepseekwidget.core.resolveTextPalette
import kotlin.math.roundToInt

/**
 * Shared appearance editor used by both the in-app appearance screen and the
 * widget configuration activity. Stateless apart from the HEX text field, so
 * the caller decides whether edits are persisted immediately or held as a draft.
 */
@Composable
fun AppearanceControls(
    appearance: Appearance,
    onChange: (Appearance) -> Unit,
    customImageAvailable: Boolean,
    usingPendingImage: Boolean = false,
    onPickImage: () -> Unit,
    onRemoveCustomImage: () -> Unit,
    onReset: () -> Unit,
) {
    val palette = resolveTextPalette(appearance)
    var hexText by rememberSaveable { mutableStateOf(colorToHex(appearance.bgColorArgb)) }
    var hexInvalid by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(appearance.bgColorArgb) {
        if (parseHexColor(hexText) != appearance.bgColorArgb) {
            hexText = colorToHex(appearance.bgColorArgb)
            hexInvalid = false
        }
    }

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
        PRESET_BACKGROUND_COLORS.chunked(6).forEach { rowColors ->
            Row(modifier = Modifier.fillMaxWidth()) {
                rowColors.forEach { argb ->
                    val selected = (argb and 0xFFFFFF) == (appearance.bgColorArgb and 0xFFFFFF)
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
                                .clickable { onChange(appearance.copy(bgColorArgb = argb)) },
                        )
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
        }
        Spacer(Modifier.height(4.dp))
        OutlinedTextField(
            value = hexText,
            onValueChange = { raw ->
                val filtered = raw.take(9).filter {
                    it == '#' || it.isDigit() || it.lowercaseChar() in 'a'..'f'
                }
                hexText = filtered
                val parsed = parseHexColor(filtered)
                if (parsed != null) {
                    hexInvalid = false
                    if (parsed != appearance.bgColorArgb) {
                        onChange(appearance.copy(bgColorArgb = parsed))
                    }
                } else {
                    hexInvalid = filtered.isNotBlank()
                }
            },
            label = { Text("自定义颜色（HEX）") },
            singleLine = true,
            isError = hexInvalid,
            supportingText = {
                if (hexInvalid) {
                    Text("请输入 3 位或 6 位十六进制色值，例如 #4D6BFE")
                }
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(10.dp))
        AppearanceSlider(
            label = "背景不透明度",
            value = appearance.bgAlpha,
            hint = "0% 时背景完全透明，透出桌面壁纸；100% 时完全不透明。",
            onChange = { onChange(appearance.copy(bgAlpha = it)) },
        )

        Spacer(Modifier.height(4.dp))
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
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 8.dp),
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
                usingPendingImage && appearance.backgroundMode == BackgroundMode.CUSTOM ->
                    "新图片已准备好，点“完成”保存后才会生效。"
                customImageAvailable ->
                    "图片会先缩放并保存在本机应用目录，小组件不会直接读取相册；选“自选图片”时使用。"
                else ->
                    "可以从系统相册选一张图作为背景；应用会把它缩放后保存在本机。"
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
                    "控制右下角鲸鱼娘的可见程度。"
                } else {
                    "控制自选背景图的可见程度。"
                },
                onChange = { onChange(appearance.copy(imageAlpha = it)) },
            )
        }

        Spacer(Modifier.height(4.dp))
        Text("文字颜色", style = MaterialTheme.typography.titleSmall, color = AppColors.Ink)
        Spacer(Modifier.height(6.dp))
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
        }
        Text(
            "自动模式会根据背景色亮度选择浅色或深色文字；当前文字颜色：${if (palette.isLightText) "浅色" else "深色"}。",
            style = MaterialTheme.typography.labelSmall,
            color = AppColors.Muted,
            lineHeight = 16.sp,
        )

        Spacer(Modifier.height(10.dp))
        TextButton(
            onClick = onReset,
            modifier = Modifier.align(Alignment.End),
        ) {
            Text("恢复默认外观", color = AppColors.Muted)
        }
    }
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
