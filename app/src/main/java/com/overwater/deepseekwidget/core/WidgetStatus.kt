package com.overwater.deepseekwidget.core

import java.math.BigDecimal
import kotlin.math.max

enum class WidgetStatus { NOT_CONFIGURED, NEEDS_RELOGIN, ERROR, STALE, LOADING, LOW_BALANCE, NORMAL }

enum class BadgeStyle { NONE, NEUTRAL, WARN, STALE, DANGER }

enum class MascotMood { HAPPY, SLEEPY, DIZZY }

data class WidgetStatusInfo(
    val status: WidgetStatus,
    val badgeText: String,
    val badgeStyle: BadgeStyle,
    val mascotMood: MascotMood,
    val showRefresh: Boolean,
)

const val STALE_MIN_MS: Long = 45L * 60L * 1000L
const val STALE_REFRESH_MULTIPLIER: Int = 3

fun staleAfterMs(refreshMinutes: Int): Long {
    val minutes = refreshMinutes.coerceAtLeast(15).toLong()
    return max(STALE_MIN_MS, minutes * STALE_REFRESH_MULTIPLIER * 60_000L)
}

/**
 * Pure status decision used by both widgets and tests.
 * Priority: 未配置 > 需重登录 > 错误(无数据=错误 / 有数据=过期) > 无数据=加载中 >
 * 超过阈值=数据过期 > 余额偏低 > 正常.
 */
fun computeWidgetStatus(
    snapshot: WidgetSnapshot,
    hasCredentials: Boolean,
    nowMillis: Long,
    refreshMinutes: Int,
    lowBalanceThreshold: BigDecimal,
    refreshingSince: Long = 0L,
): WidgetStatusInfo {
    if (!hasCredentials || (!snapshot.configured && !snapshot.hasAnyData)) {
        return WidgetStatusInfo(
            status = WidgetStatus.NOT_CONFIGURED,
            badgeText = "未配置",
            badgeStyle = BadgeStyle.NEUTRAL,
            mascotMood = MascotMood.HAPPY,
            showRefresh = false,
        )
    }
    if (snapshot.needsRelogin || snapshot.errorKind == RefreshErrorKind.PLATFORM_AUTH) {
        return WidgetStatusInfo(
            status = WidgetStatus.NEEDS_RELOGIN,
            badgeText = "需重新登录",
            badgeStyle = BadgeStyle.DANGER,
            mascotMood = MascotMood.DIZZY,
            showRefresh = true,
        )
    }
    val hasData = snapshot.hasAnyData
    if (!hasData) {
        return if (snapshot.errorKind != RefreshErrorKind.NONE) {
            WidgetStatusInfo(
                status = WidgetStatus.ERROR,
                badgeText = "获取失败",
                badgeStyle = BadgeStyle.DANGER,
                mascotMood = MascotMood.SLEEPY,
                showRefresh = true,
            )
        } else {
            WidgetStatusInfo(
                status = WidgetStatus.LOADING,
                badgeText = "加载中",
                badgeStyle = BadgeStyle.NEUTRAL,
                mascotMood = MascotMood.HAPPY,
                showRefresh = true,
            )
        }
    }
    if (snapshot.errorKind != RefreshErrorKind.NONE) {
        val label = when (snapshot.errorKind) {
            RefreshErrorKind.API_KEY_AUTH -> "API Key 无效"
            else -> "获取失败"
        }
        return WidgetStatusInfo(
            status = WidgetStatus.STALE,
            badgeText = label,
            badgeStyle = BadgeStyle.DANGER,
            mascotMood = MascotMood.SLEEPY,
            showRefresh = true,
        )
    }
    val threshold = staleAfterMs(refreshMinutes)
    if (snapshot.updatedAt <= 0L || nowMillis - snapshot.updatedAt > threshold) {
        return WidgetStatusInfo(
            status = WidgetStatus.STALE,
            badgeText = "数据过期",
            badgeStyle = BadgeStyle.STALE,
            mascotMood = MascotMood.SLEEPY,
            showRefresh = true,
        )
    }
    val balance = snapshot.balance
    if (balance != null && lowBalanceThreshold > BigDecimal.ZERO && balance < lowBalanceThreshold) {
        return WidgetStatusInfo(
            status = WidgetStatus.LOW_BALANCE,
            badgeText = "余额偏低",
            badgeStyle = BadgeStyle.WARN,
            mascotMood = MascotMood.HAPPY,
            showRefresh = true,
        )
    }
    return WidgetStatusInfo(
        status = WidgetStatus.NORMAL,
        badgeText = "",
        badgeStyle = BadgeStyle.NONE,
        mascotMood = MascotMood.HAPPY,
        showRefresh = true,
    )
}

/** Minimum widget height (dp) at which the second usage row is shown. */
const val WIDGET_MONTH_ROW_MIN_HEIGHT_DP: Float = 126f
