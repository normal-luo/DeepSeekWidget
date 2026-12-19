package com.overwater.deepseekwidget.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.overwater.deepseekwidget.core.Appearance
import com.overwater.deepseekwidget.core.DEFAULT_BACKGROUND_COLOR_ARGB
import com.overwater.deepseekwidget.core.MAX_FONT_SIZE_SP
import com.overwater.deepseekwidget.core.MAX_OFFSET_DP
import com.overwater.deepseekwidget.core.MIN_FONT_SIZE_SP
import com.overwater.deepseekwidget.core.SectionStyle
import com.overwater.deepseekwidget.core.WidgetFont
import com.overwater.deepseekwidget.core.WidgetSection
import com.overwater.deepseekwidget.core.WidgetTextAlign
import com.overwater.deepseekwidget.core.defaultFontSizeSp
import com.overwater.deepseekwidget.data.CustomImageStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
fun AppearanceScreen(
    state: UiState,
    onBack: () -> Unit,
    onUpdateAppearance: (Appearance) -> Unit,
    onImportImageBytes: (ByteArray) -> Unit,
    onClearCustomImage: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var confirmRemove by rememberSaveable { mutableStateOf(false) }
    var loadingImage by remember { mutableStateOf(false) }
    var cropSource by remember { mutableStateOf<ByteArray?>(null) }

    // Each card starts collapsed and only shows its title until tapped.
    var contentExpanded by rememberSaveable { mutableStateOf(false) }
    var sectionExpanded by rememberSaveable { mutableStateOf(false) }
    var backgroundExpanded by rememberSaveable { mutableStateOf(false) }
    var textExpanded by rememberSaveable { mutableStateOf(false) }
    var boxExpanded by rememberSaveable { mutableStateOf(false) }
    var boxBySectionExpanded by rememberSaveable { mutableStateOf(false) }

    val activeSections = state.appearance.activeSections()
    var selectedName by rememberSaveable { mutableStateOf(WidgetSection.BALANCE.name) }
    val selectedSection = activeSections.firstOrNull { it.name == selectedName } ?: activeSections.first()
    LaunchedEffect(selectedSection) {
        if (selectedSection.name != selectedName) selectedName = selectedSection.name
    }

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
        BackHeader(title = "小组件外观", onBack = onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 2.dp, bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            WidgetPreview(
                appearance = state.appearance,
                customImageVersion = state.customImageVersion,
                size = 188.dp,
                highlight = if (sectionExpanded) selectedSection else null,
                onSectionDrag = if (sectionExpanded) {
                    { dx, dy ->
                        val style = state.appearance.styleOf(selectedSection)
                        val updated = style.copy(
                            offsetXDp = (style.offsetXDp + dx).coerceIn(-MAX_OFFSET_DP, MAX_OFFSET_DP),
                            offsetYDp = (style.offsetYDp + dy).coerceIn(-MAX_OFFSET_DP, MAX_OFFSET_DP),
                        )
                        onUpdateAppearance(
                            state.appearance.copy(
                                sections = state.appearance.sections + (selectedSection to updated),
                            ),
                        )
                    }
                } else {
                    null
                },
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "2×2 固定尺寸预览，与桌面小组件使用同一套绘制。点开下方分栏修改，所有修改即时保存并应用到所有小组件。",
                style = MaterialTheme.typography.labelSmall,
                color = AppColors.Muted,
                textAlign = TextAlign.Center,
                lineHeight = 17.sp,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
            Spacer(Modifier.height(14.dp))

            // 1) Widget content — always the first card, open by tapping.
            CollapsibleCard(
                title = "小组件内容",
                subtitle = widgetContentSummary(state.appearance),
                expanded = contentExpanded,
                onToggle = { contentExpanded = !contentExpanded },
            ) {
                WidgetContentControls(
                    appearance = state.appearance,
                    onChange = onUpdateAppearance,
                )
            }
            Spacer(Modifier.height(12.dp))

            // 2) Per-section style.
            CollapsibleCard(
                title = "逐段样式",
                subtitle = "当前：${sectionLabel(selectedSection)} · 点这里改对齐、字体、字号和位置",
                expanded = sectionExpanded,
                onToggle = { sectionExpanded = !sectionExpanded },
            ) {
                Text(
                    "先选择要调整的段落，再设置对齐、字体、字号和位置；展开时也可以直接在预览里拖动。",
                    style = MaterialTheme.typography.labelSmall,
                    color = AppColors.Muted,
                    lineHeight = 16.sp,
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    activeSections.forEach { section ->
                        FilterChip(
                            selected = section == selectedSection,
                            onClick = { selectedName = section.name },
                            label = { Text(sectionLabel(section)) },
                        )
                    }
                }
                val style = state.appearance.styleOf(selectedSection)
                Spacer(Modifier.height(6.dp))
                Text("对齐方式", style = MaterialTheme.typography.labelMedium, color = AppColors.Muted)
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    WidgetTextAlign.entries.forEach { align ->
                        FilterChip(
                            selected = style.align == align,
                            onClick = { updateSectionStyle(state, selectedSection, style.copy(align = align), onUpdateAppearance) },
                            label = { Text(widgetAlignLabel(align)) },
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))
                Text("字体", style = MaterialTheme.typography.labelMedium, color = AppColors.Muted)
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    WidgetFont.entries.forEach { font ->
                        FilterChip(
                            selected = style.font == font,
                            onClick = { updateSectionStyle(state, selectedSection, style.copy(font = font), onUpdateAppearance) },
                            label = { Text(widgetFontLabel(font)) },
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                val fontDefault = defaultFontSizeSp(selectedSection)
                EditorSlider(
                    label = if (style.fontSizeSp == null) "字号：自动（默认 ${fontDefault.roundToInt()}sp）" else "字号：${style.fontSizeSp.roundToInt()}sp",
                    value = style.fontSizeSp ?: fontDefault,
                    valueRange = MIN_FONT_SIZE_SP..MAX_FONT_SIZE_SP,
                    onChange = { value ->
                        updateSectionStyle(
                            state,
                            selectedSection,
                            style.copy(fontSizeSp = value.coerceIn(MIN_FONT_SIZE_SP, MAX_FONT_SIZE_SP)),
                            onUpdateAppearance,
                        )
                    },
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = {
                            updateSectionStyle(state, selectedSection, style.copy(fontSizeSp = null), onUpdateAppearance)
                        },
                        enabled = style.fontSizeSp != null,
                    ) {
                        Text("使用自动字号", fontSize = 12.sp)
                    }
                }

                Text("位置（预览里也可拖动）", style = MaterialTheme.typography.labelMedium, color = AppColors.Muted)
                EditorSlider(
                    label = "水平偏移：${signedDp(style.offsetXDp)}",
                    value = style.offsetXDp,
                    valueRange = -MAX_OFFSET_DP..MAX_OFFSET_DP,
                    onChange = { value ->
                        updateSectionStyle(
                            state,
                            selectedSection,
                            style.copy(offsetXDp = value.coerceIn(-MAX_OFFSET_DP, MAX_OFFSET_DP)),
                            onUpdateAppearance,
                        )
                    },
                )
                EditorSlider(
                    label = "垂直偏移：${signedDp(style.offsetYDp)}",
                    value = style.offsetYDp,
                    valueRange = -MAX_OFFSET_DP..MAX_OFFSET_DP,
                    onChange = { value ->
                        updateSectionStyle(
                            state,
                            selectedSection,
                            style.copy(offsetYDp = value.coerceIn(-MAX_OFFSET_DP, MAX_OFFSET_DP)),
                            onUpdateAppearance,
                        )
                    },
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(
                        onClick = {
                            onUpdateAppearance(
                                state.appearance.copy(sections = state.appearance.sections - selectedSection),
                            )
                        },
                        enabled = state.appearance.sections.containsKey(selectedSection),
                    ) {
                        Text("恢复本段默认", fontSize = 12.sp)
                    }
                }

                Spacer(Modifier.height(4.dp))
                CollapsibleCard(
                    title = "文字背景框（按段）",
                    subtitle = "给某些段落单独加底框",
                    expanded = boxBySectionExpanded,
                    onToggle = { boxBySectionExpanded = !boxBySectionExpanded },
                    nested = true,
                ) {
                    Text(
                        "打开某段的开关，那段文字后面就会加圆角底框；颜色和不透明度在“背景框”分栏统一设置。",
                        style = MaterialTheme.typography.labelSmall,
                        color = AppColors.Muted,
                        lineHeight = 16.sp,
                    )
                    Spacer(Modifier.height(4.dp))
                    activeSections.forEach { section ->
                        val sectionStyle = state.appearance.styleOf(section)
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                sectionLabel(section),
                                style = MaterialTheme.typography.labelMedium,
                                color = AppColors.Ink,
                                modifier = Modifier.weight(1f),
                            )
                            Switch(
                                checked = sectionStyle.boxEnabled,
                                onCheckedChange = { checked ->
                                    updateSectionStyle(
                                        state,
                                        section,
                                        sectionStyle.copy(boxEnabled = checked),
                                        onUpdateAppearance,
                                    )
                                },
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))

            // 3) Background.
            CollapsibleCard(
                title = "背景",
                subtitle = "颜色、不透明度、鲸鱼娘/自选图片、图片大小和位置",
                expanded = backgroundExpanded,
                onToggle = { backgroundExpanded = !backgroundExpanded },
            ) {
                BackgroundControls(
                    appearance = state.appearance,
                    onChange = onUpdateAppearance,
                    customImageAvailable = state.customImageExists,
                    onPickImage = {
                        pickLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onRemoveCustomImage = { confirmRemove = true },
                )
                if (loadingImage) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "正在读取图片…",
                        style = MaterialTheme.typography.labelSmall,
                        color = AppColors.Muted,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))

            // 4) Text colour.
            CollapsibleCard(
                title = "文字",
                subtitle = "自动 / 浅色 / 深色 / 自定义颜色",
                expanded = textExpanded,
                onToggle = { textExpanded = !textExpanded },
            ) {
                TextControls(
                    appearance = state.appearance,
                    onChange = onUpdateAppearance,
                )
            }
            Spacer(Modifier.height(12.dp))

            // 5) Text box colour and opacity.
            CollapsibleCard(
                title = "背景框",
                subtitle = "文字底框的颜色与不透明度",
                expanded = boxExpanded,
                onToggle = { boxExpanded = !boxExpanded },
            ) {
                TextBoxControls(
                    appearance = state.appearance,
                    onChange = onUpdateAppearance,
                )
            }
            Spacer(Modifier.height(12.dp))

            TextButton(
                onClick = {
                    onUpdateAppearance(Appearance(bgColorArgb = DEFAULT_BACKGROUND_COLOR_ARGB))
                },
                modifier = Modifier.align(Alignment.End),
            ) {
                Text("恢复默认外观", color = AppColors.Muted)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "背景透明时会透出桌面壁纸；如果文字和背景/图片重合，可以在“文字”里切到自定义颜色，或在“逐段样式 → 文字背景框”给某段加底框。",
                style = MaterialTheme.typography.labelSmall,
                color = AppColors.Muted,
                textAlign = TextAlign.Center,
                lineHeight = 17.sp,
                modifier = Modifier.padding(horizontal = 12.dp),
            )
        }
    }

    if (confirmRemove) {
        AlertDialog(
            onDismissRequest = { confirmRemove = false },
            title = { Text("移除自定义图片？") },
            text = {
                Text(
                    "会删除本机保存的小组件背景图；如果当前背景是“自选图片”，将切换回内置鲸鱼娘。",
                    style = MaterialTheme.typography.bodyMedium,
                    lineHeight = 21.sp,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmRemove = false
                        onClearCustomImage()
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
        )
    }
}

@Composable
private fun CollapsibleCard(
    title: String,
    subtitle: String?,
    expanded: Boolean,
    onToggle: () -> Unit,
    nested: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    SectionCard(contentPadding = if (nested) PaddingValues(0.dp) else PaddingValues(0.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(horizontal = if (nested) 12.dp else 18.dp, vertical = if (nested) 12.dp else 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    title,
                    style = if (nested) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                    color = AppColors.Ink,
                )
                if (expanded && !subtitle.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = AppColors.Muted,
                        lineHeight = 16.sp,
                    )
                }
            }
            Spacer(Modifier.height(0.dp))
            Text(
                if (expanded) "收起 ▴" else "展开 ▾",
                style = MaterialTheme.typography.labelSmall,
                color = AppColors.Blue,
            )
        }
        if (expanded) {
            Column(
                modifier = Modifier.padding(
                    start = if (nested) 12.dp else 18.dp,
                    end = if (nested) 12.dp else 18.dp,
                    bottom = if (nested) 12.dp else 18.dp,
                ),
                content = content,
            )
        }
    }
}

private fun updateSectionStyle(
    state: UiState,
    section: WidgetSection,
    style: SectionStyle,
    onUpdateAppearance: (Appearance) -> Unit,
) {
    onUpdateAppearance(state.appearance.copy(sections = state.appearance.sections + (section to style)))
}

private fun signedDp(value: Float): String {
    val rounded = value.roundToInt()
    return if (rounded > 0) "+${rounded} dp" else "${rounded} dp"
}

private fun widgetContentSummary(appearance: Appearance): String = when (appearance.content) {
    com.overwater.deepseekwidget.core.WidgetContent.STANDARD -> "标准用量卡片 · 共 5 种内容"
    com.overwater.deepseekwidget.core.WidgetContent.BALANCE_ONLY -> "仅余额 · 点这里可切换热力图/柱状图"
    com.overwater.deepseekwidget.core.WidgetContent.MONTH_HEATMAP -> "月热力图 · 点这里切换配色"
    com.overwater.deepseekwidget.core.WidgetContent.WEEK_HEATMAP -> "周热力图 · 点这里切换配色"
    com.overwater.deepseekwidget.core.WidgetContent.WEEK_BARS -> "周柱状图 · 点这里切换配色"
}

private fun sectionLabel(section: WidgetSection): String = when (section) {
    WidgetSection.HEADER -> "标题"
    WidgetSection.BALANCE -> "余额"
    WidgetSection.TODAY -> "今日用量"
    WidgetSection.MONTH -> "本月用量"
    WidgetSection.CHART -> "图表"
    WidgetSection.UPDATED -> "更新时间"
}

private fun widgetAlignLabel(align: WidgetTextAlign): String = when (align) {
    WidgetTextAlign.LEFT -> "左对齐"
    WidgetTextAlign.CENTER -> "居中"
    WidgetTextAlign.RIGHT -> "右对齐"
}

private fun widgetFontLabel(font: WidgetFont): String = when (font) {
    WidgetFont.DEFAULT -> "默认"
    WidgetFont.SANS_SERIF -> "无衬线"
    WidgetFont.MEDIUM -> "中等"
    WidgetFont.LIGHT -> "细体"
    WidgetFont.BLACK -> "特粗"
    WidgetFont.CONDENSED -> "窄体"
    WidgetFont.MONOSPACE -> "等宽"
    WidgetFont.SERIF -> "衬线"
    WidgetFont.CURSIVE -> "手写"
}

@Composable
private fun EditorSlider(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = AppColors.Ink)
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onChange,
            valueRange = valueRange,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
