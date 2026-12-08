package com.ecity.calorietracker.data.local.entity

import com.ecity.calorietracker.domain.model.Meal

/** SUM(kcal) for one meal on one date. */
data class MealTotal(val meal: Meal, val kcal: Int)

/** SUM(kcal) for one date. */
data class DailyTotal(val date: String, val kcal: Int)

/** A log entry joined with its food's current serving label. */
data class LoggedFood(
    @androidx.room.Embedded val entry: LogEntryEntity,
    val servingLabel: String?,
)
