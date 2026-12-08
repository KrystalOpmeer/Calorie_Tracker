package com.ecity.calorietracker.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.ecity.calorietracker.data.local.dao.FavouriteDao
import com.ecity.calorietracker.data.local.dao.FoodDao
import com.ecity.calorietracker.data.local.dao.LogDao
import com.ecity.calorietracker.data.local.dao.WeightDao
import com.ecity.calorietracker.data.local.entity.FavouriteEntity
import com.ecity.calorietracker.data.local.entity.FoodEntity
import com.ecity.calorietracker.data.local.entity.FoodFtsEntity
import com.ecity.calorietracker.data.local.entity.LogEntryEntity
import com.ecity.calorietracker.data.local.entity.WeightEntryEntity

@Database(
    entities = [
        FoodEntity::class,
        FoodFtsEntity::class,
        LogEntryEntity::class,
        FavouriteEntity::class,
        WeightEntryEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun foodDao(): FoodDao
    abstract fun logDao(): LogDao
    abstract fun favouriteDao(): FavouriteDao
    abstract fun weightDao(): WeightDao

    companion object {
        const val NAME = "ecity_calories.db"
    }
}
