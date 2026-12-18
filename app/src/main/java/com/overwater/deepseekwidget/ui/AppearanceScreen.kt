package com.overwater.deepseekwidget.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.overwater.deepseekwidget.core.Appearance
import com.overwater.deepseekwidget.core.MascotMood

@Composable
fun AppearanceScreen(
    state: UiState,
    onBack: () -> Unit,
    onUpdateAppearance: (Appearance) -> Unit,
    onImportImage: (android.net.Uri) -> Unit,
    onClearCustomImage: () -> Unit,
) {
    var confirmRemove by rememberSaveable { mutableStateOf(false) }
    val pickLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) onImportImage(uri)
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
                mood = MascotMood.HAPPY,
                customImageVersion = state.customImageVersion,
                pendingImageBytes = null,
                size = 188.dp,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "2×2 小组件预览。修改会立即保存，并应用到桌面上的所有 DeepSeek 小组件。",
                style = MaterialTheme.typography.labelSmall,
                color = AppColors.Muted,
                textAlign = TextAlign.Center,
                lineHeight = 17.sp,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
            Spacer(Modifier.height(14.dp))
            SectionCard(contentPadding = PaddingValues(18.dp)) {
                AppearanceControls(
                    appearance = state.appearance,
                    onChange = onUpdateAppearance,
                    customImageAvailable = state.customImageExists,
                    usingPendingImage = false,
                    onPickImage = {
                        pickLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onRemoveCustomImage = { confirmRemove = true },
                    onReset = { onUpdateAppearance(Appearance()) },
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "透明背景会透出桌面壁纸；如果文字看不清，可以调高背景或图片不透明度，或手动切换文字颜色。",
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
}
