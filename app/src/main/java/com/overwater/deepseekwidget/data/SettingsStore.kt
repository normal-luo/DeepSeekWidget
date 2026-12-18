package com.overwater.deepseekwidget.data

import android.content.Context
import com.overwater.deepseekwidget.core.Appearance
import com.overwater.deepseekwidget.core.BackgroundMode
import com.overwater.deepseekwidget.core.DEFAULT_BACKGROUND_COLOR_ARGB
import com.overwater.deepseekwidget.core.LEGACY_DEFAULT_BACKGROUND_COLOR_ARGB
import com.overwater.deepseekwidget.core.TextTone
import java.math.BigDecimal

class SettingsStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("deepseek_widget_settings", Context.MODE_PRIVATE)

    var refreshMinutes: Int
        get() = prefs.getInt(KEY_REFRESH_MINUTES, DEFAULT_REFRESH_MINUTES)
            .takeIf { it in ALLOWED_REFRESH_MINUTES } ?: DEFAULT_REFRESH_MINUTES
        set(value) {
            val safe = if (value in ALLOWED_REFRESH_MINUTES) value else DEFAULT_REFRESH_MINUTES
            prefs.edit().putInt(KEY_REFRESH_MINUTES, safe).apply()
        }

    var lowBalanceThreshold: BigDecimal
        get() = runCatching { BigDecimal(prefs.getString(KEY_LOW_THRESHOLD, null) ?: DEFAULT_LOW_BALANCE) }
            .getOrDefault(BigDecimal(DEFAULT_LOW_BALANCE))
            .max(BigDecimal.ZERO)
        set(value) {
            prefs.edit().putString(KEY_LOW_THRESHOLD, value.max(BigDecimal.ZERO).toPlainString()).apply()
        }

    var onboardingDismissed: Boolean
        get() = prefs.getBoolean(KEY_ONBOARDING_DISMISSED, false)
        set(value) {
            prefs.edit().putBoolean(KEY_ONBOARDING_DISMISSED, value).apply()
        }

    /** Timestamp when the current refresh started; 0 means idle. */
    var refreshingSince: Long
        get() = prefs.getLong(KEY_REFRESHING_SINCE, 0L)
        set(value) {
            prefs.edit().putLong(KEY_REFRESHING_SINCE, value.coerceAtLeast(0L)).apply()
        }

    var customImageVersion: Int
        get() = prefs.getInt(KEY_CUSTOM_IMAGE_VERSION, 0)
        set(value) {
            prefs.edit().putInt(KEY_CUSTOM_IMAGE_VERSION, value.coerceAtLeast(0)).apply()
        }

    fun bumpCustomImageVersion(): Int {
        val next = customImageVersion + 1
        customImageVersion = next
        return next
    }

    var appearance: Appearance
        get() {
            val mode = runCatching {
                BackgroundMode.valueOf(prefs.getString(KEY_IMAGE_MODE, BackgroundMode.MASCOT.name) ?: BackgroundMode.MASCOT.name)
            }.getOrDefault(BackgroundMode.MASCOT)
            val tone = runCatching {
                TextTone.valueOf(prefs.getString(KEY_TEXT_TONE, TextTone.AUTO.name) ?: TextTone.AUTO.name)
            }.getOrDefault(TextTone.AUTO)
            val storedColor = prefs.getInt(KEY_BG_COLOR, DEFAULT_BG_COLOR)
            val color = if (storedColor == LEGACY_DEFAULT_BACKGROUND_COLOR_ARGB) {
                // v1 shipped a green default; move those installs to the new DeepSeek-blue look.
                prefs.edit().putInt(KEY_BG_COLOR, DEFAULT_BG_COLOR).apply()
                DEFAULT_BG_COLOR
            } else {
                storedColor
            }
            return Appearance(
                bgColorArgb = color,
                bgAlpha = prefs.getInt(KEY_BG_ALPHA, 100),
                backgroundMode = mode,
                imageAlpha = prefs.getInt(KEY_IMAGE_ALPHA, 100),
                textTone = tone,
            ).safe()
        }
        set(value) {
            val safe = value.safe()
            prefs.edit()
                .putInt(KEY_BG_COLOR, safe.bgColorArgb)
                .putInt(KEY_BG_ALPHA, safe.bgAlpha)
                .putString(KEY_IMAGE_MODE, safe.backgroundMode.name)
                .putInt(KEY_IMAGE_ALPHA, safe.imageAlpha)
                .putString(KEY_TEXT_TONE, safe.textTone.name)
                .apply()
        }

    companion object {
        const val DEFAULT_REFRESH_MINUTES = 15
        const val DEFAULT_LOW_BALANCE = "10"
        val ALLOWED_REFRESH_MINUTES: Set<Int> = setOf(15, 30, 60)
        const val DEFAULT_BG_COLOR: Int = DEFAULT_BACKGROUND_COLOR_ARGB

        private const val KEY_REFRESH_MINUTES = "refresh_minutes"
        private const val KEY_LOW_THRESHOLD = "low_balance_threshold"
        private const val KEY_ONBOARDING_DISMISSED = "onboarding_dismissed"
        private const val KEY_REFRESHING_SINCE = "refreshing_since"
        private const val KEY_CUSTOM_IMAGE_VERSION = "custom_image_version"
        private const val KEY_BG_COLOR = "appearance_bg_color"
        private const val KEY_BG_ALPHA = "appearance_bg_alpha"
        private const val KEY_IMAGE_MODE = "appearance_image_mode"
        private const val KEY_IMAGE_ALPHA = "appearance_image_alpha"
        private const val KEY_TEXT_TONE = "appearance_text_tone"
    }
}
