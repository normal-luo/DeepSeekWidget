package com.overwater.deepseekwidget.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.overwater.deepseekwidget.core.RefreshErrorKind
import com.overwater.deepseekwidget.core.formatMoney
import java.math.BigDecimal

@Composable
fun SettingsScreen(
    state: UiState,
    onBack: () -> Unit,
    onConnect: (manual: Boolean) -> Unit,
    onAppearance: () -> Unit,
    onAddWidget: () -> Unit,
    onLoggedOut: () -> Unit,
    viewModel: MainViewModel,
) {
    var showApiDialog by rememberSaveable { mutableStateOf(false) }
    var apiInput by rememberSaveable { mutableStateOf("") }
    var apiVisible by rememberSaveable { mutableStateOf(false) }
    var apiError by remember { mutableStateOf<String?>(null) }
    var apiBusy by remember { mutableStateOf(false) }

    var removePlatformConfirm by rememberSaveable { mutableStateOf(false) }
    var removeApiConfirm by rememberSaveable { mutableStateOf(false) }
    var logoutConfirm by rememberSaveable { mutableStateOf(false) }

    var thresholdDialog by rememberSaveable { mutableStateOf(false) }
    var thresholdInput by rememberSaveable { mutableStateOf("") }
    var thresholdError by remember { mutableStateOf<String?>(null) }

    fun openApiDialog() {
        apiInput = ""
        apiVisible = false
        apiError = null
        showApiDialog = true
    }

    fun submitApiKey() {
        val key = apiInput.trim()
        if (key.isEmpty() || apiBusy) return
        apiBusy = true
        apiError = null
        viewModel.validateAndSaveApiKey(key) { ok, message ->
            apiBusy = false
            if (ok) {
                showApiDialog = false
                apiInput = ""
                apiVisible = false
                apiError = null
            } else {
                apiError = message
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        BackHeader(title = "设置", onBack = onBack)
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                CredentialsCard(
                    state = state,
                    onConnect = onConnect,
                    onRequestApiDialog = { openApiDialog() },
                    onRemovePlatform = { removePlatformConfirm = true },
                    onRemoveApiKey = { removeApiConfirm = true },
                )
            }
            item { RefreshSettingsCard(state, viewModel::setRefreshMinutes) }
            item {
                LowBalanceCard(
                    threshold = state.lowBalanceThreshold,
                    currency = state.snapshot.currency,
                    onEdit = {
                        thresholdInput = state.lowBalanceThreshold.toPlainString()
                        thresholdError = null
                        thresholdDialog = true
                    },
                )
            }
            item { PersonalizationCard(onAppearance, onAddWidget) }
            item { PrivacyCard() }
            if (state.hasAnyCredential) {
                item {
                    OutlinedButton(
                        onClick = { logoutConfirm = true },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AppColors.Error),
                        border = BorderStroke(1.dp, AppColors.Error.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text("退出登录并清除本机凭证")
                    }
                }
            }
        }
    }

    if (showApiDialog) {
        AlertDialog(
            onDismissRequest = { if (!apiBusy) showApiDialog = false },
            title = { Text(if (state.hasApiKey) "更新 API Key" else "配置 API Key") },
            text = {
                Column {
                    Text(
                        text = "API Key 仅用于读取 DeepSeek 官方余额（api.deepseek.com），不会用于获取 Token 用量。应用会先向官方验证，再加密保存在本机。",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppColors.Muted,
                        lineHeight = 18.sp,
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = apiInput,
                        onValueChange = {
                            apiInput = it
                            apiError = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("API Key") },
                        placeholder = { Text("sk-...") },
                        singleLine = true,
                        isError = apiError != null,
                        visualTransformation = if (apiVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { apiVisible = !apiVisible }) {
                                Icon(
                                    imageVector = if (apiVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (apiVisible) "隐藏 API Key" else "显示 API Key",
                                )
                            }
                        },
                        supportingText = apiError?.let { message -> { Text(message, color = AppColors.Error) } },
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { submitApiKey() },
                    enabled = apiInput.isNotBlank() && !apiBusy,
                ) {
                    if (apiBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = Color.White,
                        )
                        Spacer(Modifier.size(8.dp))
                    }
                    Text(if (apiBusy) "验证中…" else "验证并保存")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showApiDialog = false },
                    enabled = !apiBusy,
                ) {
                    Text("取消")
                }
            },
        )
    }

    if (removePlatformConfirm) {
        AlertDialog(
            onDismissRequest = { removePlatformConfirm = false },
            title = { Text("移除平台登录？") },
            text = {
                Text(
                    text = "将清除本机保存的平台登录 Token，Token 用量与平台余额将停止更新。如果还配置了 API Key，仍会显示官方余额。",
                    style = MaterialTheme.typography.bodyMedium,
                    lineHeight = 21.sp,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        removePlatformConfirm = false
                        viewModel.removePlatformToken()
                    },
                ) {
                    Text("移除", color = AppColors.Error)
                }
            },
            dismissButton = {
                TextButton(onClick = { removePlatformConfirm = false }) { Text("取消") }
            },
        )
    }

    if (removeApiConfirm) {
        AlertDialog(
            onDismissRequest = { removeApiConfirm = false },
            title = { Text("移除 API Key？") },
            text = {
                Text(
                    text = "将清除本机保存的 API Key，官方余额将停止更新。如果还登录了平台账号，仍会显示平台余额和用量。",
                    style = MaterialTheme.typography.bodyMedium,
                    lineHeight = 21.sp,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        removeApiConfirm = false
                        viewModel.removeApiKey()
                    },
                ) {
                    Text("移除", color = AppColors.Error)
                }
            },
            dismissButton = {
                TextButton(onClick = { removeApiConfirm = false }) { Text("取消") }
            },
        )
    }

    if (thresholdDialog) {
        AlertDialog(
            onDismissRequest = { thresholdDialog = false },
            title = { Text("低余额提醒") },
            text = {
                Column {
                    Text(
                        text = "当账户余额低于这个金额时，小组件会显示“余额偏低”提醒。输入 0 可关闭提醒。",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppColors.Muted,
                        lineHeight = 18.sp,
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = thresholdInput,
                        onValueChange = {
                            thresholdInput = it.filter { ch -> ch.isDigit() || ch == '.' }.take(12)
                            thresholdError = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("提醒阈值（${state.snapshot.currency}）") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        isError = thresholdError != null,
                        supportingText = thresholdError?.let { message -> { Text(message, color = AppColors.Error) } },
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val value = thresholdInput.trim().toBigDecimalOrNull()
                        if (value == null || value < BigDecimal.ZERO) {
                            thresholdError = "请输入不小于 0 的数字，例如 10 或 5.5"
                        } else {
                            viewModel.setLowBalanceThreshold(value)
                            thresholdDialog = false
                        }
                    },
                ) {
                    Text("保存")
                }
            },
            dismissButton = {
                TextButton(onClick = { thresholdDialog = false }) { Text("取消") }
            },
        )
    }

    if (logoutConfirm) {
        AlertDialog(
            onDismissRequest = { logoutConfirm = false },
            title = { Text("退出登录？") },
            text = {
                Text(
                    text = "将清除本机保存的平台 Token、API Key 和本地缓存数据，并停止小组件刷新。桌面上的小组件会保留，但会显示为“未配置”。",
                    style = MaterialTheme.typography.bodyMedium,
                    lineHeight = 21.sp,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        logoutConfirm = false
                        viewModel.logout { onLoggedOut() }
                    },
                ) {
                    Text("退出并清除", color = AppColors.Error)
                }
            },
            dismissButton = {
                TextButton(onClick = { logoutConfirm = false }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun CredentialsCard(
    state: UiState,
    onConnect: (manual: Boolean) -> Unit,
    onRequestApiDialog: () -> Unit,
    onRemovePlatform: () -> Unit,
    onRemoveApiKey: () -> Unit,
) {
    val snapshot = state.snapshot
    SectionCard {
        Text("账号与凭证", style = MaterialTheme.typography.titleMedium, color = AppColors.Ink)
        Spacer(Modifier.height(12.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "平台账号",
                style = MaterialTheme.typography.titleSmall,
                color = AppColors.Ink,
                modifier = Modifier.weight(1f),
            )
            when {
                !state.hasUserToken -> SoftTag("未登录", Color(0xFFEFEADD), AppColors.Muted)
                snapshot.needsRelogin || snapshot.errorKind == RefreshErrorKind.PLATFORM_AUTH ->
                    SoftTag("登录已过期", AppColors.Coral.copy(alpha = 0.6f), AppColors.Ink)
                else -> SoftTag("已登录", AppColors.SoftBlue, AppColors.DeepBlue)
            }
        }
        Spacer(Modifier.height(6.dp))
        if (state.hasUserToken) {
            Text(
                text = snapshot.email.ifBlank { "已保存平台登录凭证" },
                style = MaterialTheme.typography.bodyMedium,
                color = AppColors.Ink,
                maxLines = 1,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "用于读取平台余额、今日/本月 Token 用量与消费。凭证只保存在本机 Keystore 加密存储中。",
                style = MaterialTheme.typography.bodySmall,
                color = AppColors.Muted,
                lineHeight = 19.sp,
            )
            when {
                snapshot.needsRelogin || snapshot.errorKind == RefreshErrorKind.PLATFORM_AUTH -> {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "平台登录已过期，请重新登录以恢复余额与用量更新。旧数据会保留到刷新成功。",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppColors.Error,
                        lineHeight = 18.sp,
                    )
                }
                snapshot.errorKind == RefreshErrorKind.PLATFORM_API || snapshot.errorKind == RefreshErrorKind.PLATFORM_NETWORK -> {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = snapshot.errorMessage.ifBlank { "平台数据刷新失败，稍后会自动重试。" },
                        style = MaterialTheme.typography.bodySmall,
                        color = AppColors.Error,
                        lineHeight = 18.sp,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { onConnect(false) },
                modifier = Modifier.fillMaxWidth().height(46.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                Text(if (snapshot.needsRelogin || snapshot.errorKind == RefreshErrorKind.PLATFORM_AUTH) "重新登录" else "重新登录 / 切换账号")
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = { onConnect(true) },
                    contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp),
                ) {
                    Text("手动粘贴 Token")
                }
                Spacer(Modifier.weight(1f))
                TextButton(
                    onClick = onRemovePlatform,
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                ) {
                    Text("移除平台登录", color = AppColors.Error)
                }
            }
        } else {
            Text(
                text = "在应用内登录 DeepSeek 平台，可查看余额、今日/本月 Token 用量与消费。",
                style = MaterialTheme.typography.bodySmall,
                color = AppColors.Muted,
                lineHeight = 19.sp,
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { onConnect(false) },
                modifier = Modifier.fillMaxWidth().height(46.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                Text("登录 DeepSeek 平台")
            }
            TextButton(
                onClick = { onConnect(true) },
                contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp),
            ) {
                Text("手动粘贴 Token")
            }
        }

        HorizontalDivider(
            modifier = Modifier.padding(vertical = 14.dp),
            color = AppColors.Outline.copy(alpha = 0.7f),
        )

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "API Key",
                style = MaterialTheme.typography.titleSmall,
                color = AppColors.Ink,
                modifier = Modifier.weight(1f),
            )
            if (state.hasApiKey) {
                SoftTag("已配置", AppColors.SoftBlue, AppColors.DeepBlue)
            } else {
                SoftTag("未配置", Color(0xFFEFEADD), AppColors.Muted)
            }
        }
        Spacer(Modifier.height(6.dp))
        if (state.hasApiKey) {
            Text(
                text = "仅用于读取 DeepSeek 官方余额（api.deepseek.com），不用于 Token 用量。",
                style = MaterialTheme.typography.bodySmall,
                color = AppColors.Muted,
                lineHeight = 19.sp,
            )
            if (snapshot.errorKind == RefreshErrorKind.API_KEY_AUTH) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "API Key 无效或已过期，请更新。",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppColors.Error,
                    lineHeight = 18.sp,
                )
            } else if (snapshot.errorKind == RefreshErrorKind.API_KEY_NETWORK || snapshot.errorKind == RefreshErrorKind.API_KEY_API) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = snapshot.errorMessage.ifBlank { "官方余额刷新失败，稍后会自动重试。" },
                    style = MaterialTheme.typography.bodySmall,
                    color = AppColors.Error,
                    lineHeight = 18.sp,
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(
                    onClick = onRequestApiDialog,
                    modifier = Modifier.weight(1f).height(44.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text("更新 API Key")
                }
                Spacer(Modifier.size(8.dp))
                TextButton(onClick = onRemoveApiKey) {
                    Text("移除", color = AppColors.Error)
                }
            }
        } else {
            Text(
                text = "选填。配置后可直接读取官方余额（api.deepseek.com），即使不登录平台账号也能看到剩余金额。",
                style = MaterialTheme.typography.bodySmall,
                color = AppColors.Muted,
                lineHeight = 19.sp,
            )
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = onRequestApiDialog,
                modifier = Modifier.fillMaxWidth().height(46.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                Text("配置 API Key")
            }
        }

        Spacer(Modifier.height(10.dp))
        Text(
            text = "凭证只保存在本机，使用 Android Keystore 加密；不会写入小组件数据，也不会通过日志或备份导出。",
            style = MaterialTheme.typography.labelSmall,
            color = AppColors.Muted,
            lineHeight = 17.sp,
        )
    }
}

@Composable
private fun RefreshSettingsCard(state: UiState, onSetMinutes: (Int) -> Unit) {
    SectionCard {
        Text("刷新频率", style = MaterialTheme.typography.titleMedium, color = AppColors.Ink)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(15, 30, 60).forEach { minutes ->
                FilterChip(
                    selected = state.refreshMinutes == minutes,
                    onClick = { onSetMinutes(minutes) },
                    label = { Text("$minutes 分钟") },
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = "小组件由系统定时调度刷新（最短 15 分钟），华为/EMUI 的省电策略可能让刷新延后。时间不准时，可以点小组件上的 ↻ 或打开应用立即刷新；实际更新时间会显示在小组件底部。",
            style = MaterialTheme.typography.bodySmall,
            color = AppColors.Muted,
            lineHeight = 19.sp,
        )
    }
}

@Composable
private fun LowBalanceCard(threshold: BigDecimal, currency: String, onEdit: () -> Unit) {
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("低余额提醒", style = MaterialTheme.typography.titleSmall, color = AppColors.Ink)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (threshold.compareTo(BigDecimal.ZERO) <= 0) {
                        "已关闭低余额提醒"
                    } else {
                        "余额低于 ${formatMoney(threshold, currency)} 时，小组件显示“余额偏低”。"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = AppColors.Muted,
                    lineHeight = 19.sp,
                )
            }
            Spacer(Modifier.size(8.dp))
            TextButton(onClick = onEdit) {
                Text("修改", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun PersonalizationCard(onAppearance: () -> Unit, onAddWidget: () -> Unit) {
    SectionCard {
        Text("个性化", style = MaterialTheme.typography.titleMedium, color = AppColors.Ink)
        Spacer(Modifier.height(4.dp))
        SettingsActionRow(
            icon = Icons.Filled.Palette,
            title = "小组件外观",
            subtitle = "背景/图片、文字颜色与逐段样式、文本框、内容与图表",
            onClick = onAppearance,
        )
        Spacer(Modifier.height(2.dp))
        SettingsActionRow(
            icon = Icons.Filled.Add,
            title = "添加桌面小组件",
            subtitle = "2×2 固定尺寸；文字、文本框、图表均可调",
            onClick = onAddWidget,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "所有 DeepSeek 小组件共用同一套外观设置，可在“设置 → 小组件外观”中统一修改；小组件固定为 2×2。",
            style = MaterialTheme.typography.labelSmall,
            color = AppColors.Muted,
            lineHeight = 17.sp,
        )
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = AppColors.DeepBlue, modifier = Modifier.size(22.dp))
        Spacer(Modifier.size(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = AppColors.Ink)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = AppColors.Muted, lineHeight = 18.sp)
        }
        Icon(imageVector = Icons.Filled.ChevronRight, contentDescription = null, tint = AppColors.Muted, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun PrivacyCard() {
    SectionCard {
        Text("隐私与说明", style = MaterialTheme.typography.titleMedium, color = AppColors.Ink)
        Spacer(Modifier.height(8.dp))
        Text(
            text = "• 平台登录凭证和 API Key 只保存在本机，使用 Android Keystore 的 AES-GCM 加密。\n• 桌面小组件只读取非敏感数据快照（余额、用量、更新时间），不保存凭证。\n• 应用只请求 api.deepseek.com 与 platform.deepseek.com，没有自建服务器、统计 SDK 或广告。\n• 平台用量来自网页同源的非公开接口，可能随官方改版而变化；数据仅供参考，请以官方页面为准。\n• 不提供账号密码登录，不需要开启悬浮窗、后台自启动或存储权限。",
            style = MaterialTheme.typography.bodySmall,
            color = AppColors.Muted,
            lineHeight = 20.sp,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "版本 1.3.0 · 个人自用侧载版",
            style = MaterialTheme.typography.labelSmall,
            color = AppColors.Muted,
        )
    }
}
