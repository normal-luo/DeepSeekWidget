package com.overwater.deepseekwidget.data

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.overwater.deepseekwidget.widget.DeepSeekWidgetProvider
import com.overwater.deepseekwidget.widget.WidgetUpdate
import com.overwater.deepseekwidget.work.RefreshWorker
import java.util.concurrent.TimeUnit

object RefreshScheduler {
    const val PERIODIC_WORK_NAME = "deepseek_widget_periodic"
    const val MANUAL_WORK_NAME = "deepseek_widget_manual"
    const val TAG = "deepseek_widget"
    private const val BACKOFF_SECONDS = 60L

    fun hasWidgets(context: Context): Boolean {
        val manager = AppWidgetManager.getInstance(context.applicationContext)
        val component = ComponentName(context.applicationContext, DeepSeekWidgetProvider::class.java)
        return manager.getAppWidgetIds(component).isNotEmpty()
    }

    fun canSchedule(context: Context): Boolean {
        val app = context.applicationContext
        return CredentialStore(app).hasAny() && hasWidgets(app)
    }

    /** Keeps the periodic job in sync with credentials, widget presence and refresh interval. */
    fun sync(context: Context) {
        val app = context.applicationContext
        if (canSchedule(app)) enqueuePeriodic(app) else cancelPeriodic(app)
    }

    fun enqueuePeriodic(context: Context) {
        val app = context.applicationContext
        val minutes = SettingsStore(app).refreshMinutes.toLong()
        val request = PeriodicWorkRequestBuilder<RefreshWorker>(minutes, TimeUnit.MINUTES)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .setBackoffCriteria(BackoffPolicy.LINEAR, BACKOFF_SECONDS, TimeUnit.SECONDS)
            .addTag(TAG)
            .build()
        WorkManager.getInstance(app).enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }

    fun cancelPeriodic(context: Context) {
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(PERIODIC_WORK_NAME)
    }

    fun cancelAll(context: Context) {
        val manager = WorkManager.getInstance(context.applicationContext)
        manager.cancelUniqueWork(PERIODIC_WORK_NAME)
        manager.cancelUniqueWork(MANUAL_WORK_NAME)
    }

    fun enqueueManualRefresh(context: Context) {
        val request = OneTimeWorkRequestBuilder<RefreshWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .addTag(TAG)
            .build()
        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            MANUAL_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    /**
     * Shows "正在刷新…" on widgets right away, then enqueues the one-off job.
     * Returns false without credentials (nothing to refresh).
     */
    fun triggerManualRefresh(context: Context): Boolean {
        val app = context.applicationContext
        if (!CredentialStore(app).hasAny()) return false
        SettingsStore(app).refreshingSince = System.currentTimeMillis()
        runCatching { WidgetUpdate.updateAll(app) }
            .onFailure { Log.e(WidgetUpdate.TAG, "Immediate widget refresh failed", it) }
        runCatching { enqueueManualRefresh(app) }
            .onFailure { Log.e(WidgetUpdate.TAG, "Failed to enqueue manual refresh", it) }
        return true
    }
}
