package com.ecity.calorietracker.ui.navigation

import kotlinx.serialization.Serializable

/** Type-safe navigation destinations. */
sealed interface Route {
    @Serializable data object Today : Route
    @Serializable data object Progress : Route
    @Serializable data object Profile : Route
    @Serializable data object Onboarding : Route

    /** Food search; [meal] (Meal.name) and [date] (yyyy-MM-dd) are pre-selected when set. */
    @Serializable data class FoodSearch(val meal: String? = null, val date: String? = null) : Route

    @Serializable data class AddCustomFood(val initialName: String = "") : Route
}
