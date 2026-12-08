package com.ecity.calorietracker.data.local.entity

import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.PrimaryKey

/** A catalogue food (FOOD-001…) or a user-created one (CUSTOM-0001…). Calories are per serving. */
@Entity(tableName = "food", indices = [Index("category"), Index("isCustom")])
data class FoodEntity(
    @PrimaryKey val id: String,
    val name: String,
    val cuisine: String,
    val category: String,
    val servingLabel: String,
    val kcalPerServing: Int,
    val isCustom: Boolean,
    /** Normalised name (see SearchNormalizer) used for search and ranking. */
    val searchTerms: String,
)

/** Full-text index over [FoodEntity]; Room keeps it in sync with triggers. */
@Fts4(contentEntity = FoodEntity::class)
@Entity(tableName = "food_fts")
data class FoodFtsEntity(
    val name: String,
    val searchTerms: String,
)
