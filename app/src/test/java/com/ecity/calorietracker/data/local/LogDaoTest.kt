package com.ecity.calorietracker.data.local

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ecity.calorietracker.data.local.entity.DailyTotal
import com.ecity.calorietracker.data.local.entity.LogEntryEntity
import com.ecity.calorietracker.data.local.entity.MealTotal
import com.ecity.calorietracker.domain.model.Meal
import com.ecity.calorietracker.testutil.TestEnvironment
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LogDaoTest {

    private lateinit var env: TestEnvironment
    private val dao get() = env.db.logDao()

    @Before fun setUp() {
        env = TestEnvironment("")
    }

    @After fun tearDown() = env.close()

    private fun entry(date: String, meal: Meal, kcal: Int, foodId: String = "FOOD-003", createdAt: Long = 0) =
        LogEntryEntity(date = date, meal = meal, foodId = foodId, foodName = foodId, servings = 1.0, kcal = kcal, createdAt = createdAt)

    @Test fun `meal totals sum kcal per meal for one date only`() = runBlocking {
        dao.insertAll(
            listOf(
                entry("2026-12-07", Meal.BREAKFAST, 102),
                entry("2026-12-07", Meal.BREAKFAST, 220),
                entry("2026-12-07", Meal.LUNCH, 520),
                entry("2026-12-07", Meal.DINNER, 180),
                entry("2026-12-06", Meal.LUNCH, 999),
            ),
        )
        val totals = dao.observeMealTotals("2026-12-07").first().sortedBy { it.meal }
        assertEquals(
            listOf(MealTotal(Meal.BREAKFAST, 322), MealTotal(Meal.LUNCH, 520), MealTotal(Meal.DINNER, 180)),
            totals,
        )
    }

    @Test fun `meal totals flow updates after insert and delete`() = runBlocking {
        val id = dao.insert(entry("2026-12-07", Meal.SNACKS, 75))
        assertEquals(listOf(MealTotal(Meal.SNACKS, 75)), dao.observeMealTotals("2026-12-07").first())
        dao.insert(entry("2026-12-07", Meal.SNACKS, 25))
        assertEquals(listOf(MealTotal(Meal.SNACKS, 100)), dao.observeMealTotals("2026-12-07").first())
        dao.getById(id)?.let { dao.delete(it) }
        assertEquals(listOf(MealTotal(Meal.SNACKS, 25)), dao.observeMealTotals("2026-12-07").first())
    }

    @Test fun `daily totals over a range are grouped and ordered by date`() = runBlocking {
        dao.insertAll(
            listOf(
                entry("2026-12-01", Meal.LUNCH, 500),
                entry("2026-12-03", Meal.LUNCH, 700),
                entry("2026-12-03", Meal.DINNER, 800),
                entry("2026-12-08", Meal.DINNER, 100),
                entry("2026-11-30", Meal.DINNER, 100),
            ),
        )
        assertEquals(
            listOf(DailyTotal("2026-12-01", 500), DailyTotal("2026-12-03", 1500)),
            dao.observeDailyTotals("2026-12-01", "2026-12-07").first(),
        )
    }

    @Test fun `recent foods are distinct and newest first`() = runBlocking {
        env.source.csv = com.ecity.calorietracker.testutil.SAMPLE_CSV
        env.seeder.seedIfNeeded()
        dao.insertAll(
            listOf(
                entry("2026-12-07", Meal.BREAKFAST, 102, "FOOD-003", createdAt = 1),
                entry("2026-12-07", Meal.LUNCH, 520, "FOOD-600", createdAt = 2),
                entry("2026-12-07", Meal.DINNER, 102, "FOOD-003", createdAt = 3),
            ),
        )
        assertEquals(listOf("FOOD-003", "FOOD-600"), env.foodRepository.observeRecent().first().map { it.id })
    }
}
