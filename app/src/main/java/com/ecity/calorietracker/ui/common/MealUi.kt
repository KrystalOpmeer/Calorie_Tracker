package com.ecity.calorietracker.ui.common

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.ecity.calorietracker.R
import com.ecity.calorietracker.domain.model.Meal
import com.ecity.calorietracker.domain.model.Servings

@get:StringRes
val Meal.labelRes: Int
    get() = when (this) {
        Meal.BREAKFAST -> R.string.meal_breakfast
        Meal.LUNCH -> R.string.meal_lunch
        Meal.SNACKS -> R.string.meal_snacks
        Meal.DINNER -> R.string.meal_dinner
    }

@Composable
fun Meal.label(): String = stringResource(labelRes)

/** "1.5 × 2 pieces", or "1.5 servings" when the serving label is unknown. */
@Composable
fun servingsText(servings: Double, servingLabel: String?): String {
    val count = Servings.format(servings)
    return if (servingLabel.isNullOrBlank()) {
        pluralStringResource(R.plurals.servings_count, if (servings == 1.0) 1 else 2, count)
    } else {
        stringResource(R.string.servings_of_label, count, servingLabel)
    }
}

/** The CSV uses "Not published" when a dish has no listed cuisine; hide it in the UI. */
fun displayCuisine(cuisine: String): String? =
    cuisine.takeUnless { it.isBlank() || it.equals("Not published", ignoreCase = true) }
