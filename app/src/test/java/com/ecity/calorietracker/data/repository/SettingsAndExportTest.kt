package com.ecity.calorietracker.data.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ecity.calorietracker.domain.export.ExportRow
import com.ecity.calorietracker.domain.export.LogCsvWriter
import com.ecity.calorietracker.domain.model.Meal
import com.ecity.calorietracker.domain.model.ThemeMode
import com.ecity.calorietracker.testutil.SAMPLE_CSV
import com.ecity.calorietracker.testutil.TestEnvironment
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalTime

@RunWith(AndroidJUnit4::class)
class SettingsAndExportTest {

    private lateinit var env: TestEnvironment

    @Before fun setUp() = runBlocking<Unit> {
        env = TestEnvironment(SAMPLE_CSV)
        env.seeder.seedIfNeeded()
    }

    @After fun tearDown() = env.close()

    @Test fun `reminder settings round trip`() = runBlocking {
        val repo = env.profileRepository
        assertFalse(repo.reminderSettings.first().enabled)

        repo.setRemindersEnabled(true)
        repo.setMealReminderEnabled(Meal.SNACKS, false)
        repo.setMealReminderTime(Meal.DINNER, LocalTime.of(20, 15))

        val s = repo.reminderSettings.first()
        assertTrue(s.enabled)
        assertFalse(s.forMeal(Meal.SNACKS).enabled)
        assertEquals(LocalTime.of(20, 15), s.forMeal(Meal.DINNER).time)
        assertEquals(LocalTime.of(9, 30), s.forMeal(Meal.BREAKFAST).time)
        assertEquals(listOf(Meal.BREAKFAST, Meal.LUNCH, Meal.DINNER), s.active.map { it.meal })
    }

    @Test fun `theme mode defaults to system and persists`() = runBlocking {
        assertEquals(ThemeMode.SYSTEM, env.profileRepository.themeMode.first())
        env.profileRepository.setThemeMode(ThemeMode.DARK)
        assertEquals(ThemeMode.DARK, env.profileRepository.themeMode.first())
    }

    @Test fun `has entries is per meal and per day`() = runBlocking {
        val log = env.logRepository
        val today = LocalDate.of(2026, 12, 7)
        val idli = requireNotNull(env.db.foodDao().getById("FOOD-003"))
        assertFalse(log.hasEntries(today, Meal.BREAKFAST))
        log.addEntry(today, Meal.BREAKFAST, idli, 1.0)
        assertTrue(log.hasEntries(today, Meal.BREAKFAST))
        assertFalse(log.hasEntries(today, Meal.LUNCH))
        assertFalse(log.hasEntries(today.minusDays(1), Meal.BREAKFAST))
    }

    @Test fun `export rows are ordered by date then meal`() = runBlocking {
        val log = env.logRepository
        val foods = env.db.foodDao()
        val tea = requireNotNull(foods.getById("FOOD-001"))
        val tiffin = requireNotNull(foods.getById("FOOD-004"))
        val d7 = LocalDate.of(2026, 12, 7)
        val d6 = LocalDate.of(2026, 12, 6)
        // Logged out of order on purpose.
        log.addEntry(d7, Meal.DINNER, tea, 1.0); env.tick()
        log.addEntry(d7, Meal.BREAKFAST, tiffin, 1.0); env.tick()
        log.addEntry(d6, Meal.SNACKS, tea, 2.0); env.tick()
        log.addEntry(d7, Meal.LUNCH, tea, 0.5)

        val rows = log.allEntries().map { ExportRow(it.date, it.meal, it.foodId, it.foodName, it.servings, it.kcal) }
        val lines = LogCsvWriter.write(rows).split("\r\n").filter { it.isNotEmpty() }

        assertEquals(
            listOf(
                "date,meal,food_id,food_name,servings,kcal",
                "2026-12-06,snacks,FOOD-001,Tea / coffee,2,150",
                "2026-12-07,breakfast,FOOD-004,\"Mini Tiffin (idli, medu vada, pongal, rava kesari, mini dosa)\",1,550",
                "2026-12-07,lunch,FOOD-001,Tea / coffee,0.5,38",
                "2026-12-07,dinner,FOOD-001,Tea / coffee,1,75",
            ),
            lines,
        )
    }
}
