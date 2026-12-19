package com.overwater.deepseekwidget.data

import android.content.Context
import com.overwater.deepseekwidget.core.Appearance
import com.overwater.deepseekwidget.core.BackgroundMode
import com.overwater.deepseekwidget.core.DEFAULT_BACKGROUND_COLOR_ARGB
import com.overwater.deepseekwidget.core.DEFAULT_TEXT_COLOR_ARGB
import com.overwater.deepseekwidget.core.HeatmapStyle
import com.overwater.deepseekwidget.core.HomeCardStyle
import com.overwater.deepseekwidget.core.LEGACY_DEFAULT_BACKGROUND_COLOR_ARGB
import com.overwater.deepseekwidget.core.SectionStyle
import com.overwater.deepseekwidget.core.TextBoxStyle
import com.overwater.deepseekwidget.core.TextTone
import com.overwater.deepseekwidget.core.WidgetContent
import com.overwater.deepseekwidget.core.WidgetSection
import com.overwater.deepseekwidget.core.decodeSectionStyles
import com.overwater.deepseekwidget.core.encodeSectionStyles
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

    var homeImageVersion: Int
        get() = prefs.getInt(KEY_HOME_IMAGE_VERSION, 0)
        set(value) {
            prefs.edit().putInt(KEY_HOME_IMAGE_VERSION, value.coerceAtLeast(0)).apply()
        }

    fun bumpHomeImageVersion(): Int {
        val next = homeImageVersion + 1
        homeImageVersion = next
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
            val content = runCatching {
                WidgetContent.valueOf(
                    prefs.getString(KEY_CONTENT, WidgetContent.STANDARD.name) ?: WidgetContent.STANDARD.name
                )
            }.getOrDefault(WidgetContent.STANDARD)
            val heatmapStyle = runCatching {
                HeatmapStyle.valueOf(
                    prefs.getString(KEY_HEATMAP_STYLE, HeatmapStyle.DEEPSEEK_BLUE.name)
                        ?: HeatmapStyle.DEEPSEEK_BLUE.name
                )
            }.getOrDefault(HeatmapStyle.DEEPSEEK_BLUE)

            var sections = decodeSectionStyles(prefs.getString(KEY_SECTIONS, null))
            if (prefs.getInt(KEY_APPEARANCE_SCHEMA, 1) < 2) {
                // v1.3 had one global "text background box" switch. Carry it over
                // to the new per-section switches the first time we read.
                if (prefs.getBoolean(KEY_TEXT_BOX_ENABLED_LEGACY, false)) {
                    val migrated = sections.toMutableMap()
                    listOf(
                        WidgetSection.HEADER, WidgetSection.BALANCE, WidgetSection.TODAY,
                        WidgetSection.MONTH, WidgetSection.UPDATED,
                    ).forEach { section ->
                        migrated[section] = (migrated[section] ?: SectionStyle()).copy(boxEnabled = true)
                    }
                    sections = migrated
                }
                prefs.edit()
                    .putString(KEY_SECTIONS, encodeSectionStyles(sections))
                    .putInt(KEY_APPEARANCE_SCHEMA, 2)
                    .apply()
            }

            return Appearance(
                bgColorArgb = color,
                bgAlpha = prefs.getInt(KEY_BG_ALPHA, 100),
                backgroundMode = mode,
                imageAlpha = prefs.getInt(KEY_IMAGE_ALPHA, 100),
                textTone = tone,
                textColorArgb = prefs.getInt(KEY_TEXT_COLOR, DEFAULT_TEXT_COLOR_ARGB),
                textBox = TextBoxStyle(
                    colorArgb = prefs.getInt(KEY_TEXT_BOX_COLOR, TextBoxStyle().colorArgb),
                    alpha = prefs.getInt(KEY_TEXT_BOX_ALPHA, TextBoxStyle().alpha),
                ),
                content = content,
                sections = sections,
                imageScalePercent = prefs.getInt(KEY_IMAGE_SCALE, 100),
                imageOffsetXPercent = prefs.getInt(KEY_IMAGE_OFFSET_X, 0),
                imageOffsetYPercent = prefs.getInt(KEY_IMAGE_OFFSET_Y, 0),
                heatmapStyle = heatmapStyle,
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
                .putInt(KEY_TEXT_COLOR, safe.textColorArgb)
                .putInt(KEY_TEXT_BOX_COLOR, safe.textBox.colorArgb)
                .putInt(KEY_TEXT_BOX_ALPHA, safe.textBox.alpha)
                .putString(KEY_CONTENT, safe.content.name)
                .putString(KEY_SECTIONS, encodeSectionStyles(safe.sections))
                .putInt(KEY_IMAGE_SCALE, safe.imageScalePercent)
                .putInt(KEY_IMAGE_OFFSET_X, safe.imageOffsetXPercent)
                .putInt(KEY_IMAGE_OFFSET_Y, safe.imageOffsetYPercent)
                .putString(KEY_HEATMAP_STYLE, safe.heatmapStyle.name)
                .putInt(KEY_APPEARANCE_SCHEMA, 2)
                .apply()
        }

    var homeCardStyle: HomeCardStyle
        get() = HomeCardStyle(
            bgColorArgb = prefs.getInt(KEY_HOME_BG_COLOR, DEFAULT_BACKGROUND_COLOR_ARGB),
            imageEnabled = prefs.getBoolean(KEY_HOME_IMAGE_ENABLED, false),
            imageAlpha = prefs.getInt(KEY_HOME_IMAGE_ALPHA, 100),
            imageScalePercent = prefs.getInt(KEY_HOME_IMAGE_SCALE, 100),
            imageOffsetXPercent = prefs.getInt(KEY_HOME_IMAGE_OFFSET_X, 0),
            imageOffsetYPercent = prefs.getInt(KEY_HOME_IMAGE_OFFSET_Y, 0),
        ).safe()
        set(value) {
            val safe = value.safe()
            prefs.edit()
                .putInt(KEY_HOME_BG_COLOR, safe.bgColorArgb)
                .putBoolean(KEY_HOME_IMAGE_ENABLED, safe.imageEnabled)
                .putInt(KEY_HOME_IMAGE_ALPHA, safe.imageAlpha)
                .putInt(KEY_HOME_IMAGE_SCALE, safe.imageScalePercent)
                .putInt(KEY_HOME_IMAGE_OFFSET_X, safe.imageOffsetXPercent)
                .putInt(KEY_HOME_IMAGE_OFFSET_Y, safe.imageOffsetYPercent)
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
        private const val KEY_HOME_IMAGE_VERSION = "home_image_version"
        private const val KEY_BG_COLOR = "appearance_bg_color"
        private const val KEY_BG_ALPHA = "appearance_bg_alpha"
        private const val KEY_IMAGE_MODE = "appearance_image_mode"
        private const val KEY_IMAGE_ALPHA = "appearance_image_alpha"
        private const val KEY_IMAGE_SCALE = "appearance_image_scale"
        private const val KEY_IMAGE_OFFSET_X = "appearance_image_offset_x"
        private const val KEY_IMAGE_OFFSET_Y = "appearance_image_offset_y"
        private const val KEY_TEXT_TONE = "appearance_text_tone"
        private const val KEY_TEXT_COLOR = "appearance_text_color"
        private const val KEY_TEXT_BOX_ENABLED_LEGACY = "appearance_text_box_enabled"
        private const val KEY_TEXT_BOX_COLOR = "appearance_text_box_color"
        private const val KEY_TEXT_BOX_ALPHA = "appearance_text_box_alpha"
        private const val KEY_CONTENT = "appearance_content"
        private const val KEY_SECTIONS = "appearance_sections"
        private const val KEY_HEATMAP_STYLE = "appearance_heatmap_style"
        private const val KEY_APPEARANCE_SCHEMA = "appearance_schema_version"
        private const val KEY_HOME_BG_COLOR = "home_bg_color"
        private const val KEY_HOME_IMAGE_ENABLED = "home_image_enabled"
        private const val KEY_HOME_IMAGE_ALPHA = "home_image_alpha"
        private const val KEY_HOME_IMAGE_SCALE = "home_image_scale"
        private const val KEY_HOME_IMAGE_OFFSET_X = "home_image_offset_x"
        private const val KEY_HOME_IMAGE_OFFSET_Y = "home_image_offset_y"
    }
}
