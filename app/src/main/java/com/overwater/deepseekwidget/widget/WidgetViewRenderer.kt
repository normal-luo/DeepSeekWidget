package com.overwater.deepseekwidget.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.overwater.deepseekwidget.MainActivity
import com.overwater.deepseekwidget.R
import com.overwater.deepseekwidget.core.Appearance
import com.overwater.deepseekwidget.core.WidgetSnapshot
import com.overwater.deepseekwidget.core.WidgetStatusInfo
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Builds the RemoteViews for one widget instance. Only FrameLayout + ImageView
 * are inflated by the launcher (both are in the RemoteViews whitelist); all
 * text, charts and styling live in the bitmap produced by [WidgetRenderer].
 */
object WidgetViewRenderer {
    fun build(
        context: Context,
        snapshot: WidgetSnapshot,
        hasCredentials: Boolean,
        hasPlatformCredential: Boolean,
        appearance: Appearance,
        statusInfo: WidgetStatusInfo,
        widthPx: Int,
        heightPx: Int,
        widthDp: Float,
        heightDp: Float,
        density: Float,
        appWidgetId: Int,
        nowMillis: Long,
        refreshingSince: Long,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_deepseek)
        val sideDp = min(widthDp, heightDp)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Size the inner card as an exact square in dp and center it inside
            // the (possibly rectangular) launcher cell. Without this, changing
            // launcher cell aspect ratios stretch the bitmap.
            views.setViewLayoutWidth(R.id.widget_card, sideDp, TypedValue.COMPLEX_UNIT_DIP)
            views.setViewLayoutHeight(R.id.widget_card, sideDp, TypedValue.COMPLEX_UNIT_DIP)
        }
        val bitmap = WidgetRenderer.render(
            context = context,
            appearance = appearance,
            snapshot = snapshot,
            hasCredentials = hasCredentials,
            hasPlatformCredential = hasPlatformCredential,
            statusInfo = statusInfo,
            widthPx = widthPx,
            heightPx = heightPx,
            nowMillis = nowMillis,
            refreshingSince = refreshingSince,
        )
        views.setImageViewBitmap(R.id.widget_canvas, bitmap)

        if (statusInfo.showRefresh) {
            views.setViewVisibility(R.id.widget_refresh_layer, View.VISIBLE)
            views.setViewVisibility(R.id.widget_refresh, View.VISIBLE)
            val (fx, fy) = WidgetRenderer.refreshCenterFraction(widthPx, heightPx)
            // The refresh layer lives inside the square card, so compute its
            // padding against the card side rather than the launcher cell.
            val cardSidePx = max(1f, sideDp * density)
            val hitHalf = 22f * density
            val maxOffset = max(0, (cardSidePx - hitHalf * 2f).roundToInt())
            val cx = fx * cardSidePx
            val cy = fy * cardSidePx
            val left = (cx - hitHalf).roundToInt().coerceIn(0, maxOffset)
            val top = (cy - hitHalf).roundToInt().coerceIn(0, maxOffset)
            views.setViewPadding(R.id.widget_refresh_layer, left, top, 0, 0)
            views.setOnClickPendingIntent(R.id.widget_refresh, refreshPendingIntent(context, appWidgetId))
        } else {
            views.setViewVisibility(R.id.widget_refresh_layer, View.GONE)
        }

        views.setOnClickPendingIntent(R.id.widget_root, openAppPendingIntent(context, appWidgetId))
        return views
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
