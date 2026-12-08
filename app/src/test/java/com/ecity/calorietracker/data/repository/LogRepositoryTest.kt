package com.ecity.calorietracker.data.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ecity.calorietracker.domain.model.DaySummary
import com.ecity.calorietracker.domain.model.Meal
import com.ecity.calorietracker.testutil.SAMPLE_CSV
import com.ecity.calorietracker.testutil.TestEnvironment
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class LogRepositoryTest {

    private lateinit var env: TestEnvironment
    private val repo get() = env.logRepository
    private val today = LocalDate.of(2026, 12, 7)
    private val yesterday = today.minusDays(1)

    @Before fun setUp() = runBlocking {
        env = TestEnvironment(SAMPLE_CSV)
        env.seeder.seedIfNeeded()
        Unit
    }

    @After fun tearDown() = env.close()

    private suspend fun food(id: String) = requireNotNull(env.foodRepository.getFood(id))

    private suspend fun summary(date: LocalDate, target: Int = 2000) =
        DaySummary(repo.observeMealTotals(date).first().associate { it.meal to it.kcal }, target)

    @Test fun `logging a full day gives correct meal subtotals and total`() = runBlocking {
        repo.addEntry(today, Meal.BREAKFAST, food("FOOD-003"), 1.5)   // Idli 102 × 1.5 = 153
        env.tick()
        repo.addEntry(today, Meal.BREAKFAST, food("FOOD-001"), 1.0)   // Tea 75
        env.tick()
        repo.addEntry(today, Meal.LUNCH, food("FOOD-600"), 1.0)       // Biriyani 520
        env.tick()
        repo.addEntry(today, Meal.SNACKS, food("FOOD-001"), 0.5)      // Tea 37.5 -> 38
        env.tick()
        repo.addEntry(today, Meal.DINNER, food("FOOD-090"), 2.0)      // Porotta 180 × 2 = 360
        env.tick()
        repo.addEntry(today, Meal.DINNER, food("FOOD-120"), 1.0)      // Aloo Gobhi 160

        val s = summary(today)
        assertEquals(228, s.totalFor(Meal.BREAKFAST))
        assertEquals(520, s.totalFor(Meal.LUNCH))
        assertEquals(38, s.totalFor(Meal.SNACKS))
        assertEquals(520, s.totalFor(Meal.DINNER))
        assertEquals(1306, s.eatenKcal)
        assertEquals(694, s.remainingKcal)

        val entries = repo.observeLoggedFoods(today).first()
        assertEquals(6, entries.size)
        assertEquals("Idli", entries.first().entry.foodName)
        assertEquals("2 pieces", entries.first().servingLabel)
        assertEquals(153, entries.first().entry.kcal)
    }

    @Test fun `editing servings and meal recomputes kcal`() = runBlocking {
        val id = repo.addEntry(today, Meal.BREAKFAST, food("FOOD-003"), 1.0)
        repo.updateEntry(id, 2.5, Meal.LUNCH)
        val entry = requireNotNull(repo.getEntry(id))
        assertEquals(2.5, entry.servings, 0.0)
        assertEquals(255, entry.kcal)
        assertEquals(Meal.LUNCH, entry.meal)
        assertEquals(255, summary(today).totalFor(Meal.LUNCH))
        assertEquals(0, summary(today).totalFor(Meal.BREAKFAST))
    }

    @Test fun `delete then undo restores the same entry`() = runBlocking {
        val id = repo.addEntry(today, Meal.LUNCH, food("FOOD-600"), 1.0)
        val deleted = requireNotNull(repo.deleteEntry(id))
        assertNull(repo.getEntry(id))
        assertEquals(0, summary(today).eatenKcal)

        repo.restoreEntry(deleted)
        assertEquals(deleted, repo.getEntry(id))
        assertEquals(520, summary(today).eatenKcal)
    }

    @Test fun `copy yesterday copies only that meal and can be undone`() = runBlocking {
        repo.addEntry(yesterday, Meal.BREAKFAST, food("FOOD-003"), 1.0)
        repo.addEntry(yesterday, Meal.BREAKFAST, food("FOOD-001"), 2.0)
        repo.addEntry(yesterday, Meal.DINNER, food("FOOD-600"), 1.0)
        repo.addEntry(today, Meal.BREAKFAST, food("FOOD-078"), 1.0)

        val ids = repo.copyMeal(yesterday, today, Meal.BREAKFAST)
        assertEquals(2, ids.size)
        assertEquals(102 + 150 + 220, summary(today).totalFor(Meal.BREAKFAST))
        assertEquals(0, summary(today).totalFor(Meal.DINNER))
        // Yesterday is untouched.
        assertEquals(252, summary(yesterday).totalFor(Meal.BREAKFAST))

        repo.deleteEntries(ids)
        assertEquals(220, summary(today).totalFor(Meal.BREAKFAST))
    }

    @Test fun `copy with nothing logged returns empty`() = runBlocking {
        assertTrue(repo.copyMeal(yesterday, today, Meal.SNACKS).isEmpty())
    }

    @Test fun `log entry keeps its copied name and kcal after the catalogue changes`() = runBlocking {
        val id = repo.addEntry(today, Meal.BREAKFAST, food("FOOD-003"), 1.0)
        env.source.csv = SAMPLE_CSV.replace("Idli,2 pieces,102", "Idli (steamed),2 pieces,110")
        env.source.version = 2
        env.seeder.seedIfNeeded()
        val entry = requireNotNull(repo.getEntry(id))
        assertEquals("Idli", entry.foodName)
        assertEquals(102, entry.kcal)
    }

    @Test fun `recent foods reflect logging order`() = runBlocking {
        repo.addEntry(today, Meal.BREAKFAST, food("FOOD-003"), 1.0)
        env.tick()
        repo.addEntry(today, Meal.LUNCH, food("FOOD-600"), 1.0)
        assertEquals(listOf("FOOD-600", "FOOD-003"), env.foodRepository.observeRecent().first().map { it.id })
    }
}
