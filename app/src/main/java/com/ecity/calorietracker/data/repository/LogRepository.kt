package com.ecity.calorietracker.data.repository

import com.ecity.calorietracker.data.local.dao.FoodDao
import com.ecity.calorietracker.data.local.dao.LogDao
import com.ecity.calorietracker.data.local.dao.WeightDao
import com.ecity.calorietracker.data.local.entity.DailyTotal
import com.ecity.calorietracker.data.local.entity.FoodEntity
import com.ecity.calorietracker.data.local.entity.LogEntryEntity
import com.ecity.calorietracker.data.local.entity.LoggedFood
import com.ecity.calorietracker.data.local.entity.MealTotal
import com.ecity.calorietracker.data.local.entity.WeightEntryEntity
import com.ecity.calorietracker.di.IoDispatcher
import com.ecity.calorietracker.domain.model.Meal
import com.ecity.calorietracker.domain.model.Servings
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

/** Log entries, daily totals and weights. */
@Singleton
class LogRepository @Inject constructor(
    private val logDao: LogDao,
    private val foodDao: FoodDao,
    private val weightDao: WeightDao,
    private val clock: Clock,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {
    fun observeEntries(date: LocalDate): Flow<List<LogEntryEntity>> =
        logDao.observeEntries(date.toString())

    fun observeLoggedFoods(date: LocalDate): Flow<List<LoggedFood>> =
        logDao.observeLoggedFoods(date.toString())

    fun observeMealTotals(date: LocalDate): Flow<List<MealTotal>> =
        logDao.observeMealTotals(date.toString())

    fun observeDailyTotals(from: LocalDate, to: LocalDate): Flow<List<DailyTotal>> =
        logDao.observeDailyTotals(from.toString(), to.toString())

    fun observeLatestWeight(): Flow<WeightEntryEntity?> = weightDao.observeLatest()

    fun observeWeights(from: LocalDate, to: LocalDate): Flow<List<WeightEntryEntity>> =
        weightDao.observeRange(from.toString(), to.toString())

    /** Records (or replaces) the weight for [date]. */
    suspend fun logWeight(date: LocalDate, weightKg: Double) = withContext(ioDispatcher) {
        weightDao.upsert(WeightEntryEntity(date.toString(), weightKg))
    }

    /** True when at least one food is logged under [meal] on [date]. */
    suspend fun hasEntries(date: LocalDate, meal: Meal): Boolean = withContext(ioDispatcher) {
        logDao.countFor(date.toString(), meal) > 0
    }

    /** Every log entry for export: by date, then meal order (breakfast to dinner), then time logged. */
    suspend fun allEntries(): List<LogEntryEntity> = withContext(ioDispatcher) {
        logDao.all().sortedWith(compareBy({ it.date }, { it.meal.ordinal }, { it.createdAt }, { it.id }))
    }

    suspend fun getEntry(id: Long): LogEntryEntity? = withContext(ioDispatcher) { logDao.getById(id) }

    /** Logs [servings] of [food]; name and kcal are copied onto the entry. Returns the new id. */
    suspend fun addEntry(date: LocalDate, meal: Meal, food: FoodEntity, servings: Double): Long =
        withContext(ioDispatcher) {
            val s = Servings.sanitize(servings)
            logDao.insert(
                LogEntryEntity(
                    date = date.toString(),
                    meal = meal,
                    foodId = food.id,
                    foodName = food.name,
                    servings = s,
                    kcal = Servings.kcalFor(food.kcalPerServing, s),
                    createdAt = clock.millis(),
                ),
            )
        }

    /**
     * Changes servings (and optionally meal) of an entry and recomputes kcal from the food's
     * per-serving value. If the food has since been removed, the entry's own kcal/servings ratio is used.
     */
    suspend fun updateEntry(id: Long, servings: Double, meal: Meal) = withContext(ioDispatcher) {
        val entry = logDao.getById(id) ?: return@withContext
        val s = Servings.sanitize(servings)
        val kcal = foodDao.getById(entry.foodId)?.let { Servings.kcalFor(it.kcalPerServing, s) }
            ?: (entry.kcal / entry.servings * s).roundToInt()
        logDao.update(entry.copy(servings = s, meal = meal, kcal = kcal))
    }

    /** Deletes an entry and returns it so it can be restored with [restoreEntry]. */
    suspend fun deleteEntry(id: Long): LogEntryEntity? = withContext(ioDispatcher) {
        logDao.getById(id)?.also { logDao.delete(it) }
    }

    /** Re-inserts a deleted entry with its original id and timestamp (Undo). */
    suspend fun restoreEntry(entry: LogEntryEntity) = withContext(ioDispatcher) {
        logDao.insert(entry)
        Unit
    }

    suspend fun deleteEntries(ids: List<Long>) = withContext(ioDispatcher) {
        if (ids.isNotEmpty()) logDao.deleteByIds(ids)
    }

    /**
     * Copies every entry of [meal] on [from] to the same meal on [to], keeping servings and kcal.
     * Returns the ids of the new entries (empty when there was nothing to copy).
     */
    suspend fun copyMeal(from: LocalDate, to: LocalDate, meal: Meal): List<Long> = withContext(ioDispatcher) {
        val source = logDao.entriesFor(from.toString(), meal)
        if (source.isEmpty()) return@withContext emptyList()
        val now = clock.millis()
        logDao.insertAll(
            source.mapIndexed { index, e ->
                e.copy(id = 0, date = to.toString(), createdAt = now + index)
            },
        )
    }
}
