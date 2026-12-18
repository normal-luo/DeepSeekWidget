package com.overwater.deepseekwidget.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.overwater.deepseekwidget.MainActivity
import com.overwater.deepseekwidget.R
import com.overwater.deepseekwidget.core.Appearance
import com.overwater.deepseekwidget.core.BadgeStyle
import com.overwater.deepseekwidget.core.WidgetSnapshot
import com.overwater.deepseekwidget.core.WidgetStatus
import com.overwater.deepseekwidget.core.WidgetStatusInfo
import com.overwater.deepseekwidget.core.formatMoney
import com.overwater.deepseekwidget.core.formatRelativeTime
import com.overwater.deepseekwidget.core.formatTokens
import com.overwater.deepseekwidget.core.resolveTextPalette
import java.time.ZoneId

/** Builds the RemoteViews for one widget instance. */
object WidgetViewRenderer {
    private const val HEADER_TEXT = "DeepSeek · 余额"
    private const val BADGE_TEXT_COLOR = 0xFF16211E.toInt()

    fun build(
        context: Context,
        snapshot: WidgetSnapshot,
        hasCredentials: Boolean,
        hasPlatformCredential: Boolean,
        appearance: Appearance,
        statusInfo: WidgetStatusInfo,
        widthPx: Int,
        heightPx: Int,
        hasEnoughHeightForMonthRow: Boolean,
        appWidgetId: Int,
        nowMillis: Long,
        refreshingSince: Long,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_deepseek)
        val palette = resolveTextPalette(appearance)
        val background = WidgetBackgroundRenderer.render(
            context = context,
            appearance = appearance,
            mood = statusInfo.mascotMood,
            widthPx = widthPx,
            heightPx = heightPx,
        )
        views.setImageViewBitmap(R.id.widget_bg, background)

        val notConfigured = statusInfo.status == WidgetStatus.NOT_CONFIGURED
        val currency = snapshot.currency.ifBlank { "CNY" }
        views.setTextViewText(R.id.widget_header, HEADER_TEXT)
        views.setTextColor(R.id.widget_header, palette.secondary)

        // Leave room at the right of the footer so the refresh button never covers the mascot.
        views.setViewPadding(
            R.id.widget_footer, 0, 0,
            WidgetBackgroundRenderer.footerReservePx(widthPx, heightPx), 0,
        )

        val balanceText = when {
            !hasCredentials || notConfigured -> "—"
            snapshot.balance != null -> formatMoney(snapshot.balance, currency)
            else -> "—"
        }
        views.setTextViewText(R.id.widget_balance, balanceText)
        views.setTextColor(R.id.widget_balance, palette.primary)
        // autoSizeTextType is not RemoteViews-safe on all launchers; size it here instead.
        val balanceSizeSp = when {
            balanceText.length <= 7 -> 29f
            balanceText.length <= 10 -> 23f
            else -> 19f
        }
        views.setTextViewTextSize(R.id.widget_balance, TypedValue.COMPLEX_UNIT_SP, balanceSizeSp)

        val todayText = when {
            notConfigured -> "今日 —"
            snapshot.todayTokens != null && snapshot.todayCost != null ->
                "今日 ${formatTokens(snapshot.todayTokens)} tokens · ${formatMoney(snapshot.todayCost, currency)}"
            !hasPlatformCredential -> "今日 — · 需登录平台"
            else -> "今日 —"
        }
        views.setTextViewText(R.id.widget_today, todayText)
        views.setTextColor(R.id.widget_today, palette.secondary)

        val showMonth = hasPlatformCredential && hasEnoughHeightForMonthRow
        if (showMonth) {
            val monthText = if (snapshot.monthTokens != null && snapshot.monthCost != null) {
                "本月 ${formatTokens(snapshot.monthTokens)} tokens · ${formatMoney(snapshot.monthCost, currency)}"
            } else {
                "本月 —"
            }
            views.setViewVisibility(R.id.widget_month, View.VISIBLE)
            views.setTextViewText(R.id.widget_month, monthText)
            views.setTextColor(R.id.widget_month, palette.secondary)
        } else {
            views.setViewVisibility(R.id.widget_month, View.GONE)
        }

        val updatedText = when {
            notConfigured -> "点按打开应用完成配置"
            statusInfo.status == WidgetStatus.NEEDS_RELOGIN -> "登录已过期，点按重新登录"
            else -> formatRelativeTime(
                updatedAt = snapshot.updatedAt,
                now = nowMillis,
                refreshingSince = refreshingSince,
                zone = ZoneId.systemDefault(),
            )
        }
        views.setTextViewText(R.id.widget_updated, updatedText)
        views.setTextColor(R.id.widget_updated, palette.tertiary)

        // Status badge
        if (statusInfo.badgeStyle == BadgeStyle.NONE || statusInfo.badgeText.isBlank()) {
            views.setViewVisibility(R.id.widget_badge, View.GONE)
        } else {
            views.setViewVisibility(R.id.widget_badge, View.VISIBLE)
            views.setTextViewText(R.id.widget_badge, statusInfo.badgeText)
            views.setTextColor(R.id.widget_badge, BADGE_TEXT_COLOR)
            views.setInt(R.id.widget_badge, "setBackgroundResource", badgeDrawable(statusInfo.badgeStyle))
        }

        // Refresh button
        if (statusInfo.showRefresh) {
            views.setViewVisibility(R.id.widget_refresh, View.VISIBLE)
            views.setTextColor(R.id.widget_refresh, palette.secondary)
            views.setOnClickPendingIntent(R.id.widget_refresh, refreshPendingIntent(context, appWidgetId))
        } else {
            views.setViewVisibility(R.id.widget_refresh, View.GONE)
        }

        views.setOnClickPendingIntent(R.id.widget_root, openAppPendingIntent(context, appWidgetId))
        return views
    }

    private fun badgeDrawable(style: BadgeStyle): Int = when (style) {
        BadgeStyle.NONE -> R.drawable.bg_badge_neutral
        BadgeStyle.NEUTRAL -> R.drawable.bg_badge_neutral
        BadgeStyle.WARN -> R.drawable.bg_badge_warn
        BadgeStyle.STALE -> R.drawable.bg_badge_stale
        BadgeStyle.DANGER -> R.drawable.bg_badge_danger
    }

    private fun openAppPendingIntent(context: Context, appWidgetId: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = MainActivity.ACTION_OPEN_FROM_WIDGET
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(
            context,
            appWidgetId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun refreshPendingIntent(context: Context, appWidgetId: Int): PendingIntent {
        val intent = Intent(context, DeepSeekWidgetProvider::class.java).apply {
            action = DeepSeekWidgetProvider.ACTION_MANUAL_REFRESH
        }
        return PendingIntent.getBroadcast(
            context,
            1_000_000 + appWidgetId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
