package com.example.countdown.widget

import android.content.Context
import android.graphics.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.*
import androidx.glance.appwidget.*
import androidx.glance.layout.*
import androidx.glance.text.*
import androidx.glance.unit.ColorProvider
import com.example.countdown.data.AppDatabase
import com.example.countdown.domain.CountdownCalculator
import com.example.countdown.domain.CountdownStatus

class CountdownWidget : GlanceAppWidget() {

    companion object {
        private val COMPACT_1X1 = DpSize(50.dp, 50.dp)
        private val WIDE_1X2_PLUS = DpSize(130.dp, 50.dp)
    }

    override val sizeMode = SizeMode.Responsive(
        setOf(COMPACT_1X1, WIDE_1X2_PLUS)
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val config = WidgetPrefs.getConfig(context, appWidgetId)
        val entity = config?.let {
            AppDatabase.getInstance(context).countdownDao().getCountdownById(it.countdownId)
        }
        val status = entity?.let { CountdownCalculator.calculate(it) }

        provideContent {
            val size = LocalSize.current
            if (config == null || entity == null || status == null) {
                Box(
                    modifier = GlanceModifier.fillMaxSize().background(Color.DarkGray),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Tap to configure", style = TextStyle(color = ColorProvider(Color.White)))
                }
            } else {
                WidgetContent(
                    name = entity.name,
                    status = status,
                    config = config,
                    isWide = size.width >= WIDE_1X2_PLUS.width
                )
            }
        }
    }

    @Composable
    private fun WidgetContent(
        name: String,
        status: CountdownStatus,
        config: WidgetConfig,
        isWide: Boolean
    ) {
        val breakdown = if (config.excludeSkippedDays) status.workingRemaining else status.wallClockRemaining
        val progress = if (config.excludeSkippedDays) status.workingProgress else status.wallClockProgress
        val accentColor = Color(config.colorArgb)

        val ringBitmap = renderProgressRingBitmap(
            daysText = breakdown.days.toString(),
            progress = progress,
            accentColorArgb = config.colorArgb
        )

        Row(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(Color(0xFF1C1B1F))
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalAlignment = if (isWide) Alignment.Start else Alignment.CenterHorizontally
        ) {
            // Progress Circle (Left in 1x2+, Centered in 1x1)
            Image(
                provider = ImageProvider(ringBitmap),
                contentDescription = "${breakdown.days} days remaining",
                modifier = GlanceModifier.size(if (isWide) 64.dp else 72.dp)
            )

            // Right side details shown only when resized to 1x2 or larger
            if (isWide) {
                Spacer(modifier = GlanceModifier.width(12.dp))
                Column(
                    modifier = GlanceModifier.defaultWeight(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = name,
                        maxLines = 1,
                        style = TextStyle(
                            color = ColorProvider(Color.White),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = "${breakdown.days}d ${breakdown.hours}h ${breakdown.minutes}m",
                        maxLines = 1,
                        style = TextStyle(
                            color = ColorProvider(accentColor),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = if (config.excludeSkippedDays) "Active time" else "Wall clock",
                        maxLines = 1,
                        style = TextStyle(
                            color = ColorProvider(Color.LightGray),
                            fontSize = 11.sp
                        )
                    )
                }
            }
        }
    }

    private fun renderProgressRingBitmap(
        daysText: String,
        progress: Float,
        accentColorArgb: Int
    ): Bitmap {
        val sizePx = 240
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val center = sizePx / 2f

        // 1. Background Track Circle (Thin, low alpha)
        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 10f
            color = accentColorArgb
            alpha = 70
        }
        val radius = center - 24f
        canvas.drawCircle(center, center, radius, trackPaint)

        // 2. Progress Arc (Bolder stroke corresponding to % complete)
        val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 24f // Bolder stroke for completed %
            strokeCap = Paint.Cap.ROUND
            color = accentColorArgb
            alpha = 255
        }
        val rect = RectF(center - radius, center - radius, center + radius, center + radius)
        canvas.drawArc(rect, -90f, 360f * progress.coerceIn(0f, 1f), false, progressPaint)

        // 3. Days Remaining Number in Middle
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textAlign = Paint.Align.CENTER
            textSize = if (daysText.length > 3) 56f else 72f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val textY = center - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(daysText, center, textY, textPaint)

        return bitmap
    }
}

class CountdownWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CountdownWidget()

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        appWidgetIds.forEach { WidgetPrefs.deleteConfig(context, it) }
    }
}
