package com.overwater.deepseekwidget.data

import android.content.Context
import com.overwater.deepseekwidget.core.WidgetSnapshot

/** Stores only the non-sensitive [WidgetSnapshot] JSON. */
class SnapshotStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("deepseek_widget_snapshot", Context.MODE_PRIVATE)

    fun load(): WidgetSnapshot = WidgetSnapshot.fromJson(prefs.getString(KEY, null))

    fun save(snapshot: WidgetSnapshot) {
        prefs.edit().putString(KEY, snapshot.toJson()).apply()
    }

    fun clear() {
        prefs.edit().remove(KEY).apply()
    }

    private companion object {
        const val KEY = "snapshot"
    }
}
