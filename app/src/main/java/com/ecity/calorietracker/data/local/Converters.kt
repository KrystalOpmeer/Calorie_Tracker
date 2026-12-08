package com.ecity.calorietracker.data.local

import androidx.room.TypeConverter
import com.ecity.calorietracker.domain.model.Meal

class Converters {
    @TypeConverter
    fun mealToString(meal: Meal): String = meal.name

    @TypeConverter
    fun stringToMeal(value: String): Meal = Meal.valueOf(value)
}
