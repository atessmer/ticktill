package com.atessmer.ticktill.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.ExperimentalGlanceApi
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import androidx.glance.state.PreferencesGlanceStateDefinition
import com.atessmer.ticktill.R
import com.atessmer.ticktill.data.AppDatabase
import com.atessmer.ticktill.domain.CountdownCalculator
import com.atessmer.ticktill.domain.CountdownStatus
import com.atessmer.ticktill.domain.TimeBreakdown
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min

private const val WIDE_MIN_WIDTH_DP = 130
private const val FULL_TIME_MIN_WIDTH_DP = 200
private const val MAX_BITMAP_DIMENSION_PX = 1024f
private val widgetRevisionKey = longPreferencesKey("widget_revision")

private fun formatWidgetTime(
    breakdown: TimeBreakdown,
    isWide: Boolean,
    isFull: Boolean,
    timeRounding: WidgetTimeRounding,
    calendarDays: Long
): String {
    val totalSeconds = breakdown.totalDuration.seconds.coerceAtLeast(0)
    fun roundedSeconds(unitSeconds: Long): Long {
        val wholeUnits = totalSeconds / unitSeconds
        val remainder = totalSeconds % unitSeconds
        val roundUp = timeRounding == WidgetTimeRounding.ROUND_UP
        return (wholeUnits + if (roundUp && remainder > 0) 1 else 0) * unitSeconds
    }

    if (!isWide) {
        val days = if (timeRounding == WidgetTimeRounding.AT_MIDNIGHT) {
            calendarDays
        } else {
            roundedSeconds(86_400) / 86_400
        }
        return "$days"
    }

    if (isFull) {
        if (timeRounding == WidgetTimeRounding.AT_MIDNIGHT) {
            val hours = (totalSeconds % 86_400) / 3_600
            val minutes = (totalSeconds % 3_600) / 60
            return "${calendarDays}d ${hours}h ${minutes}m"
        }
        val totalMinutes = roundedSeconds(60) / 60
        val days = totalMinutes / 1_440
        val hours = (totalMinutes % 1_440) / 60
        val minutes = totalMinutes % 60
        return "${days}d ${hours}h ${minutes}m"
    }

    val displayedDays = if (timeRounding == WidgetTimeRounding.AT_MIDNIGHT) {
        calendarDays
    } else {
        breakdown.days
    }
    if (displayedDays > 0) {
        if (timeRounding == WidgetTimeRounding.AT_MIDNIGHT) {
            val hours = (totalSeconds % 86_400) / 3_600
            return "${displayedDays}d ${hours}h"
        }
        val totalHours = roundedSeconds(3_600) / 3_600
        val days = totalHours / 24
        val hours = totalHours % 24
        return "${days}d ${hours}h"
    }

    val totalMinutes = roundedSeconds(60) / 60
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return "${hours}h ${minutes}m"
}

private val glanceWidget = CountdownGlanceWidget()

object CountdownWidget {
    suspend fun update(context: Context, appWidgetId: Int) {
        val manager = GlanceAppWidgetManager(context)
        val glanceId = manager.getGlanceIdBy(appWidgetId)
        updateAppWidgetState(context, glanceId) { state ->
            state[widgetRevisionKey] = (state[widgetRevisionKey] ?: 0L) + 1L
        }
        glanceWidget.update(context, glanceId)
    }

    suspend fun updateAll(context: Context) {
        val manager = GlanceAppWidgetManager(context)
        manager.getGlanceIds(CountdownGlanceWidget::class.java).forEach { glanceId ->
            updateAppWidgetState(context, glanceId) { state ->
                state[widgetRevisionKey] = (state[widgetRevisionKey] ?: 0L) + 1L
            }
            glanceWidget.update(context, glanceId)
        }
    }
}

class CountdownGlanceWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    override val stateDefinition = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val initialData = loadWidgetData(context, appWidgetId)

        provideContent {
            CountdownWidgetContent(
                appWidgetId = appWidgetId,
                initialData = initialData
            )
        }
    }
}

private data class CountdownWidgetData(
    val config: WidgetConfig?,
    val name: String?,
    val status: CountdownStatus?,
    val calendarDays: Long
)

private suspend fun loadWidgetData(context: Context, appWidgetId: Int): CountdownWidgetData {
    val config = WidgetPrefs.getConfig(context, appWidgetId)
    val entity = config?.let {
        withContext(Dispatchers.IO) {
            AppDatabase.getInstance(context).countdownDao().getCountdownById(it.countdownId)
        }
    }
    val now = LocalDateTime.now()
    return CountdownWidgetData(
        config = config,
        name = entity?.name,
        status = entity?.let { CountdownCalculator.calculate(it, now) },
        calendarDays = entity?.let {
            val from = if (it.countUp) it.startDateTime.toLocalDate() else now.toLocalDate()
            val to = if (it.countUp) now.toLocalDate() else it.endDateTime.toLocalDate()
            if (config.excludeSkippedDays) {
                CountdownCalculator.countActiveCalendarDays(from, to, it)
            } else {
                ChronoUnit.DAYS.between(from, to).coerceAtLeast(0)
            }
        } ?: 0L
    )
}

@Composable
@OptIn(ExperimentalGlanceApi::class)
private fun CountdownWidgetContent(
    appWidgetId: Int,
    initialData: CountdownWidgetData
) {
    val context = LocalContext.current
    val widgetSize = LocalSize.current
    val widgetRevision = currentState<Preferences>()[widgetRevisionKey] ?: 0L
    var widgetData by remember(appWidgetId) { mutableStateOf(initialData) }

    LaunchedEffect(widgetRevision) {
        widgetData = loadWidgetData(context, appWidgetId)
    }

    val config = widgetData.config
    val name = widgetData.name
    val status = widgetData.status
    val isWide = widgetSize.width >= WIDE_MIN_WIDTH_DP.dp
    val editIntent = remember(appWidgetId) {
        Intent(context, WidgetConfigActivity::class.java)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
    }

    val rootModifier = GlanceModifier
        .fillMaxSize()
        .clickable(actionStartActivity(editIntent))

    if (config == null || name == null || status == null) {
        Box(
            modifier = rootModifier.background(
                ColorProvider(Color(context.getColor(R.color.countdown_widget_surface)))
            ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (config == null) "Tap to configure" else "Countdown unavailable · tap to choose another",
                style = TextStyle(
                    color = ColorProvider(Color(config?.textColorArgb ?: 0xFF264653.toInt())),
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
            )
        }
        return
    }

    val breakdown = if (config.excludeSkippedDays) status.workingRemaining else status.wallClockRemaining
    val progress = if (config.excludeSkippedDays) status.workingProgress else status.wallClockProgress
    val density = context.resources.displayMetrics.density
    val rawWidthPx = widgetSize.width.value * density
    val rawHeightPx = widgetSize.height.value * density
    val bitmapScale = min(1f, MAX_BITMAP_DIMENSION_PX / max(max(rawWidthPx, rawHeightPx), 1f))
    val widthPx = (rawWidthPx * bitmapScale).toInt().coerceAtLeast(32)
    val heightPx = (rawHeightPx * bitmapScale).toInt().coerceAtLeast(32)
    val surfaceColorArgb = config.backgroundColorArgb
    val bitmap = remember(
        widthPx,
        heightPx,
        progress,
        config.colorArgb,
        config.backgroundColorArgb,
        widgetRevision
    ) {
        WidgetBorderRenderer.render(
            widthPx = widthPx,
            heightPx = heightPx,
            progress = progress,
            accentColorArgb = config.colorArgb,
            fillColorArgb = surfaceColorArgb,
            cornerRadiusPx = 24f * density * bitmapScale,
            strokeWidthPx = (4.5f * density * bitmapScale).coerceAtLeast(2f)
        )
    }

    Box(
        modifier = rootModifier,
        contentAlignment = Alignment.Center
    ) {
        Image(
            provider = ImageProvider(bitmap),
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            modifier = GlanceModifier.fillMaxSize()
        )

        if (isWide) {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = name,
                    maxLines = 1,
                    style = TextStyle(
                        color = ColorProvider(Color(config.textColorArgb)),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                )
                Text(
                    text = formatWidgetTime(
                        breakdown = breakdown,
                        isWide = isWide,
                        isFull = widgetSize.width >= FULL_TIME_MIN_WIDTH_DP.dp,
                        timeRounding = config.timeRounding,
                        calendarDays = widgetData.calendarDays
                    ),
                    maxLines = 1,
                    style = TextStyle(
                        color = ColorProvider(Color(config.colorArgb)),
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                )
            }
        } else {
            Text(
                text = formatWidgetTime(
                    breakdown = breakdown,
                    isWide = false,
                    isFull = false,
                    timeRounding = config.timeRounding,
                    calendarDays = widgetData.calendarDays
                ),
                maxLines = 1,
                style = TextStyle(
                    color = ColorProvider(Color(config.colorArgb)),
                    fontSize = 36.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            )
        }
    }
}

abstract class CountdownWidgetReceiverBase : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = glanceWidget

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        appWidgetIds.forEach { WidgetPrefs.deleteConfig(context, it) }
    }
}

class CountdownWidgetReceiver : CountdownWidgetReceiverBase()

class CountdownWidget2Receiver : CountdownWidgetReceiverBase()

class CountdownWidget3Receiver : CountdownWidgetReceiverBase()
