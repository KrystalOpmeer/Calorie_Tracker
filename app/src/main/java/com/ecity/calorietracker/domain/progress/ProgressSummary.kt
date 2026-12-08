package com.ecity.calorietracker.domain.progress

import java.time.LocalDate
import kotlin.math.abs

/** One bar on the intake chart. Days with nothing logged have [kcal] = 0 and [hasLog] = false. */
data class DayIntake(val date: LocalDate, val kcal: Int, val hasLog: Boolean)

data class WeightPoint(val date: LocalDate, val weightKg: Double)

/**
 * Everything the Progress screen shows for a date range. Pure Kotlin, no Android dependencies.
 *
 * - [days] has one entry per calendar day from start to end inclusive, oldest first.
 * - [averageKcal] and [daysOnTarget] consider only days with something logged, so an
 *   un-logged day doesn't pull the average down or count as a miss.
 * - A day is "on target" when its intake is within ±10% of the target.
 */
data class ProgressSummary(
    val days: List<DayIntake>,
    val targetKcal: Int,
    val weights: List<WeightPoint>,
) {
    val loggedDays: List<DayIntake> = days.filter { it.hasLog }

    val averageKcal: Int? =
        if (loggedDays.isEmpty()) null else Math.round(loggedDays.sumOf { it.kcal }.toDouble() / loggedDays.size).toInt()

    val daysOnTarget: Int = loggedDays.count { isOnTarget(it.kcal, targetKcal) }

    val latestWeight: WeightPoint? = weights.lastOrNull()

    /** Change from the first to the last weight in range; null with fewer than two weights. */
    val weightChangeKg: Double? =
        if (weights.size < 2) null else weights.last().weightKg - weights.first().weightKg

    companion object {
        const val ON_TARGET_TOLERANCE = 0.10

        fun isOnTarget(kcal: Int, target: Int): Boolean =
            target > 0 && abs(kcal - target) <= target * ON_TARGET_TOLERANCE

        /**
         * Builds the summary for the [dayCount] days ending on [end].
         * [totals] maps ISO date strings to SUM(kcal); [weights] are (ISO date, kg) pairs.
         */
        fun build(
            end: LocalDate,
            dayCount: Int,
            totals: Map<String, Int>,
            targetKcal: Int,
            weights: List<Pair<String, Double>>,
        ): ProgressSummary {
            require(dayCount > 0)
            val start = end.minusDays(dayCount - 1L)
            val days = (0 until dayCount).map { i ->
                val date = start.plusDays(i.toLong())
                val kcal = totals[date.toString()]
                DayIntake(date, kcal ?: 0, kcal != null)
            }
            val points = weights
                .map { (date, kg) -> WeightPoint(LocalDate.parse(date), kg) }
                .filter { it.date in start..end }
                .sortedBy { it.date }
            return ProgressSummary(days, targetKcal, points)
        }
    }
}
