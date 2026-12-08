package com.ecity.calorietracker.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.ecity.calorietracker.domain.model.Meal

/**
 * One logged food. Name and kcal are copied at log time so later catalogue
 * changes never rewrite history. [kcal] = round(kcalPerServing × servings).
 */
@Entity(tableName = "log_entry", indices = [Index("date"), Index("foodId")])
data class LogEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** ISO date, yyyy-MM-dd. */
    val date: String,
    val meal: Meal,
    val foodId: String,
    val foodName: String,
    val servings: Double,
    val kcal: Int,
    val createdAt: Long,
)
