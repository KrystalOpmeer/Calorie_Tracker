package com.ecity.calorietracker.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.ecity.calorietracker.data.local.entity.DailyTotal
import com.ecity.calorietracker.data.local.entity.LogEntryEntity
import com.ecity.calorietracker.data.local.entity.LoggedFood
import com.ecity.calorietracker.data.local.entity.MealTotal
import com.ecity.calorietracker.domain.model.Meal
import kotlinx.coroutines.flow.Flow

@Dao
interface LogDao {

    @Insert
    suspend fun insert(entry: LogEntryEntity): Long

    @Insert
    suspend fun insertAll(entries: List<LogEntryEntity>): List<Long>

    @Update
    suspend fun update(entry: LogEntryEntity)

    @Delete
    suspend fun delete(entry: LogEntryEntity)

    @Query("DELETE FROM log_entry WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("SELECT * FROM log_entry WHERE id = :id")
    suspend fun getById(id: Long): LogEntryEntity?

    @Query("SELECT * FROM log_entry WHERE date = :date ORDER BY createdAt")
    fun observeEntries(date: String): Flow<List<LogEntryEntity>>

    /** Entries for a date with the food's current serving label (null if the food no longer exists). */
    @Query(
        """
        SELECT log_entry.*, food.servingLabel AS servingLabel FROM log_entry
        LEFT JOIN food ON food.id = log_entry.foodId
        WHERE log_entry.date = :date
        ORDER BY log_entry.createdAt, log_entry.id
        """
    )
    fun observeLoggedFoods(date: String): Flow<List<LoggedFood>>

    @Query("SELECT * FROM log_entry WHERE date = :date AND meal = :meal ORDER BY createdAt, id")
    suspend fun entriesFor(date: String, meal: Meal): List<LogEntryEntity>

    /** SUM(kcal) per meal for one date; meals with nothing logged are absent. */
    @Query("SELECT meal, SUM(kcal) AS kcal FROM log_entry WHERE date = :date GROUP BY meal")
    fun observeMealTotals(date: String): Flow<List<MealTotal>>

    /** SUM(kcal) per date in [from, to] inclusive; dates with nothing logged are absent. */
    @Query(
        """
        SELECT date, SUM(kcal) AS kcal FROM log_entry
        WHERE date BETWEEN :from AND :to
        GROUP BY date ORDER BY date
        """
    )
    fun observeDailyTotals(from: String, to: String): Flow<List<DailyTotal>>

    @Query("SELECT COUNT(*) FROM log_entry WHERE date = :date AND meal = :meal")
    suspend fun countFor(date: String, meal: Meal): Int

    @Query("SELECT * FROM log_entry ORDER BY date, createdAt, id")
    suspend fun all(): List<LogEntryEntity>
}
