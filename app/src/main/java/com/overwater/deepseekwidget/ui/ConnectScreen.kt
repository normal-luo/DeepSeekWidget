package com.overwater.deepseekwidget.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import android.view.ViewGroup
import android.widget.FrameLayout

/**
 * Connect DeepSeek: embedded official login page (reads the platform login
 * token from the official domain only) or a manual token fallback.
 */
@Composable
fun ConnectScreen(
    hasUserToken: Boolean,
    email: String,
    initialManual: Boolean,
    onBack: () -> Unit,
    onConnected: () -> Unit,
    validateToken: (String, (Boolean, String) -> Unit) -> Unit,
) {
    var manualTab by rememberSaveable(initialManual) { mutableStateOf(initialManual) }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentValidate by rememberUpdatedState(validateToken)
    val currentConnected by rememberUpdatedState(onConnected)
    val webViewRef = remember { mutableStateOf<TokenLoginWebView?>(null) }
    var webStatus by remember { mutableStateOf("正在加载 DeepSeek 登录页…") }

    var tokenInput by rememberSaveable { mutableStateOf("") }
    var tokenVisible by rememberSaveable { mutableStateOf(false) }
    var manualBusy by remember { mutableStateOf(false) }
    var manualError by remember { mutableStateOf<String?>(null) }

    DisposableEffect(lifecycleOwner, manualTab) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> webViewRef.value?.pausePolling()
                Lifecycle.Event.ON_RESUME -> webViewRef.value?.resumePolling()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            // Destroying the WebView also stops polling; stopPolling is idempotent.
            webViewRef.value?.stopPolling()
            webViewRef.value = null
        }
    }

    fun submitManual() {
        val token = tokenInput.trim()
        if (token.isEmpty() || manualBusy) return
        manualBusy = true
        manualError = null
        validateToken(token) { ok, message ->
            manualBusy = false
            if (ok) {
                tokenInput = ""
                manualError = null
                onConnected()
            } else {
                manualError = message
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        BackHeader(title = "连接 DeepSeek", onBack = onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 2.dp, bottom = 28.dp),
        ) {
            Text(
                text = "连接 DeepSeek，看到余额和 Token 用量",
                style = MaterialTheme.typography.titleMedium,
                color = AppColors.Ink,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "推荐在应用内登录官方平台。也可以只配置 API Key 查看余额，或手动粘贴 Token。",
                style = MaterialTheme.typography.bodySmall,
                color = AppColors.Muted,
                lineHeight = 19.sp,
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !manualTab,
                    onClick = { manualTab = false },
                    label = { Text("应用内登录") },
                )
                FilterChip(
                    selected = manualTab,
                    onClick = { manualTab = true },
                    label = { Text("手动 Token") },
                )
            }
            Spacer(Modifier.height(12.dp))

            if (!manualTab) {
                SectionCard(contentPadding = PaddingValues(12.dp)) {
                    Text(
                        text = "在下面的官方登录页完成登录。登录成功后会自动读取 Token 并加密保存在本机。",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppColors.Muted,
                        lineHeight = 18.sp,
                    )
                    Spacer(Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(480.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .border(1.dp, AppColors.Outline, RoundedCornerShape(16.dp))
                            .background(Color.White),
                    ) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx ->
                                val container = FrameLayout(ctx)
                                val web = TokenLoginWebView(
                                    context = ctx,
                                    container = container,
                                    onToken = { token, callback ->
                                        // May happen after this composable left the tree;
                                        // the callback still reports on the main thread and
                                        // saving is idempotent from the ViewModel's side.
                                        currentValidate(token) { ok, message ->
                                            callback(ok, message)
                                            if (ok) currentConnected()
                                        }
                                    },
                                    onStatus = { status -> webStatus = status },
                                )
                                container.addView(
                                    web,
                                    FrameLayout.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                    ),
                                )
                                webViewRef.value = web
                                container
                            },
                            onRelease = { container ->
                                webViewRef.value?.stopPolling()
                                webViewRef.value = null
                                container.removeAllViews()
                            },
                            update = { },
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = webStatus,
                        style = MaterialTheme.typography.labelMedium,
                        color = AppColors.Muted,
                        lineHeight = 18.sp,
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "弹窗被拦截或登录页加载失败？",
                            style = MaterialTheme.typography.labelSmall,
                            color = AppColors.Muted,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = {
                            manualError = null
                            manualTab = true
                        }) {
                            Text("改用手动 Token", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "应用只在 platform.deepseek.com 官方域名读取 localStorage 中的登录凭证，并在本机校验后才保存；凭证不会发送到任何第三方。第三方登录弹窗由对应网站提供，可能不允许在应用内嵌页面中登录。",
                    style = MaterialTheme.typography.labelSmall,
                    color = AppColors.Muted,
                    lineHeight = 17.sp,
                )
            } else {
                SectionCard {
                    Text(
                        text = "手动粘贴 userToken",
                        style = MaterialTheme.typography.titleMedium,
                        color = AppColors.Ink,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "1. 用浏览器打开 platform.deepseek.com 并登录。\n2. 在浏览器开发者工具中查看 localStorage 的 userToken（通常是带 value 字段的 JSON）。\n3. 粘贴到下方，本应用会先向官方平台验证，再加密保存在本机。",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppColors.Muted,
                        lineHeight = 20.sp,
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = tokenInput,
                        onValueChange = {
                            tokenInput = it
                            manualError = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("平台 userToken") },
                        placeholder = { Text("粘贴 userToken，不要粘贴密码") },
                        minLines = 3,
                        maxLines = 6,
                        singleLine = false,
                        isError = manualError != null,
                        visualTransformation = if (tokenVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { tokenVisible = !tokenVisible }) {
                                Icon(
                                    imageVector = if (tokenVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (tokenVisible) "隐藏 Token" else "显示 Token",
                                )
                            }
                        },
                    )
                    if (manualError != null) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = manualError ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = AppColors.Error,
                            lineHeight = 18.sp,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { submitManual() },
                        enabled = tokenInput.isNotBlank() && !manualBusy,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        if (manualBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = Color.White,
                            )
                            Spacer(Modifier.size(8.dp))
                        }
                        Text(if (manualBusy) "验证中…" else "验证并保存")
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Token 会过期。出现“需重新登录”时，重新登录或重新粘贴最新的 userToken 即可。不会要求或保存你的账号密码。",
                        style = MaterialTheme.typography.labelSmall,
                        color = AppColors.Muted,
                        lineHeight = 17.sp,
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = if (hasUserToken) {
                        if (email.isNotBlank()) "当前已连接：$email。粘贴新的 Token 会验证并替换现有登录。" else "当前已有平台登录。粘贴新的 Token 会验证并替换现有登录。"
                    } else {
                        "没有平台登录也可以只使用 API Key 查看余额：连接后在设置中配置。"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = AppColors.Muted,
                    lineHeight = 17.sp,
                )
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}
