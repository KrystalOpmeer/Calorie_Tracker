package com.ecity.calorietracker.data.export

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.ecity.calorietracker.data.repository.LogRepository
import com.ecity.calorietracker.di.IoDispatcher
import com.ecity.calorietracker.domain.export.ExportRow
import com.ecity.calorietracker.domain.export.LogCsvWriter
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

/** Writes the whole log to a CSV file in the cache and returns a shareable content URI. */
class LogExporter @Inject constructor(
    @ApplicationContext private val context: Context,
    private val logRepository: LogRepository,
    private val clock: Clock,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {
    /** Returns null when there is nothing logged yet. */
    suspend fun export(): Uri? {
        val rows = logRepository.allEntries().map {
            ExportRow(it.date, it.meal, it.foodId, it.foodName, it.servings, it.kcal)
        }
        if (rows.isEmpty()) return null
        val csv = LogCsvWriter.write(rows)
        val file = withContext(ioDispatcher) {
            val dir = File(context.cacheDir, EXPORT_DIR).apply { mkdirs() }
            // Only the latest export is kept.
            dir.listFiles()?.forEach { it.delete() }
            File(dir, "calorie-log-${LocalDate.now(clock)}.csv").apply { writeText(csv, Charsets.UTF_8) }
        }
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    companion object {
        const val EXPORT_DIR = "exports"
    }
}
