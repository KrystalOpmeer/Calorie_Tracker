package com.ecity.calorietracker.domain.reminder

import com.ecity.calorietracker.domain.model.Meal
import com.ecity.calorietracker.domain.model.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime

class ReminderScheduleTest {

    private val now = LocalDateTime.of(2026, 12, 7, 12, 0)

    @Test fun `later today when the time is still ahead`() {
        assertEquals(Duration.ofMinutes(90), ReminderSchedule.delayUntilNext(now, LocalTime.of(13, 30)))
    }

    @Test fun `tomorrow when the time has passed`() {
        assertEquals(Duration.ofHours(21).plusMinutes(30), ReminderSchedule.delayUntilNext(now, LocalTime.of(9, 30)))
    }

    @Test fun `exactly now schedules tomorrow, not immediately again`() {
        assertEquals(Duration.ofDays(1), ReminderSchedule.delayUntilNext(now, LocalTime.NOON))
    }

    @Test fun `reminders are off by default with every meal ready`() {
        val settings = ReminderSettings()
        assertFalse(settings.enabled)
        assertTrue(settings.active.isEmpty())
        assertEquals(Meal.entries, settings.meals.map { it.meal })
        assertEquals(LocalTime.of(9, 30), settings.forMeal(Meal.BREAKFAST).time)
    }

    @Test fun `active reminders respect master and per meal switches`() {
        val settings = ReminderSettings(
            enabled = true,
            meals = Meal.entries.map { MealReminder(it, it != Meal.SNACKS, ReminderSchedule.defaultTime(it)) },
        )
        assertEquals(listOf(Meal.BREAKFAST, Meal.LUNCH, Meal.DINNER), settings.active.map { it.meal })
        assertFalse(settings.isActive(Meal.SNACKS))
        assertFalse(settings.copy(enabled = false).isActive(Meal.LUNCH))
    }

    @Test fun `notify only when active and nothing logged`() {
        val on = ReminderSettings(enabled = true)
        assertTrue(ReminderSchedule.shouldNotify(on, Meal.LUNCH, mealHasEntriesToday = false))
        assertFalse(ReminderSchedule.shouldNotify(on, Meal.LUNCH, mealHasEntriesToday = true))
        assertFalse(ReminderSchedule.shouldNotify(ReminderSettings(enabled = false), Meal.LUNCH, false))
    }

    @Test fun `theme mode resolves against the system setting`() {
        assertTrue(ThemeMode.SYSTEM.isDark(systemIsDark = true))
        assertFalse(ThemeMode.SYSTEM.isDark(systemIsDark = false))
        assertFalse(ThemeMode.LIGHT.isDark(systemIsDark = true))
        assertTrue(ThemeMode.DARK.isDark(systemIsDark = false))
    }
}
