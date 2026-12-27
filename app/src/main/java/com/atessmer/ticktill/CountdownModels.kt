package com.atessmer.ticktill.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

private val dateFormat = DateTimeFormatter.ofPattern("MM/dd/yyyy")
private val dateTimeFormat = DateTimeFormatter.ofPattern("MM/dd/yyyy h:mm a")

@Serializable
data class SkipDateRange(
    val id: String = java.util.UUID.randomUUID().toString(),
    val name: String,
    val startDateIso: String, // YYYY-MM-DD
    val endDateIso: String    // YYYY-MM-DD (Inclusive)
) {
    val startDate: LocalDate get() = LocalDate.parse(startDateIso)
    val endDate: LocalDate get() = LocalDate.parse(endDateIso)
}

@Entity(tableName = "countdowns")
data class CountdownEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val startDateTime: LocalDateTime,
    val endDateTime: LocalDateTime,
    val skippedDaysOfWeek: Set<DayOfWeek> = emptySet(),
    val skippedDateRanges: List<SkipDateRange> = emptyList(),
    val countUp: Boolean = false
) {
    fun formatStartDate(): String = startDateTime.toLocalDate().format(dateFormat)
    fun formatStartDateTime(): String = startDateTime.format(dateTimeFormat)
    fun formatEndDate(): String = endDateTime.toLocalDate().format(dateFormat)
}

class Converters {
    private val json = Json { ignoreUnknownKeys = true }

    @TypeConverter
    fun fromLocalDateTime(value: LocalDateTime?): String? = value?.toString()

    @TypeConverter
    fun toLocalDateTime(value: String?): LocalDateTime? = value?.let { LocalDateTime.parse(it) }

    @TypeConverter
    fun fromDayOfWeekSet(set: Set<DayOfWeek>): String =
        json.encodeToString(set.map { it.name })

    @TypeConverter
    fun toDayOfWeekSet(value: String): Set<DayOfWeek> =
        json.decodeFromString<List<String>>(value).map { DayOfWeek.valueOf(it) }.toSet()

    @TypeConverter
    fun fromSkipRangeList(list: List<SkipDateRange>): String = json.encodeToString(list)

    @TypeConverter
    fun toSkipRangeList(value: String): List<SkipDateRange> = json.decodeFromString(value)
}
