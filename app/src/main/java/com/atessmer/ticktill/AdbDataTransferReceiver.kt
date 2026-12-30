package com.atessmer.ticktill

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.room.withTransaction
import com.atessmer.ticktill.data.AppDatabase
import com.atessmer.ticktill.data.CountdownEntity
import com.atessmer.ticktill.data.SkipDateRange
import com.atessmer.ticktill.widget.CountdownWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime

/** Explicit ADB-only data transfer endpoint, protected by android.permission.DUMP. */
class AdbDataTransferReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            val result = try {
                when (intent.action) {
                    ACTION_EXPORT -> exportCountdowns(appContext)
                    ACTION_IMPORT -> importCountdowns(appContext)
                    else -> error("unknown action")
                }
            } catch (e: Exception) {
                Log.e(TAG, "ADB transfer failed", e)
                "ERROR: ${e.message ?: e.javaClass.simpleName}"
            }

            pendingResult.setResultCode(
                if (result.startsWith("OK:")) Activity.RESULT_OK else Activity.RESULT_CANCELED
            )
            pendingResult.setResultData(result)
            pendingResult.finish()
        }
    }

    private suspend fun exportCountdowns(context: Context): String {
        val entities = AppDatabase.getInstance(context).countdownDao().getAllCountdownsSnapshot()
        val document = TransferDocument(
            countdowns = entities.map { entity ->
                TransferCountdown(
                    id = entity.id,
                    name = entity.name,
                    startDateTime = entity.startDateTime.toString(),
                    endDateTime = entity.endDateTime.toString(),
                    skippedDaysOfWeek = entity.skippedDaysOfWeek.map { it.name }.sorted(),
                    skippedDateRanges = entity.skippedDateRanges,
                    countUp = entity.countUp
                )
            }
        )
        val destination = transferFile(context)
        val temporary = File(destination.parentFile, "${destination.name}.tmp")
        temporary.writeText(json.encodeToString(document), Charsets.UTF_8)
        check(temporary.renameTo(destination)) { "could not finalize export file" }
        return "OK: exported ${entities.size} countdown(s)"
    }

    private suspend fun importCountdowns(context: Context): String {
        val source = transferFile(context)
        check(source.isFile) { "import file not found at ${source.absolutePath}" }
        check(source.length() <= MAX_IMPORT_BYTES) { "import file exceeds $MAX_IMPORT_BYTES bytes" }

        val document = json.decodeFromString<TransferDocument>(source.readText(Charsets.UTF_8))
        check(document.formatVersion == FORMAT_VERSION) {
            "unsupported formatVersion ${document.formatVersion}"
        }
        check(document.countdowns.size <= MAX_COUNTDOWNS) {
            "import contains more than $MAX_COUNTDOWNS countdowns"
        }
        val ids = document.countdowns.map { it.id }
        check(ids.all { it > 0 } && ids.distinct().size == ids.size) {
            "countdown IDs must be positive and unique"
        }

        val entities = document.countdowns.map { item ->
            val skippedDays = item.skippedDaysOfWeek.map { dayName ->
                DayOfWeek.valueOf(dayName)
            }
            check(skippedDays.distinct().size == skippedDays.size) {
                "duplicate skipped day for countdown ${item.id}"
            }
            item.skippedDateRanges.forEach { range ->
                check(!range.startDate.isAfter(range.endDate)) {
                    "invalid date range for countdown ${item.id}"
                }
            }
            CountdownEntity(
                id = item.id,
                name = item.name,
                startDateTime = LocalDateTime.parse(item.startDateTime),
                endDateTime = LocalDateTime.parse(item.endDateTime),
                skippedDaysOfWeek = skippedDays.toSet(),
                skippedDateRanges = item.skippedDateRanges,
                countUp = item.countUp
            )
        }

        val database = AppDatabase.getInstance(context)
        val dao = database.countdownDao()
        database.withTransaction {
            check(dao.getAllCountdownsSnapshot().isEmpty()) {
                "database is not empty; refusing to overwrite existing countdowns"
            }
            dao.insertAll(entities)
        }
        CountdownWidget.updateAll(context)
        return "OK: imported ${entities.size} countdown(s)"
    }

    private fun transferFile(context: Context): File {
        val directory = context.getExternalFilesDir(TRANSFER_DIRECTORY)
            ?: error("external app storage is unavailable")
        check(directory.exists() || directory.mkdirs()) { "could not create transfer directory" }
        return File(directory, TRANSFER_FILENAME)
    }

    @Serializable
    private data class TransferDocument(
        val formatVersion: Int = FORMAT_VERSION,
        val countdowns: List<TransferCountdown>
    )

    @Serializable
    private data class TransferCountdown(
        val id: Long,
        val name: String,
        val startDateTime: String,
        val endDateTime: String,
        val skippedDaysOfWeek: List<String>,
        val skippedDateRanges: List<SkipDateRange>,
        val countUp: Boolean
    )

    companion object {
        const val ACTION_EXPORT = "com.atessmer.ticktill.action.ADB_EXPORT"
        const val ACTION_IMPORT = "com.atessmer.ticktill.action.ADB_IMPORT"

        const val TRANSFER_DIRECTORY = "adb-transfer"
        const val TRANSFER_FILENAME = "countdowns.json"

        private const val TAG = "TickTillAdbTransfer"
        private const val FORMAT_VERSION = 1
        private const val MAX_COUNTDOWNS = 10_000
        private const val MAX_IMPORT_BYTES = 5L * 1024 * 1024
        private val json = Json { prettyPrint = true }
    }
}
