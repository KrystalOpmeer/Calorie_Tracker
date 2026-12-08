package com.ecity.calorietracker.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "weight_entry")
data class WeightEntryEntity(
    /** ISO date, yyyy-MM-dd. One weight per day. */
    @PrimaryKey val date: String,
    val weightKg: Double,
)
