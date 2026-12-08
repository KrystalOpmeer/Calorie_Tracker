package com.ecity.calorietracker.domain.validation

import com.ecity.calorietracker.domain.model.ActivityLevel
import com.ecity.calorietracker.domain.model.BodyDetails
import com.ecity.calorietracker.domain.model.Goal
import com.ecity.calorietracker.domain.model.Pace
import com.ecity.calorietracker.domain.model.Sex

/** Parses a user-typed decimal, accepting a comma as decimal separator. */
fun parseDecimal(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }

enum class BodyField { SEX, BIRTH_YEAR, HEIGHT, WEIGHT, ACTIVITY, GOAL }

sealed interface BodyValidation {
    data class Valid(val details: BodyDetails) : BodyValidation
    data class Invalid(val errors: Set<BodyField>) : BodyValidation
}

object BodyDetailsValidator {
    const val MIN_AGE = 13
    const val MAX_AGE = 100
    val HEIGHT_RANGE_CM = 100.0..250.0
    val WEIGHT_RANGE_KG = 30.0..300.0

    /** Validates the raw form input. Name is optional. */
    fun validate(
        name: String,
        sex: Sex?,
        birthYear: String,
        heightCm: String,
        weightKg: String,
        activityLevel: ActivityLevel?,
        goal: Goal?,
        pace: Pace,
        currentYear: Int,
    ): BodyValidation {
        val year = birthYear.trim().toIntOrNull()?.takeIf { currentYear - it in MIN_AGE..MAX_AGE }
        val height = parseDecimal(heightCm)?.takeIf { it in HEIGHT_RANGE_CM }
        val weight = parseDecimal(weightKg)?.takeIf { it in WEIGHT_RANGE_KG }
        val errors = buildSet {
            if (sex == null) add(BodyField.SEX)
            if (year == null) add(BodyField.BIRTH_YEAR)
            if (height == null) add(BodyField.HEIGHT)
            if (weight == null) add(BodyField.WEIGHT)
            if (activityLevel == null) add(BodyField.ACTIVITY)
            if (goal == null) add(BodyField.GOAL)
        }
        if (errors.isNotEmpty() || sex == null || year == null || height == null || weight == null ||
            activityLevel == null || goal == null
        ) {
            return BodyValidation.Invalid(errors)
        }
        return BodyValidation.Valid(
            BodyDetails(name.trim(), sex, year, height, weight, activityLevel, goal, pace),
        )
    }

    fun isValidWeight(text: String): Boolean = parseDecimal(text)?.let { it in WEIGHT_RANGE_KG } == true
}

object ManualTargetValidator {
    val RANGE = 1000..6000

    fun parse(text: String): Int? = text.trim().toIntOrNull()?.takeIf { it in RANGE }
}

enum class CustomFoodField { NAME, SERVING, KCAL, CATEGORY }

object CustomFoodValidator {
    val KCAL_RANGE = 1..3000
    const val MAX_NAME_LENGTH = 80
    const val MAX_SERVING_LENGTH = 40

    /** Returns the set of invalid fields; empty means the food can be saved. */
    fun validate(name: String, servingLabel: String, kcal: String, category: String?): Set<CustomFoodField> = buildSet {
        if (name.isBlank() || name.trim().length > MAX_NAME_LENGTH) add(CustomFoodField.NAME)
        if (servingLabel.isBlank() || servingLabel.trim().length > MAX_SERVING_LENGTH) add(CustomFoodField.SERVING)
        if (kcal.trim().toIntOrNull()?.let { it in KCAL_RANGE } != true) add(CustomFoodField.KCAL)
        if (category.isNullOrBlank()) add(CustomFoodField.CATEGORY)
    }
}
