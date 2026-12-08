package com.ecity.calorietracker.domain.model

import java.time.LocalTime

/** The four meal slots a food can be logged under, in display order. */
enum class Meal {
    BREAKFAST, LUNCH, SNACKS, DINNER;

    companion object {
        /** Default meal for a given time: <11:00 breakfast, 11–15:59 lunch, 16–18:59 snacks, else dinner. */
        fun defaultFor(time: LocalTime): Meal = when (time.hour) {
            in 0..10 -> BREAKFAST
            in 11..15 -> LUNCH
            in 16..18 -> SNACKS
            else -> DINNER
        }
    }
}
