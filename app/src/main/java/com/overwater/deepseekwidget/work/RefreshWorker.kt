package com.overwater.deepseekwidget.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.overwater.deepseekwidget.data.RefreshRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Periodic or one-off refresh. No secrets are passed through inputData. */
class RefreshWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            RefreshRepository.get(applicationContext).refreshBlocking()
        } catch (_: Exception) {
            // refreshBlocking already records errors; never spin retries on the user's battery.
        }
        Result.success()
    }
}
