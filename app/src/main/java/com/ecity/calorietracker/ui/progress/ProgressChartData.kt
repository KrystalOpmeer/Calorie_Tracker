package com.ecity.calorietracker.ui.progress

import com.ecity.calorietracker.domain.progress.ProgressSummary
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor

/** Exactly what the intake bar chart draws: one bar per day plus the target line. */
data class IntakeChartData(
    val values: List<Int>,
    val labels: List<String>,
    val targetKcal: Int,
    /** Top of the y-axis: 15% headroom above the larger of the target and the biggest day. */
    val maxY: Double,
    /** Show every n-th x-axis label. */
    val labelSpacing: Int,
)

/** Exactly what the weight line chart draws. x is days since the first day of the range. */
data class WeightChartData(
    val x: List<Long>,
    val y: List<Double>,
    val labels: List<String>,
    val maxX: Double,
    val minY: Double,
    val maxY: Double,
    val labelSpacing: Int,
)

/** Maps a [ProgressSummary] to chart series. Kept out of the composable so it can be unit-tested. */
object ProgressChartData {

    fun labels(summary: ProgressSummary, range: ProgressRange, locale: Locale = Locale.getDefault()): List<String> {
        val dayFormat = DateTimeFormatter.ofPattern("d MMM", locale)
        return summary.days.map { day ->
            if (range == ProgressRange.WEEK) day.date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)
            else day.date.format(dayFormat)
        }
    }

    private fun spacing(range: ProgressRange) = if (range == ProgressRange.WEEK) 1 else 7

    fun intake(summary: ProgressSummary, range: ProgressRange, locale: Locale = Locale.getDefault()): IntakeChartData {
        val values = summary.days.map { it.kcal }
        val top = maxOf(values.maxOrNull() ?: 0, summary.targetKcal)
        return IntakeChartData(values, labels(summary, range, locale), summary.targetKcal, top * 1.15, spacing(range))
    }

    /** Null when there are fewer than two weights (no trend to draw). */
    fun weight(summary: ProgressSummary, range: ProgressRange, locale: Locale = Locale.getDefault()): WeightChartData? {
        if (summary.weights.size < 2) return null
        val start = summary.days.first().date
        val kgs = summary.weights.map { it.weightKg }
        return WeightChartData(
            x = summary.weights.map { ChronoUnit.DAYS.between(start, it.date) },
            y = kgs,
            labels = labels(summary, range, locale),
            maxX = (summary.days.size - 1).toDouble(),
            minY = floor(kgs.min() - 1),
            maxY = ceil(kgs.max() + 1),
            labelSpacing = spacing(range),
        )
    }
}
