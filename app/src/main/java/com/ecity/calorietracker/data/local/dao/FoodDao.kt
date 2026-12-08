package com.ecity.calorietracker.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.ecity.calorietracker.data.local.entity.FoodEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FoodDao {

    /**
     * Full-text search. Ranking tiers, in order:
     * 1. exact (normalised) name match,
     * 2. foods the user has logged before, most often first,
     * 3. names starting with the query,
     * 4. everything else.
     * Within each tier curated local dishes (FOOD-001…FOOD-435) get a boost, then shorter names win.
     *
     * @param match FTS4 MATCH expression, e.g. "masa* do*"
     * @param exact normalised query, e.g. "masala dosa"
     * @param prefix LIKE pattern for "starts with", e.g. "masa do%"
     * @param category optional category filter; null means all
     */
    @Query(
        """
        SELECT food.* FROM food
        JOIN food_fts ON food.rowid = food_fts.rowid
        WHERE food_fts MATCH :match
          AND (:category IS NULL OR food.category = :category)
        ORDER BY
          CASE WHEN food.searchTerms = :exact THEN 0 ELSE 1 END,
          (SELECT COUNT(*) FROM log_entry WHERE log_entry.foodId = food.id) DESC,
          CASE WHEN food.searchTerms LIKE :prefix THEN 0 ELSE 1 END,
          CASE WHEN food.isCustom = 0 AND food.id LIKE 'FOOD-%'
                    AND CAST(SUBSTR(food.id, 6) AS INTEGER) <= :curatedMaxId THEN 0 ELSE 1 END,
          LENGTH(food.name),
          food.name
        LIMIT :limit
        """
    )
    suspend fun search(
        match: String,
        exact: String,
        prefix: String,
        category: String?,
        curatedMaxId: Int,
        limit: Int,
    ): List<FoodEntity>

    @Query("SELECT * FROM food WHERE id = :id")
    suspend fun getById(id: String): FoodEntity?

    @Query("SELECT * FROM food WHERE id = :id")
    fun observeById(id: String): Flow<FoodEntity?>

    @Query("SELECT COUNT(*) FROM food WHERE isCustom = 0")
    suspend fun catalogCount(): Int

    @Query("SELECT DISTINCT category FROM food ORDER BY category")
    fun observeCategories(): Flow<List<String>>

    /** The [limit] categories with the most foods, largest first (used for filter chips). */
    @Query("SELECT category FROM food GROUP BY category ORDER BY COUNT(*) DESC, category LIMIT :limit")
    fun observeTopCategories(limit: Int): Flow<List<String>>

    /** Last 20 distinct foods logged, newest first. */
    @Query(
        """
        SELECT food.* FROM food
        JOIN (SELECT foodId, MAX(createdAt) AS lastAt FROM log_entry
              GROUP BY foodId ORDER BY lastAt DESC LIMIT :limit) AS recent
          ON food.id = recent.foodId
        ORDER BY recent.lastAt DESC
        """
    )
    fun observeRecent(limit: Int = 20): Flow<List<FoodEntity>>

    @Query(
        """
        SELECT food.* FROM food
        JOIN favourite ON favourite.foodId = food.id
        ORDER BY favourite.addedAt DESC
        """
    )
    fun observeFavourites(): Flow<List<FoodEntity>>

    @Query("SELECT * FROM food WHERE isCustom = 1 ORDER BY name")
    fun observeCustomFoods(): Flow<List<FoodEntity>>

    /** Highest number used in a CUSTOM-#### id, or null when there are none. */
    @Query("SELECT MAX(CAST(SUBSTR(id, 8) AS INTEGER)) FROM food WHERE isCustom = 1")
    suspend fun maxCustomNumber(): Int?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(food: FoodEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(foods: List<FoodEntity>)

    /** Removes catalogue foods only; custom foods are never touched. */
    @Query("DELETE FROM food WHERE isCustom = 0")
    suspend fun deleteCatalog()

    /**
     * Replaces the bundled catalogue in one transaction. Delete-then-insert (rather than
     * REPLACE) so Room's FTS sync triggers fire for every row.
     */
    @Transaction
    suspend fun replaceCatalog(foods: List<FoodEntity>) {
        deleteCatalog()
        insertAll(foods)
    }
}
