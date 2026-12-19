package com.overwater.deepseekwidget.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.overwater.deepseekwidget.core.Appearance
import com.overwater.deepseekwidget.core.DEFAULT_BACKGROUND_COLOR_ARGB
import com.overwater.deepseekwidget.core.HomeCardStyle
import com.overwater.deepseekwidget.core.MAX_IMAGE_OFFSET_PERCENT
import com.overwater.deepseekwidget.core.MAX_IMAGE_SCALE_PERCENT
import com.overwater.deepseekwidget.core.MIN_IMAGE_SCALE_PERCENT
import com.overwater.deepseekwidget.core.PRESET_BACKGROUND_COLORS
import com.overwater.deepseekwidget.core.colorToHex
import com.overwater.deepseekwidget.core.parseHexColor
import com.overwater.deepseekwidget.core.resolveTextPalette
import com.overwater.deepseekwidget.data.CustomImageStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** A lighter customisation page for the home balance card (fewer options than the widget editor). */
@Composable
fun HomeCustomizeScreen(
    state: UiState,
    onBack: () -> Unit,
    onUpdate: (HomeCardStyle) -> Unit,
    onImportImageBytes: (ByteArray) -> Unit,
    onClearImage: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val style = state.homeCardStyle
    var confirmRemove by rememberSaveable { mutableStateOf(false) }
    var loadingImage by remember { mutableStateOf(false) }
    var cropSource by remember { mutableStateOf<ByteArray?>(null) }

    val pickLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            loadingImage = true
            scope.launch {
                val bytes = withContext(Dispatchers.IO) {
                    runCatching { CustomImageStore.compressFromUri(context, uri) }.getOrNull()
                }
                loadingImage = false
                if (bytes != null && bytes.isNotEmpty()) {
                    cropSource = bytes
                } else {
                    onMessage("无法读取这张图片，请换一张试试")
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        BackHeader(title = "自定义主页卡片", onBack = onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 2.dp, bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            HomeCardPreview(
                style = style,
                imageVersion = state.homeImageVersion,
                imageExists = state.homeImageExists,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "主页余额卡片的预览。这里只保留常用选项；小组件的外观在“自定义小组件”里单独设置。",
                style = MaterialTheme.typography.labelSmall,
                color = AppColors.Muted,
                textAlign = TextAlign.Center,
                lineHeight = 17.sp,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
            Spacer(Modifier.height(14.dp))

            SectionCard(contentPadding = PaddingValues(18.dp)) {
                Text("背景颜色", style = MaterialTheme.typography.titleSmall, color = AppColors.Ink)
                Spacer(Modifier.height(3.dp))
                Text(
                    "默认是纯色背景；选一个预设色，或在下方输入 HEX 色值。",
                    style = MaterialTheme.typography.labelSmall,
                    color = AppColors.Muted,
                    lineHeight = 16.sp,
                )
                Spacer(Modifier.height(8.dp))
                HomeSwatchGrid(PRESET_BACKGROUND_COLORS, style.bgColorArgb) { argb ->
                    onUpdate(style.copy(bgColorArgb = argb))
                }
                HomeHexField(
                    label = "自定义背景颜色（HEX）",
                    example = "#4D6BFE",
                    colorArgb = style.bgColorArgb,
                    onColor = { onUpdate(style.copy(bgColorArgb = it)) },
                )
            }
            Spacer(Modifier.height(12.dp))

            SectionCard(contentPadding = PaddingValues(18.dp)) {
                Text("自定义图片", style = MaterialTheme.typography.titleSmall, color = AppColors.Ink)
                Spacer(Modifier.height(2.dp))
                Text(
                    "可选。图片只保存在本机，会按卡片比例裁剪并铺在纯色背景上；不选时就是纯色卡片。",
                    style = MaterialTheme.typography.labelSmall,
                    color = AppColors.Muted,
                    lineHeight = 16.sp,
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Button(
                        onClick = {
                            pickLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Text(if (state.homeImageExists) "更换图片" else "选择图片", fontSize = 13.sp)
                    }
                    if (state.homeImageExists) {
                        TextButton(onClick = { confirmRemove = true }) {
                            Text("移除图片", color = AppColors.Error, fontSize = 13.sp)
                        }
                    }
                    if (loadingImage) {
                        Text("读取中…", style = MaterialTheme.typography.labelSmall, color = AppColors.Muted)
                    }
                }
                if (state.homeImageExists) {
                    Spacer(Modifier.height(2.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "在卡片中显示图片",
                            style = MaterialTheme.typography.labelMedium,
                            color = AppColors.Ink,
                            modifier = Modifier.weight(1f),
                        )
                        Switch(
                            checked = style.imageEnabled,
                            onCheckedChange = { onUpdate(style.copy(imageEnabled = it)) },
                        )
                    }
                    if (style.imageEnabled) {
                        Spacer(Modifier.height(4.dp))
                        HomePercentSlider(
                            label = "图片不透明度：${style.imageAlpha}%",
                            value = style.imageAlpha.toFloat(),
                            valueRange = 0f..100f,
                            onChange = { onUpdate(style.copy(imageAlpha = it.roundToInt())) },
                        )
                        HomePercentSlider(
                            label = "图片大小：${style.imageScalePercent}%",
                            value = style.imageScalePercent.toFloat(),
                            valueRange = MIN_IMAGE_SCALE_PERCENT.toFloat()..MAX_IMAGE_SCALE_PERCENT.toFloat(),
                            onChange = { onUpdate(style.copy(imageScalePercent = it.roundToInt())) },
                        )
                        HomePercentSlider(
                            label = "水平位置：${signedPercent(style.imageOffsetXPercent)}",
                            value = style.imageOffsetXPercent.toFloat(),
                            valueRange = -MAX_IMAGE_OFFSET_PERCENT.toFloat()..MAX_IMAGE_OFFSET_PERCENT.toFloat(),
                            onChange = { onUpdate(style.copy(imageOffsetXPercent = it.roundToInt())) },
                        )
                        HomePercentSlider(
                            label = "垂直位置：${signedPercent(style.imageOffsetYPercent)}",
                            value = style.imageOffsetYPercent.toFloat(),
                            valueRange = -MAX_IMAGE_OFFSET_PERCENT.toFloat()..MAX_IMAGE_OFFSET_PERCENT.toFloat(),
                            onChange = { onUpdate(style.copy(imageOffsetYPercent = it.roundToInt())) },
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(
                                onClick = {
                                    onUpdate(
                                        style.copy(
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
            Spacer(Modifier.height(12.dp))

            TextButton(
                onClick = {
                    onUpdate(HomeCardStyle(bgColorArgb = DEFAULT_BACKGROUND_COLOR_ARGB))
                    onMessage("已恢复默认主页卡片（纯色）")
                },
                modifier = Modifier.align(Alignment.End),
            ) {
                Text("恢复默认主页卡片", color = AppColors.Muted)
            }
        }
    }

    if (confirmRemove) {
        AlertDialog(
            onDismissRequest = { confirmRemove = false },
            title = { Text("移除主页卡片图片？") },
            text = {
                Text(
                    "会删除本机保存的主页卡片图片，卡片会恢复为纯色（背景颜色保留）。",
                    style = MaterialTheme.typography.bodyMedium,
                    lineHeight = 21.sp,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmRemove = false
                        onClearImage()
                    },
                ) {
                    Text("移除", color = AppColors.Error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmRemove = false }) { Text("取消") }
            },
        )
    }

    cropSource?.let { source ->
        ImageCropDialog(
            sourceBytes = source,
            onDismiss = { cropSource = null },
            onConfirm = { bytes ->
                cropSource = null
                onImportImageBytes(bytes)
            },
            aspectRatio = HOME_CARD_CROP_RATIO,
            note = "图片只会保存到本机应用目录，并用于主页卡片背景；不会上传。",
        )
    }
}

private const val HOME_CARD_CROP_RATIO = 1.6f

@Composable
private fun HomeCardPreview(
    style: HomeCardStyle,
    imageVersion: Int,
    imageExists: Boolean,
) {
    val palette = resolveTextPalette(Appearance(bgColorArgb = style.bgColorArgb))
    val primary = Color(palette.primary)
    val secondary = Color(palette.secondary)
    val tertiary = Color(palette.tertiary)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(190.dp)
            .clip(RoundedCornerShape(28.dp)),
    ) {
        HomeCardBackground(
            style = style.copy(imageEnabled = style.imageEnabled && imageExists),
            imageVersion = imageVersion,
            modifier = Modifier.matchParentSize(),
        )
        Column(modifier = Modifier.fillMaxSize().padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "DeepSeek 余额",
                    color = primary.copy(alpha = 0.82f),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                SoftTag("预览", primary.copy(alpha = 0.18f), primary)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "¥ 12.34",
                color = primary,
                fontSize = 36.sp,
                lineHeight = 40.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "赠金 ¥0.00 · 充值 ¥12.34",
                color = secondary,
                fontSize = 12.sp,
                maxLines = 1,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = "刚刚更新",
                color = tertiary,
                fontSize = 11.sp,
                maxLines = 1,
            )
        }
    }
}

private fun signedPercent(value: Int): String = if (value > 0) "+${value}%" else "${value}%"

private fun homeFilterHexInput(raw: String): String = raw.take(9).filter {
    it == '#' || it.isDigit() || it.lowercaseChar() in 'a'..'f'
}

@Composable
private fun HomeHexField(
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
            val filtered = homeFilterHexInput(raw)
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
private fun HomeSwatchGrid(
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

@Composable
private fun HomePercentSlider(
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
