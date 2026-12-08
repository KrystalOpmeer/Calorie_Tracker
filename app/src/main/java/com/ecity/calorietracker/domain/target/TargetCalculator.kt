package com.ecity.calorietracker.domain.target

import com.ecity.calorietracker.domain.model.ActivityLevel
import com.ecity.calorietracker.domain.model.BodyDetails
import com.ecity.calorietracker.domain.model.Goal
import com.ecity.calorietracker.domain.model.Pace
import com.ecity.calorietracker.domain.model.Sex
import kotlin.math.abs
import kotlin.math.roundToInt

/** How a daily target was worked out, so the UI can explain it. */
data class TargetBreakdown(
    val age: Int,
    val bmr: Double,
    val maintenance: Double,
    /** Signed daily adjustment for the goal: negative to lose, positive to gain. */
    val adjustment: Int,
    /** maintenance + adjustment, rounded to the nearest 10, before the floor. */
    val calculated: Int,
    val floor: Int,
    /** The target to use: [calculated], or [floor] when that was higher. */
    val target: Int,
) {
    val floorApplied: Boolean get() = target != calculated
}

/**
 * Daily calorie target using Mifflin–St Jeor. Pure Kotlin, no Android dependencies.
 *
 * BMR = 10 × kg + 6.25 × cm − 5 × age + s   (s = +5 male, −161 female)
 * Maintenance = BMR × activity factor
 * Target = maintenance ∓ goal adjustment (275 or 550 kcal/day), rounded to the nearest 10,
 * never below 1,200 (female) / 1,500 (male).
 */
object TargetCalculator {

    const val FLOOR_FEMALE = 1200
    const val FLOOR_MALE = 1500

    /** A weight check-in more than this far from the profile weight triggers a recalculation offer. */
    const val RECALC_THRESHOLD_KG = 2.0

    fun bmr(sex: Sex, age: Int, heightCm: Double, weightKg: Double): Double =
        10 * weightKg + 6.25 * heightCm - 5 * age + if (sex == Sex.MALE) 5 else -161

    fun adjustment(goal: Goal, pace: Pace): Int = when (goal) {
        Goal.LOSE -> -pace.kcalPerDay
        Goal.MAINTAIN -> 0
        Goal.GAIN -> pace.kcalPerDay
    }

    fun floorFor(sex: Sex): Int = if (sex == Sex.MALE) FLOOR_MALE else FLOOR_FEMALE

    /** Nearest multiple of 10; exact halves (…5) round up. */
    fun roundToNearest10(value: Double): Int = (value / 10.0).roundToInt() * 10

    fun calculate(
        sex: Sex,
        age: Int,
        heightCm: Double,
        weightKg: Double,
        activityLevel: ActivityLevel,
        goal: Goal,
        pace: Pace,
    ): TargetBreakdown {
        val bmr = bmr(sex, age, heightCm, weightKg)
        val maintenance = bmr * activityLevel.factor
        val adjustment = adjustment(goal, pace)
        val calculated = roundToNearest10(maintenance + adjustment)
        val floor = floorFor(sex)
        return TargetBreakdown(
            age = age,
            bmr = bmr,
            maintenance = maintenance,
            adjustment = adjustment,
            calculated = calculated,
            floor = floor,
            target = maxOf(calculated, floor),
        )
    }

    fun calculate(details: BodyDetails, currentYear: Int): TargetBreakdown = calculate(
        sex = details.sex,
        age = currentYear - details.birthYear,
        heightCm = details.heightCm,
        weightKg = details.weightKg,
        activityLevel = details.activityLevel,
        goal = details.goal,
        pace = details.pace,
    )

    /** True when a new weight differs from the profile weight by more than 2 kg. */
    fun shouldOfferRecalculation(profileWeightKg: Double, newWeightKg: Double): Boolean =
        abs(newWeightKg - profileWeightKg) > RECALC_THRESHOLD_KG + 1e-9
}
