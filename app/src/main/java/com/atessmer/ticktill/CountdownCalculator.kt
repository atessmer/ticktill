package com.atessmer.ticktill.domain

import com.atessmer.ticktill.data.CountdownEntity
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime


data class TimeBreakdown(
    val totalDuration: Duration,
    val days: Long,
    val hours: Long,
    val minutes: Long,
    val seconds: Long
) {
    private fun zeroPad(number: Long): String = "${number.toString().padStart(2, '0')}"
    fun formatCompact(): String = "${days} Days ${zeroPad(hours)}:${zeroPad(minutes)}"
    fun formatFull(): String = "${days} Days ${zeroPad(hours)}:${zeroPad(minutes)}:${zeroPad(seconds)}"
}

data class CountdownStatus(
    val wallClockRemaining: TimeBreakdown,
    val workingRemaining: TimeBreakdown,
    val wallClockProgress: Float, // 0.0f to 1.0f
    val workingProgress: Float,   // 0.0f to 1.0f
    val isFinished: Boolean
)

object CountdownCalculator {

    fun countActiveCalendarDays(
        fromDate: LocalDate,
        toDate: LocalDate,
        entity: CountdownEntity
    ): Long {
        var activeDays = 0L
        var currentDate = fromDate.plusDays(1)
        while (!currentDate.isAfter(toDate)) {
            if (!isDateSkipped(currentDate, entity)) activeDays++
            currentDate = currentDate.plusDays(1)
        }
        return activeDays
    }

    fun calculate(entity: CountdownEntity, now: LocalDateTime = LocalDateTime.now()): CountdownStatus {
        val start = entity.startDateTime
        if (entity.countUp) {
            val elapsedWall = Duration.between(start, now).coerceAtLeast(Duration.ZERO)
            val elapsedActive = calculateActiveDuration(start, now.coerceAtLeast(start), entity)
            return CountdownStatus(
                wallClockRemaining = toBreakdown(elapsedWall),
                workingRemaining = toBreakdown(elapsedActive),
                wallClockProgress = 0f,
                workingProgress = 0f,
                isFinished = false
            )
        }
        val end = entity.endDateTime
        val effectiveNow = now.coerceIn(start, end)
        val isFinished = !now.isBefore(end)

        // 1. Wall Clock Calculations
        val totalWall = Duration.between(start, end).coerceAtLeast(Duration.ZERO)
        val remainingWall = Duration.between(effectiveNow, end).coerceAtLeast(Duration.ZERO)
        val wallProgress = if (totalWall.isZero) 1f else {
            1f - (remainingWall.toMillis().toFloat() / totalWall.toMillis().toFloat())
        }.coerceIn(0f, 1f)

        // 2. Active (Non-Skipped) Calculations
        val totalActive = calculateActiveDuration(start, end, entity)
        val remainingActive = calculateActiveDuration(effectiveNow, end, entity)
        val activeProgress = if (totalActive.isZero) 1f else {
            1f - (remainingActive.toMillis().toFloat() / totalActive.toMillis().toFloat())
        }.coerceIn(0f, 1f)

        return CountdownStatus(
            wallClockRemaining = toBreakdown(remainingWall),
            workingRemaining = toBreakdown(remainingActive),
            wallClockProgress = wallProgress,
            workingProgress = activeProgress,
            isFinished = isFinished
        )
    }

    private fun calculateActiveDuration(
        from: LocalDateTime,
        to: LocalDateTime,
        entity: CountdownEntity
    ): Duration {
        if (!from.isBefore(to)) return Duration.ZERO

        var activeSeconds = 0L
        var currentDate = from.toLocalDate()
        val endDate = to.toLocalDate()

        while (!currentDate.isAfter(endDate)) {
            if (!isDateSkipped(currentDate, entity)) {
                val dayStart = if (currentDate == from.toLocalDate()) from else currentDate.atStartOfDay()
                val dayEnd = if (currentDate == endDate) to else currentDate.plusDays(1).atStartOfDay()

                if (dayStart.isBefore(dayEnd)) {
                    activeSeconds += Duration.between(dayStart, dayEnd).seconds
                }
            }
            currentDate = currentDate.plusDays(1)
        }
        return Duration.ofSeconds(activeSeconds)
    }

    private fun isDateSkipped(date: LocalDate, entity: CountdownEntity): Boolean {
        if (date.dayOfWeek in entity.skippedDaysOfWeek) return true
        return entity.skippedDateRanges.any { range ->
            !date.isBefore(range.startDate) && !date.isAfter(range.endDate)
        }
    }

    private fun toBreakdown(duration: Duration): TimeBreakdown {
        val totalSeconds = duration.seconds.coerceAtLeast(0)
        val days = totalSeconds / 86400
        val hours = (totalSeconds % 86400) / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return TimeBreakdown(duration, days, hours, minutes, seconds)
    }
}
