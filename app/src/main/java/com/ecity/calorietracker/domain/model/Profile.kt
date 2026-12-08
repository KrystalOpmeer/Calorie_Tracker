package com.ecity.calorietracker.domain.model

enum class Sex { MALE, FEMALE }

/** Activity multipliers applied to BMR (Mifflin–St Jeor). */
enum class ActivityLevel(val factor: Double) {
    SEDENTARY(1.2),
    LIGHT(1.375),
    MODERATE(1.55),
    VERY_ACTIVE(1.725),
}

enum class Goal { LOSE, MAINTAIN, GAIN }

/** Allowed weekly rates of change and the daily kcal adjustment each implies. */
enum class Pace(val kgPerWeek: Double, val kcalPerDay: Int) {
    QUARTER(0.25, 275),
    HALF(0.5, 550);

    companion object {
        /** Nearest allowed pace for a stored kg/week value. */
        fun fromKgPerWeek(value: Double): Pace = entries.minBy { kotlin.math.abs(it.kgPerWeek - value) }
    }
}

/** Everything the user tells us about themselves; the input to the target calculation. */
data class BodyDetails(
    val name: String,
    val sex: Sex,
    val birthYear: Int,
    val heightCm: Double,
    val weightKg: Double,
    val activityLevel: ActivityLevel,
    val goal: Goal,
    val pace: Pace,
)

data class UserProfile(
    val details: BodyDetails,
    val targetKcal: Int,
    /** True when the user typed their own target instead of accepting the calculated one. */
    val targetIsManual: Boolean,
)
