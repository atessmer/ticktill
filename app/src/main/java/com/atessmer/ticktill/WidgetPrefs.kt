package com.atessmer.ticktill.widget

import android.content.Context
import com.atessmer.ticktill.R

enum class WidgetTimeRounding {
    ROUND_DOWN,
    ROUND_UP,
    AT_MIDNIGHT
}

data class WidgetConfig(
    val countdownId: Long,
    val excludeSkippedDays: Boolean,
    val timeRounding: WidgetTimeRounding,
    val colorArgb: Int,
    val backgroundColorArgb: Int,
    val textColorArgb: Int
)

object WidgetPrefs {
    private const val PREFS_NAME = "countdown_widget_prefs"

    fun saveConfig(context: Context, appWidgetId: Int, config: WidgetConfig) {
        check(context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putLong("id_$appWidgetId", config.countdownId)
            .putBoolean("skip_$appWidgetId", config.excludeSkippedDays)
            .putString("time_rounding_$appWidgetId", config.timeRounding.name)
            .putInt("color_$appWidgetId", config.colorArgb)
            .putInt("background_color_$appWidgetId", config.backgroundColorArgb)
            .putInt("text_color_$appWidgetId", config.textColorArgb)
            .commit()) { "Could not save widget configuration for widget $appWidgetId" }
    }

    fun getConfig(context: Context, appWidgetId: Int): WidgetConfig? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val id = prefs.getLong("id_$appWidgetId", -1L)
        if (id == -1L) return null
        return WidgetConfig(
            countdownId = id,
            excludeSkippedDays = prefs.getBoolean("skip_$appWidgetId", true),
            timeRounding = prefs.getString("time_rounding_$appWidgetId", null)
                ?.let { runCatching { WidgetTimeRounding.valueOf(it) }.getOrNull() }
                ?: if (prefs.getBoolean("round_up_$appWidgetId", false)) {
                    WidgetTimeRounding.ROUND_UP
                } else {
                    WidgetTimeRounding.ROUND_DOWN
                },
            colorArgb = prefs.getInt("color_$appWidgetId", 0xFF264653.toInt()),
            backgroundColorArgb = prefs.getInt(
                "background_color_$appWidgetId",
                (context.getColor(R.color.countdown_surface) and 0x00FFFFFF) or (0x80 shl 24)
            ),
            textColorArgb = prefs.getInt("text_color_$appWidgetId", 0xFF264653.toInt())
        )
    }

    fun deleteConfig(context: Context, appWidgetId: Int) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .remove("id_$appWidgetId")
            .remove("skip_$appWidgetId")
            .remove("round_up_$appWidgetId")
            .remove("time_rounding_$appWidgetId")
            .remove("color_$appWidgetId")
            .remove("background_color_$appWidgetId")
            .remove("text_color_$appWidgetId")
            .apply()
    }
}
