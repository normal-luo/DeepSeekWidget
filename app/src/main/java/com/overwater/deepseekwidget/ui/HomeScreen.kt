package com.overwater.deepseekwidget.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.overwater.deepseekwidget.core.Appearance
import com.overwater.deepseekwidget.core.BalanceSource
import com.overwater.deepseekwidget.core.DailyUsage
import com.overwater.deepseekwidget.core.ModelUsage
import com.overwater.deepseekwidget.core.RefreshErrorKind
import com.overwater.deepseekwidget.core.formatDateTime
import com.overwater.deepseekwidget.core.formatMoney
import com.overwater.deepseekwidget.core.formatMonthDay
import com.overwater.deepseekwidget.core.formatRelativeTime
import com.overwater.deepseekwidget.core.formatTokens
import com.overwater.deepseekwidget.core.resolveTextPalette
import java.math.BigDecimal

@Composable
fun HomeScreen(
    state: UiState,
    onRefresh: () -> Unit,
    onConnect: () -> Unit,
    onSettings: () -> Unit,
    onAppearance: () -> Unit,
    onCustomizeHome: () -> Unit,
    onCustomizeWidget: () -> Unit,
) {
    val snapshot = state.snapshot
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { HomeHeader(state, onRefresh, onAppearance, onSettings) }
        if (state.refreshing) {
            item {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(50)),
                    color = AppColors.Blue,
                    trackColor = AppColors.SoftBlue,
                )
            }
        }
        if (snapshot.needsRelogin || snapshot.errorKind != RefreshErrorKind.NONE) {
            item { StatusBanner(state, onConnect, onRefresh, onSettings) }
        }
        item { BalanceHeroCard(state) }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onCustomizeHome,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                ) {
                    Text("自定义主页卡片", fontSize = 13.sp)
                }
                OutlinedButton(
                    onClick = onCustomizeWidget,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                ) {
                    Text("自定义小组件", fontSize = 13.sp)
                }
            }
        }
        if (!state.hasAnyCredential) {
            item { EmptyConnectCard(onConnect) }
        } else {
            item { UsageStatsCard(state) }
            if (!state.hasUserToken && state.hasApiKey) {
                item { ApiKeyOnlyCard(onConnect) }
            }
            item { WeeklyUsageCard(state) }
            if (snapshot.models.isNotEmpty()) {
                item { ModelBreakdownCard(snapshot.models, snapshot.currency) }
            }
        }
        item { FooterNote(state) }
    }
}

@Composable
private fun HomeHeader(
    state: UiState,
    onRefresh: () -> Unit,
    onAppearance: () -> Unit,
    onSettings: () -> Unit,
) {
    val email = state.snapshot.email
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = "DeepSeek 余额", style = MaterialTheme.typography.headlineSmall, color = AppColors.Ink)
            Text(
                text = if (email.isNotBlank()) "已连接 $email" else "DeepSeek 余额与用量",
                style = MaterialTheme.typography.bodySmall,
                color = AppColors.Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onRefresh, enabled = state.hasAnyCredential && !state.refreshing) {
            Icon(
                imageVector = Icons.Filled.Refresh,
                contentDescription = "刷新",
                tint = if (state.hasAnyCredential) AppColors.Ink else AppColors.Outline,
            )
        }
        IconButton(onClick = onAppearance) {
            Icon(Icons.Filled.Palette, contentDescription = "外观", tint = AppColors.Ink)
        }
        IconButton(onClick = onSettings) {
            Icon(Icons.Filled.Settings, contentDescription = "设置", tint = AppColors.Ink)
        }
    }
}

@Composable
private fun StatusBanner(
    state: UiState,
    onConnect: () -> Unit,
    onRefresh: () -> Unit,
    onSettings: () -> Unit,
) {
    val snapshot = state.snapshot
    val message = when {
        snapshot.needsRelogin || snapshot.errorKind == RefreshErrorKind.PLATFORM_AUTH ->
            "平台登录已过期，Token 用量与平台余额已停止更新。重新登录即可恢复，旧数据会保留到刷新成功。"
        snapshot.errorKind == RefreshErrorKind.API_KEY_AUTH ->
            "API Key 无效或已过期，官方余额无法更新。"
        snapshot.errorMessage.isNotBlank() -> snapshot.errorMessage
        else -> "暂时无法获取最新数据，正在显示上次的缓存。"
    }
    SectionCard(
        contentPadding = PaddingValues(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
        modifier = Modifier.background(Color.Transparent, RoundedCornerShape(22.dp)),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = AppColors.Ink,
                lineHeight = 18.sp,
                modifier = Modifier.weight(1f),
            )
            val actionLabel: String
            val action: () -> Unit
            when {
                snapshot.needsRelogin || snapshot.errorKind == RefreshErrorKind.PLATFORM_AUTH -> {
                    actionLabel = "重新登录"; action = onConnect
                }
                snapshot.errorKind == RefreshErrorKind.API_KEY_AUTH -> {
                    actionLabel = "更新 Key"; action = onSettings
                }
                else -> {
                    actionLabel = "重试"; action = onRefresh
                }
            }
            TextButton(onClick = action, enabled = !state.refreshing) {
                Text(actionLabel, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun BalanceHeroCard(state: UiState) {
    val snapshot = state.snapshot
    val threshold = state.lowBalanceThreshold
    val balance = snapshot.balance
    val showLow = balance != null && threshold > BigDecimal.ZERO && balance < threshold
    val palette = resolveTextPalette(Appearance(bgColorArgb = state.homeCardStyle.bgColorArgb))
    val primary = Color(palette.primary)
    val secondary = Color(palette.secondary)
    val tertiary = Color(palette.tertiary)
    val tagText: String?
    val tagBg: Color
    val tagFg: Color
    when {
        !state.hasAnyCredential -> { tagText = null; tagBg = Color.Transparent; tagFg = primary }
        snapshot.needsRelogin -> { tagText = "需重新登录"; tagBg = AppColors.Coral; tagFg = AppColors.Ink }
        showLow -> { tagText = "余额偏低"; tagBg = AppColors.Amber; tagFg = AppColors.Ink }
        snapshot.balanceSource == BalanceSource.OFFICIAL -> {
            tagText = "官方余额"; tagBg = primary.copy(alpha = 0.18f); tagFg = primary
        }
        snapshot.balanceSource == BalanceSource.PLATFORM -> {
            tagText = "平台摘要"; tagBg = primary.copy(alpha = 0.18f); tagFg = primary
        }
        else -> { tagText = null; tagBg = Color.Transparent; tagFg = primary }
    }

    val balanceText = if (balance != null && state.hasAnyCredential) {
        formatMoney(balance, snapshot.currency)
    } else {
        "—"
    }
    val subText = when {
        !state.hasAnyCredential -> "连接后在这里看到账户余额"
        snapshot.granted != null && snapshot.toppedUp != null ->
            "赠金 ${formatMoney(snapshot.granted, snapshot.currency)} · 充值 ${formatMoney(snapshot.toppedUp, snapshot.currency)}"
        !state.hasUserToken && state.hasApiKey -> "API Key · 只读取官方余额"
        else -> ""
    }
    val updatedText = if (state.refreshing) {
        "正在刷新…"
    } else {
        formatRelativeTime(snapshot.updatedAt, System.currentTimeMillis())
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(204.dp)
            .clip(RoundedCornerShape(28.dp)),
    ) {
        HomeCardBackground(
            style = state.homeCardStyle,
            imageVersion = state.homeImageVersion,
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
                if (tagText != null) SoftTag(tagText, tagBg, tagFg)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = balanceText,
                color = primary,
                fontSize = 36.sp,
                lineHeight = 40.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subText.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subText,
                    color = secondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = updatedText,
                color = tertiary,
                fontSize = 11.sp,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun UsageStatsCard(state: UiState) {
    val snapshot = state.snapshot
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("用量与消费", style = MaterialTheme.typography.titleMedium, color = AppColors.Ink, modifier = Modifier.weight(1f))
            if (state.refreshing) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = AppColors.Blue)
            }
        }
        Spacer(Modifier.height(12.dp))
        if (snapshot.usageAvailable && snapshot.todayTokens != null && snapshot.todayCost != null &&
            snapshot.monthTokens != null && snapshot.monthCost != null
        ) {
            Row(modifier = Modifier.fillMaxWidth()) {
                UsageStat("今日 Token", formatTokens(snapshot.todayTokens), Modifier.weight(1f))
                UsageStat("今日消费", formatMoney(snapshot.todayCost, snapshot.currency), Modifier.weight(1f))
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 14.dp), color = AppColors.Outline.copy(alpha = 0.7f))
            Row(modifier = Modifier.fillMaxWidth()) {
                UsageStat("本月 Token", formatTokens(snapshot.monthTokens), Modifier.weight(1f))
                UsageStat("本月消费", formatMoney(snapshot.monthCost, snapshot.currency), Modifier.weight(1f))
            }
        } else {
            val placeholder = when {
                !state.hasUserToken -> "仅 API Key 只能读取余额；在应用内登录 DeepSeek 平台后，这里会显示今日/本月 Token 用量与消费。"
                snapshot.needsRelogin || snapshot.errorKind == RefreshErrorKind.PLATFORM_AUTH -> "平台登录已过期，重新登录后恢复用量数据。"
                state.refreshing -> "正在获取平台数据…"
                snapshot.errorMessage.isNotBlank() -> snapshot.errorMessage
                else -> "暂时没有用量数据，点右上角刷新重试。"
            }
            Text(placeholder, style = MaterialTheme.typography.bodyMedium, color = AppColors.Muted, lineHeight = 21.sp)
        }
    }
}

@Composable
private fun UsageStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = AppColors.Muted)
        Spacer(Modifier.height(3.dp))
        Text(value, style = MaterialTheme.typography.titleLarge, color = AppColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun EmptyConnectCard(onConnect: () -> Unit) {
    SectionCard {
        Text("还没有连接 DeepSeek", style = MaterialTheme.typography.titleMedium, color = AppColors.Ink)
        Spacer(Modifier.height(6.dp))
        Text(
            "登录平台账号可以查看余额、今日/本月 Token 用量与消费；也可以只配置 API Key 查看官方余额。",
            style = MaterialTheme.typography.bodyMedium,
            color = AppColors.Muted,
            lineHeight = 21.sp,
        )
        Spacer(Modifier.height(14.dp))
        Button(onClick = onConnect, modifier = Modifier.fillMaxWidth().height(48.dp)) {
            Text("连接 DeepSeek")
        }
    }
}

@Composable
private fun ApiKeyOnlyCard(onConnect: () -> Unit) {
    SectionCard {
        Text("只有 API Key，还看不到 Token 用量", style = MaterialTheme.typography.titleSmall, color = AppColors.Ink)
        Spacer(Modifier.height(4.dp))
        Text(
            "API Key 只能读取官方余额。在应用内登录 DeepSeek 平台账号后，就能显示 Token 用量、7 日趋势和按模型明细。",
            style = MaterialTheme.typography.bodySmall,
            color = AppColors.Muted,
            lineHeight = 19.sp,
        )
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = onConnect, contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp)) {
            Text("登录平台账号", fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun WeeklyUsageCard(state: UiState) {
    val daily = state.snapshot.daily
    SectionCard {
        Text("最近 7 天 Token", style = MaterialTheme.typography.titleMedium, color = AppColors.Ink)
        Spacer(Modifier.height(4.dp))
        if (daily.isEmpty() || !state.hasUserToken) {
            Text(
                if (!state.hasUserToken) "登录 DeepSeek 平台后展示最近 7 天的 Token 用量趋势。" else "还没有最近 7 天的用量数据。",
                style = MaterialTheme.typography.bodyMedium,
                color = AppColors.Muted,
                lineHeight = 21.sp,
                modifier = Modifier.padding(vertical = 8.dp),
            )
        } else {
            WeeklyBarChart(daily)
        }
    }
}

@Composable
private fun WeeklyBarChart(daily: List<DailyUsage>) {
    val days = daily.takeLast(7)
    val maxTokens = days.maxOfOrNull { it.tokens }?.coerceAtLeast(1L) ?: 1L
    Row(
        modifier = Modifier.fillMaxWidth().height(150.dp).padding(top = 6.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        days.forEachIndexed { index, day ->
            val fraction = (day.tokens.toFloat() / maxTokens.toFloat()).coerceIn(0f, 1f)
            val barHeight = (96f * fraction).coerceAtLeast(3f).dp
            val isToday = index == days.lastIndex
            Column(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom,
            ) {
                Text(
                    text = if (day.tokens == 0L) "0" else formatTokens(day.tokens),
                    color = AppColors.Muted,
                    fontSize = 8.sp,
                    maxLines = 1,
                    softWrap = false,
                )
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .width(16.dp)
                        .height(barHeight)
                        .clip(RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp, bottomStart = 2.dp, bottomEnd = 2.dp))
                        .background(if (isToday) AppColors.Blue else AppColors.Periwinkle),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (isToday) "今天" else formatMonthDay(day.date),
                    color = if (isToday) AppColors.Blue else AppColors.Muted,
                    fontSize = 9.sp,
                    fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun ModelBreakdownCard(models: List<ModelUsage>, currency: String) {
    SectionCard {
        Text("按模型（本月）", style = MaterialTheme.typography.titleMedium, color = AppColors.Ink)
        Spacer(Modifier.height(4.dp))
        models.take(10).forEachIndexed { index, model ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = model.model.ifBlank { "未知模型" },
                        style = MaterialTheme.typography.titleSmall,
                        color = AppColors.Ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (model.requests > 0L) {
                        Text(
                            text = "${model.requests} 次请求",
                            style = MaterialTheme.typography.labelSmall,
                            color = AppColors.Muted,
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${formatTokens(model.tokens)} tokens",
                        style = MaterialTheme.typography.titleSmall,
                        color = AppColors.Ink,
                    )
                    Text(
                        text = formatMoney(model.cost, currency),
                        style = MaterialTheme.typography.labelMedium,
                        color = AppColors.Muted,
                    )
                }
            }
            if (index != models.take(10).lastIndex) {
                HorizontalDivider(color = AppColors.Outline.copy(alpha = 0.45f))
            }
        }
        if (models.size > 10) {
            Spacer(Modifier.height(8.dp))
            Text("另有 ${models.size - 10} 个模型未显示", style = MaterialTheme.typography.labelSmall, color = AppColors.Muted)
        }
    }
}

@Composable
private fun FooterNote(state: UiState) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        val snapshot = state.snapshot
        if (state.hasAnyCredential) {
            Text(
                text = if (snapshot.updatedAt > 0L) "最近更新：${formatDateTime(snapshot.updatedAt)}" else "尚未成功更新",
                style = MaterialTheme.typography.labelSmall,
                color = AppColors.Muted,
                textAlign = TextAlign.Center,
            )
        }
        Text(
            text = "数据来自 DeepSeek 官方页面同源接口，仅供参考。小组件由系统调度刷新，可能略有延迟。",
            style = MaterialTheme.typography.labelSmall,
            color = AppColors.Muted,
            textAlign = TextAlign.Center,
            lineHeight = 16.sp,
            modifier = Modifier.padding(top = 4.dp, start = 8.dp, end = 8.dp),
        )
    }
}
