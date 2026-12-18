package com.overwater.deepseekwidget

import android.app.Application

class DeepSeekApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // WorkManager initializes itself through the AndroidX startup provider;
        // widgets schedule/cancel the periodic job from the provider and settings.
    }
}
