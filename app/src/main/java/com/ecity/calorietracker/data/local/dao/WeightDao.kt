package com.ecity.calorietracker.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.ecity.calorietracker.data.local.entity.WeightEntryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WeightDao {
    @Upsert
    suspend fun upsert(entry: WeightEntryEntity)

    @Query("DELETE FROM weight_entry WHERE date = :date")
    suspend fun delete(date: String)

    @Query("SELECT * FROM weight_entry WHERE date BETWEEN :from AND :to ORDER BY date")
    fun observeRange(from: String, to: String): Flow<List<WeightEntryEntity>>

    @Query("SELECT * FROM weight_entry ORDER BY date DESC LIMIT 1")
    fun observeLatest(): Flow<WeightEntryEntity?>
}
