package com.ecity.calorietracker.domain.model

import kotlin.math.roundToInt

/** Rules for the servings stepper and the kcal copied onto a log entry. */
object Servings {
    const val STEP = 0.5
    const val MIN = 0.5
    const val MAX = 20.0
    const val DEFAULT = 1.0

    /** kcal stored on a log entry: round(kcalPerServing × servings), half rounds up. */
    fun kcalFor(kcalPerServing: Int, servings: Double): Int = (kcalPerServing * servings).roundToInt()

    fun increment(servings: Double): Double = (servings + STEP).coerceAtMost(MAX)

    fun decrement(servings: Double): Double = (servings - STEP).coerceAtLeast(MIN)

    /** Clamps to [MIN, MAX] and snaps to the nearest step. */
    fun sanitize(servings: Double): Double =
        if (servings.isNaN()) DEFAULT
        else ((servings / STEP).roundToInt() * STEP).coerceIn(MIN, MAX)

    /** "1", "1.5", "0.5". */
    fun format(servings: Double): String =
        if (servings % 1.0 == 0.0) servings.toLong().toString() else servings.toString()
}
