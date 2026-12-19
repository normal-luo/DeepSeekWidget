package com.overwater.deepseekwidget.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.overwater.deepseekwidget.data.CustomImageStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private const val MAX_ZOOM = 5f
private const val MAX_CROP_OUTPUT_PX = 768

/**
 * Crop dialog used for the 2x2 widget background (square) and the home card
 * (wide, aspectRatio around 1.6). The user can pinch, drag and zoom the
 * picture; the visible viewport is cropped and saved as JPEG.
 */
@Composable
fun ImageCropDialog(
    sourceBytes: ByteArray,
    onDismiss: () -> Unit,
    onConfirm: (ByteArray) -> Unit,
    aspectRatio: Float = 1f,
    note: String = "图片只会保存到本机应用目录，并用于桌面小组件背景；不会上传。",
) {
    val ratio = aspectRatio.coerceIn(0.4f, 4f)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var loadError by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var zoom by remember { mutableStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var viewport by remember { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(sourceBytes) {
        val decoded = withContext(Dispatchers.IO) {
            runCatching { CustomImageStore.decodeSampledBytes(sourceBytes, 1024) }.getOrNull()
        }
        bitmap = decoded
        loadError = decoded == null
    }

    DisposableEffect(bitmap) {
        val current = bitmap
        onDispose {
            if (current != null && !current.isRecycled) current.recycle()
        }
    }

    val imageBitmap = remember(bitmap) { bitmap?.asImageBitmap() }

    Dialog(
        onDismissRequest = { if (!saving) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = AppColors.Paper,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing),
            ) {
                BackHeader(
                    title = "裁剪图片",
                    onBack = { if (!saving) onDismiss() },
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        if (ratio == 1f) {
                            "裁剪结果为 2×2 小组件使用的正方形。双指缩放、拖动图片，调整到满意的取景后点“完成”。"
                        } else {
                            "裁剪结果为主页卡片使用的长方形。双指缩放、拖动图片，调整到满意的取景后点“完成”。"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = AppColors.Muted,
                        textAlign = TextAlign.Center,
                        lineHeight = 17.sp,
                    )
                    Spacer(Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(ratio)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0xFF0B1230))
                            .onSizeChanged { newSize ->
                                viewport = newSize
                                offset = clampCropOffset(
                                    offset = offset,
                                    viewport = newSize,
                                    bitmapWidth = bitmap?.width ?: 0,
                                    bitmapHeight = bitmap?.height ?: 0,
                                    zoom = zoom,
                                )
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        val previewImage = imageBitmap
                        val bmp = bitmap
                        when {
                            previewImage != null && bmp != null -> {
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .pointerInput(bmp, viewport) {
                                            detectTransformGestures { _, pan, zoomChange, _ ->
                                                val newZoom = (zoom * zoomChange).coerceIn(1f, MAX_ZOOM)
                                                zoom = newZoom
                                                offset = clampCropOffset(
                                                    offset = offset + pan,
                                                    viewport = viewport,
                                                    bitmapWidth = bmp.width,
                                                    bitmapHeight = bmp.height,
                                                    zoom = newZoom,
                                                )
                                            }
                                        },
                                ) {
                                    val viewW = size.width
                                    val viewH = size.height
                                    if (viewW <= 0f || viewH <= 0f || bmp.width <= 0 || bmp.height <= 0) return@Canvas
                                    val baseScale = max(viewW / bmp.width, viewH / bmp.height)
                                    val total = baseScale * zoom
                                    val drawW = bmp.width * total
                                    val drawH = bmp.height * total
                                    val maxX = max(0f, (drawW - viewW) / 2f)
                                    val maxY = max(0f, (drawH - viewH) / 2f)
                                    val ox = offset.x.coerceIn(-maxX, maxX)
                                    val oy = offset.y.coerceIn(-maxY, maxY)
                                    val left = (viewW - drawW) / 2f + ox
                                    val top = (viewH - drawH) / 2f + oy
                                    drawImage(
                                        image = previewImage,
                                        dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
                                        dstSize = IntSize(drawW.roundToInt(), drawH.roundToInt()),
                                        filterQuality = FilterQuality.High,
                                    )
                                    val gridColor = Color.White.copy(alpha = 0.38f)
                                    val stroke = 1.dp.toPx()
                                    for (i in 1..2) {
                                        val x = viewW * i / 3f
                                        val y = viewH * i / 3f
                                        drawLine(gridColor, Offset(x, 0f), Offset(x, viewH), strokeWidth = stroke)
                                        drawLine(gridColor, Offset(0f, y), Offset(viewW, y), strokeWidth = stroke)
                                    }
                                    drawRect(
                                        color = Color.White,
                                        style = Stroke(width = 2.dp.toPx()),
                                    )
                                }
                            }
                            loadError -> {
                                Text(
                                    "无法读取这张图片，请返回换一张。",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White,
                                )
                            }
                            else -> CircularProgressIndicator(color = Color.White)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("缩放", style = MaterialTheme.typography.labelMedium, color = AppColors.Muted)
                        Slider(
                            value = zoom,
                            onValueChange = { value ->
                                zoom = value.coerceIn(1f, MAX_ZOOM)
                                offset = clampCropOffset(
                                    offset = offset,
                                    viewport = viewport,
                                    bitmapWidth = bitmap?.width ?: 0,
                                    bitmapHeight = bitmap?.height ?: 0,
                                    zoom = zoom,
                                )
                            },
                            valueRange = 1f..MAX_ZOOM,
                            modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                        )
                        Text(
                            "${((zoom * 10).roundToInt() / 10f)}×",
                            style = MaterialTheme.typography.labelMedium,
                            color = AppColors.Muted,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(
                            onClick = {
                                zoom = 1f
                                offset = Offset.Zero
                            },
                            enabled = !saving && bitmap != null,
                        ) {
                            Text("重置取景", fontSize = 12.sp)
                        }
                    }
                    errorText?.let { message ->
                        Text(
                            message,
                            style = MaterialTheme.typography.labelMedium,
                            color = AppColors.Error,
                        )
                        Spacer(Modifier.height(6.dp))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            enabled = !saving,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("取消")
                        }
                        Button(
                            onClick = {
                                val bmp = bitmap ?: return@Button
                                if (viewport.width <= 0 || viewport.height <= 0) return@Button
                                saving = true
                                errorText = null
                                val viewportSnapshot = viewport
                                val zoomSnapshot = zoom
                                val offsetSnapshot = offset
                                scope.launch {
                                    val bytes = withContext(Dispatchers.IO) {
                                        runCatching {
                                            cropToViewport(
                                                sourceBytes = sourceBytes,
                                                viewport = viewportSnapshot,
                                                zoom = zoomSnapshot,
                                                offset = offsetSnapshot,
                                            )
                                        }.getOrNull()
                                    }
                                    saving = false
                                    if (bytes != null && bytes.isNotEmpty()) {
                                        onConfirm(bytes)
                                    } else {
                                        errorText = "裁剪失败，请重试"
                                    }
                                }
                            },
                            enabled = !saving && bitmap != null,
                            modifier = Modifier.weight(1f),
                        ) {
                            if (saving) {
                                CircularProgressIndicator(
                                    modifier = Modifier.height(18.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text("正在保存…", fontSize = 13.sp)
                            } else {
                                Text("完成")
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        note,
                        style = MaterialTheme.typography.labelSmall,
                        color = AppColors.Muted,
                        textAlign = TextAlign.Center,
                        lineHeight = 17.sp,
                    )
                }
            }
        }
    }
}

private fun clampCropOffset(
    offset: Offset,
    viewport: IntSize,
    bitmapWidth: Int,
    bitmapHeight: Int,
    zoom: Float,
): Offset {
    if (viewport.width <= 0 || viewport.height <= 0 || bitmapWidth <= 0 || bitmapHeight <= 0) {
        return Offset.Zero
    }
    val viewW = viewport.width.toFloat()
    val viewH = viewport.height.toFloat()
    val baseScale = max(viewW / bitmapWidth, viewH / bitmapHeight)
    val total = baseScale * zoom.coerceIn(1f, MAX_ZOOM)
    val drawW = bitmapWidth * total
    val drawH = bitmapHeight * total
    val maxX = max(0f, (drawW - viewW) / 2f)
    val maxY = max(0f, (drawH - viewH) / 2f)
    return Offset(
        x = offset.x.coerceIn(-maxX, maxX),
        y = offset.y.coerceIn(-maxY, maxY),
    )
}

private fun cropToViewport(
    sourceBytes: ByteArray,
    viewport: IntSize,
    zoom: Float,
    offset: Offset,
): ByteArray? {
    if (viewport.width <= 0 || viewport.height <= 0) return null
    val bitmap = CustomImageStore.decodeSampledBytes(sourceBytes, 1024) ?: return null
    try {
        val viewW = viewport.width.toFloat()
        val viewH = viewport.height.toFloat()
        if (bitmap.width <= 0 || bitmap.height <= 0) return null
        val baseScale = max(viewW / bitmap.width, viewH / bitmap.height)
        val total = baseScale * zoom.coerceIn(1f, MAX_ZOOM)
        if (total <= 0f) return null
        val drawW = bitmap.width * total
        val drawH = bitmap.height * total
        val maxX = max(0f, (drawW - viewW) / 2f)
        val maxY = max(0f, (drawH - viewH) / 2f)
        val ox = offset.x.coerceIn(-maxX, maxX)
        val oy = offset.y.coerceIn(-maxY, maxY)
        val left = (viewW - drawW) / 2f + ox
        val top = (viewH - drawH) / 2f + oy
        val srcW = (viewW / total).roundToInt().coerceIn(1, bitmap.width)
        val srcH = (viewH / total).roundToInt().coerceIn(1, bitmap.height)
        val srcX = ((-left) / total).roundToInt()
            .coerceIn(0, bitmap.width - srcW)
        val srcY = ((-top) / total).roundToInt()
            .coerceIn(0, bitmap.height - srcH)
        val cropped = Bitmap.createBitmap(bitmap, srcX, srcY, srcW, srcH)
        val longest = max(srcW, srcH)
        val scaled = if (longest > MAX_CROP_OUTPUT_PX) {
            val outScale = MAX_CROP_OUTPUT_PX.toFloat() / longest
            Bitmap.createScaledBitmap(
                cropped,
                (srcW * outScale).roundToInt().coerceAtLeast(1),
                (srcH * outScale).roundToInt().coerceAtLeast(1),
                true,
            )
        } else {
            cropped
        }
        try {
            return CustomImageStore.compressBitmap(scaled, 88)
        } finally {
            if (scaled !== cropped && !scaled.isRecycled) scaled.recycle()
            if (cropped !== bitmap && !cropped.isRecycled) cropped.recycle()
        }
    } catch (_: Throwable) {
        return null
    } finally {
        if (!bitmap.isRecycled) bitmap.recycle()
    }
}
