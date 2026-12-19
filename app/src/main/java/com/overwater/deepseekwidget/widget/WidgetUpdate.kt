package com.overwater.deepseekwidget.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.util.Log
import com.overwater.deepseekwidget.core.computeWidgetStatus
import com.overwater.deepseekwidget.core.staleAfterMs
import com.overwater.deepseekwidget.data.CredentialStore
import com.overwater.deepseekwidget.data.SettingsStore
import com.overwater.deepseekwidget.data.SnapshotStore
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Refreshes every widget instance of this app from local state (no network). */
object WidgetUpdate {
    const val TAG = "DeepSeekWidget"
    const val MAX_BITMAP_AREA_PX = 150_000L
    const val MAX_BITMAP_SIDE_PX = 480
    const val FALLBACK_WIDTH_DP = 140f
    const val FALLBACK_HEIGHT_DP = 140f

    /** Side of the square card used when the platform cannot resize it at runtime. */
    const val FALLBACK_CARD_SIDE_DP = 110f

    fun updateAll(context: Context) {
        val app = context.applicationContext
        try {
            val manager = AppWidgetManager.getInstance(app)
            val component = ComponentName(app, DeepSeekWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isEmpty()) return
            val snapshot = SnapshotStore(app).load()
            val settings = SettingsStore(app)
            val credentials = CredentialStore(app)
            val hasCredentials = credentials.hasAny()
            val hasPlatformCredential = credentials.hasPlatformCredential()
            val now = System.currentTimeMillis()
            val statusInfo = computeWidgetStatus(
                snapshot = snapshot,
                hasCredentials = hasCredentials,
                nowMillis = now,
                refreshMinutes = settings.refreshMinutes,
                lowBalanceThreshold = settings.lowBalanceThreshold,
                refreshingSince = settings.refreshingSince,
            )
            val appearance = settings.appearance
            val density = app.resources.displayMetrics.density
            for (id in ids) {
                try {
                    val options = manager.getAppWidgetOptions(id)
                    val widthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
                        .takeIf { it > 0 }?.toFloat() ?: FALLBACK_WIDTH_DP
                    val heightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
                        .takeIf { it > 0 }?.toFloat() ?: FALLBACK_HEIGHT_DP
                    // The launcher cell for a 2x2 widget is not necessarily square.
                    // Always render a square card and let the host center it, so the
                    // canvas is never stretched by ImageView scaling.
                    val sideDp = cardSideDp(
                        widthDp = widthDp,
                        heightDp = heightDp,
                        supportsDynamicSize = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
                    )
                    val (sidePx, _) = targetSize(sideDp, sideDp, density)
                    val views = WidgetViewRenderer.build(
                        context = app,
                        snapshot = snapshot,
                        hasCredentials = hasCredentials,
                        hasPlatformCredential = hasPlatformCredential,
                        appearance = appearance,
                        statusInfo = statusInfo,
                        widthPx = sidePx,
                        heightPx = sidePx,
                        widthDp = sideDp,
                        heightDp = sideDp,
                        density = density,
                        appWidgetId = id,
                        nowMillis = now,
                        refreshingSince = settings.refreshingSince,
                    )
                    manager.updateAppWidget(id, views)
                } catch (t: Throwable) {
                    Log.e(TAG, "Widget update failed for id " + id, t)
                }
            }
        } catch (t: Throwable) {
            Log.e(TAG, "updateAll failed", t)
        }
    }

    /**
     * Square side length in dp for the widget card. From Android 12 (API 31)
     * the card can be sized at runtime, so use the smaller side of the
     * launcher-reported bounds and center that square in the cell. Older
     * systems keep the fixed 110dp square declared in the layout XML.
     */
    fun cardSideDp(widthDp: Float, heightDp: Float, supportsDynamicSize: Boolean): Float =
        if (supportsDynamicSize) {
            min(widthDp, heightDp).coerceAtLeast(1f)
        } else {
            FALLBACK_CARD_SIDE_DP
        }

    /**
     * Bitmap size in pixels for the current widget bounds. 2x2 widgets on a
     * 3x phone are ~420px; the area/side caps keep each bitmap far below the
     * binder transaction limit while staying crisp.
     */
    fun targetSize(widthDp: Float, heightDp: Float, density: Float): Pair<Int, Int> {
        var width = (widthDp * density).roundToInt().coerceAtLeast(1)
        var height = (heightDp * density).roundToInt().coerceAtLeast(1)
        val area = width.toLong() * height.toLong()
        if (area > MAX_BITMAP_AREA_PX) {
            val scale = sqrt(MAX_BITMAP_AREA_PX.toDouble() / area.toDouble())
            width = max(1, (width * scale).roundToInt())
            height = max(1, (height * scale).roundToInt())
        }
        val longest = max(width, height)
        if (longest > MAX_BITMAP_SIDE_PX) {
            val scale = MAX_BITMAP_SIDE_PX.toDouble() / longest
            width = max(1, (width * scale).roundToInt())
            height = max(1, (height * scale).roundToInt())
        }
        return width to height
    }
}
