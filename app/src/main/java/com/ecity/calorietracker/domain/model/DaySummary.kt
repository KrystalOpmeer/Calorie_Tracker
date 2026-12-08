package com.ecity.calorietracker.domain.model

/** Calories eaten on one day against the target. */
data class DaySummary(
    val mealTotals: Map<Meal, Int>,
    val targetKcal: Int,
) {
    val eatenKcal: Int = mealTotals.values.sum()

    /** Positive = kcal left, negative = kcal over target. */
    val remainingKcal: Int = targetKcal - eatenKcal

    val isOver: Boolean get() = remainingKcal < 0

    /** Fraction of target eaten, 0 when there is no target. Not capped at 1. */
    val progress: Float = if (targetKcal > 0) eatenKcal.toFloat() / targetKcal else 0f

    fun totalFor(meal: Meal): Int = mealTotals[meal] ?: 0
}
