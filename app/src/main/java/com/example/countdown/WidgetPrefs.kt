package com.example.countdown.widget

import android.content.Context

data class WidgetConfig(
    val countdownId: Long,
    val excludeSkippedDays: Boolean,
    val colorArgb: Int
)

object WidgetPrefs {
    private const val PREFS_NAME = "countdown_widget_prefs"

    fun saveConfig(context: Context, appWidgetId: Int, config: WidgetConfig) {
        check(context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putLong("id_$appWidgetId", config.countdownId)
            .putBoolean("skip_$appWidgetId", config.excludeSkippedDays)
            .putInt("color_$appWidgetId", config.colorArgb)
            .commit()) { "Could not save widget configuration for widget $appWidgetId" }
    }

    fun getConfig(context: Context, appWidgetId: Int): WidgetConfig? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val id = prefs.getLong("id_$appWidgetId", -1L)
        if (id == -1L) return null
        return WidgetConfig(
            countdownId = id,
            excludeSkippedDays = prefs.getBoolean("skip_$appWidgetId", true),
            colorArgb = prefs.getInt("color_$appWidgetId", 0xFF6750A4.toInt())
        )
    }

    fun deleteConfig(context: Context, appWidgetId: Int) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .remove("id_$appWidgetId")
            .remove("skip_$appWidgetId")
            .remove("color_$appWidgetId")
            .apply()
    }
}
