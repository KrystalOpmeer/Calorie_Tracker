package com.ecity.calorietracker.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.ecity.calorietracker.data.local.entity.FavouriteEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FavouriteDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(favourite: FavouriteEntity)

    @Query("DELETE FROM favourite WHERE foodId = :foodId")
    suspend fun delete(foodId: String)

    @Query("SELECT EXISTS(SELECT 1 FROM favourite WHERE foodId = :foodId)")
    fun observeIsFavourite(foodId: String): Flow<Boolean>
}
