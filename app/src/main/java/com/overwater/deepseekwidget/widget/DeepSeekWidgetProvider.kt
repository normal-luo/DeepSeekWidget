package com.overwater.deepseekwidget.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import com.overwater.deepseekwidget.data.RefreshScheduler

class DeepSeekWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        safe("onUpdate") {
            WidgetUpdate.updateAll(context)
            RefreshScheduler.sync(context)
        }
    }

    override fun onEnabled(context: Context) {
        safe("onEnabled") { RefreshScheduler.sync(context) }
    }

    override fun onDisabled(context: Context) {
        safe("onDisabled") { RefreshScheduler.sync(context) }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        safe("onDeleted") {
            RefreshScheduler.sync(context)
            WidgetUpdate.updateAll(context)
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        safe("onAppWidgetOptionsChanged") { WidgetUpdate.updateAll(context) }
    }

    override fun onRestored(context: Context, oldWidgetIds: IntArray, newWidgetIds: IntArray) {
        safe("onRestored") {
            WidgetUpdate.updateAll(context)
            RefreshScheduler.sync(context)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_MANUAL_REFRESH) {
            safe("manualRefresh") { RefreshScheduler.triggerManualRefresh(context) }
        } else {
            safe("onReceive") { super.onReceive(context, intent) }
        }
    }

    private inline fun safe(name: String, block: () -> Unit) {
        try {
            block()
        } catch (t: Throwable) {
            Log.e(WidgetUpdate.TAG, name + " failed", t)
        }
    }

    companion object {
        const val ACTION_MANUAL_REFRESH = "com.overwater.deepseekwidget.action.MANUAL_REFRESH"
    }
}
