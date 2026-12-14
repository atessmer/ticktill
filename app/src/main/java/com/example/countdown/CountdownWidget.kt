package com.example.countdown.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View
import android.widget.RemoteViews
import com.example.countdown.R
import com.example.countdown.data.AppDatabase
import com.example.countdown.domain.CountdownCalculator
import com.example.countdown.domain.CountdownStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object CountdownWidget {
    private const val WIDE_MIN_WIDTH_DP = 130

    suspend fun update(context: Context, appWidgetId: Int) = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val config = WidgetPrefs.getConfig(appContext, appWidgetId)
        val entity = config?.let {
            AppDatabase.getInstance(appContext).countdownDao().getCountdownById(it.countdownId)
        }
        val status = entity?.let { CountdownCalculator.calculate(it) }
        val manager = AppWidgetManager.getInstance(appContext)
        val options = manager.getAppWidgetOptions(appWidgetId)
        val isWide = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) >= WIDE_MIN_WIDTH_DP
        val layoutId = if (isWide) R.layout.countdown_widget_wide else R.layout.countdown_widget_compact
        val views = RemoteViews(appContext.packageName, layoutId)

        val editIntent = Intent(appContext, WidgetConfigActivity::class.java)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        val editPendingIntent = PendingIntent.getActivity(
            appContext,
            appWidgetId,
            editIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_root, editPendingIntent)

        if (config == null || entity == null || status == null) {
            views.setViewVisibility(R.id.widget_countdown_content, View.GONE)
            views.setViewVisibility(R.id.widget_placeholder, View.VISIBLE)
            views.setTextViewText(
                R.id.widget_placeholder,
                if (config == null) "Tap to configure" else "Countdown unavailable · tap to choose another"
            )
        } else {
            bindCountdown(views, config, entity.name, status, isWide)
        }

        withContext(Dispatchers.Main.immediate) {
            manager.updateAppWidget(appWidgetId, views)
        }
    }

    suspend fun updateAll(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val component = ComponentName(context, CountdownWidgetReceiver::class.java)
        manager.getAppWidgetIds(component).forEach { update(context, it) }
    }

    private fun bindCountdown(
        views: RemoteViews,
        config: WidgetConfig,
        name: String,
        status: CountdownStatus,
        isWide: Boolean
    ) {
        val breakdown = if (config.excludeSkippedDays) status.workingRemaining else status.wallClockRemaining
        val progress = if (config.excludeSkippedDays) status.workingProgress else status.wallClockProgress
        val bitmap = renderProgressBitmap(breakdown.days.toString(), progress, config.colorArgb, status.isFinished)

        views.setViewVisibility(R.id.widget_countdown_content, View.VISIBLE)
        views.setViewVisibility(R.id.widget_placeholder, View.GONE)
        views.setImageViewBitmap(R.id.widget_progress, bitmap)
        views.setContentDescription(R.id.widget_progress, "${breakdown.days} days remaining")

        if (isWide) {
            views.setTextViewText(R.id.widget_name, name)
            views.setTextViewText(
                R.id.widget_remaining,
                "${breakdown.days}d ${breakdown.hours}h ${breakdown.minutes}m"
            )
            views.setTextViewText(
                R.id.widget_mode,
                if (config.excludeSkippedDays) "Active time" else "Wall clock"
            )
            views.setTextColor(R.id.widget_remaining, config.colorArgb)
        }
    }

    private fun renderProgressBitmap(
        daysText: String,
        progress: Float,
        accentColorArgb: Int,
        isFinished: Boolean
    ): Bitmap {
        val sizePx = 240
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val center = sizePx / 2f

        if (isFinished) {
            val finishedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = accentColorArgb
            }
            canvas.drawCircle(center, center, center - 4f, finishedPaint)

            val checkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.WHITE
                style = Paint.Style.STROKE
                strokeWidth = 28f
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            val check = Path().apply {
                moveTo(center * 0.58f, center * 1.00f)
                lineTo(center * 0.88f, center * 1.30f)
                lineTo(center * 1.48f, center * 0.70f)
            }
            canvas.drawPath(check, checkPaint)
            return bitmap
        }

        val radius = center - 24f
        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 10f
            color = accentColorArgb
            alpha = 70
        }
        canvas.drawCircle(center, center, radius, trackPaint)

        val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 24f
            strokeCap = Paint.Cap.ROUND
            color = accentColorArgb
        }
        canvas.drawArc(
            RectF(center - radius, center - radius, center + radius, center + radius),
            -90f,
            360f * progress.coerceIn(0f, 1f),
            false,
            progressPaint
        )

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.rgb(38, 70, 83)
            textAlign = Paint.Align.CENTER
            textSize = if (daysText.length > 3) 56f else 72f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val textY = center - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(daysText, center, textY, textPaint)
        return bitmap
    }
}

class CountdownWidgetReceiver : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        updateWidgets(context, appWidgetIds)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        manager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: android.os.Bundle
    ) {
        updateWidgets(context, intArrayOf(appWidgetId))
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        appWidgetIds.forEach { WidgetPrefs.deleteConfig(context, it) }
    }

    private fun updateWidgets(context: Context, appWidgetIds: IntArray) {
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                appWidgetIds.forEach { CountdownWidget.update(context, it) }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
