package com.ecity.calorietracker.domain.reminder

import com.ecity.calorietracker.domain.model.Meal
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime

/** One meal's reminder: whether it is on and when it fires each day. */
data class MealReminder(val meal: Meal, val enabled: Boolean, val time: LocalTime)

/** All reminder settings. [enabled] is the master switch; reminders are off until the user opts in. */
data class ReminderSettings(
    val enabled: Boolean = false,
    val meals: List<MealReminder> = Meal.entries.map { MealReminder(it, true, ReminderSchedule.defaultTime(it)) },
) {
    fun forMeal(meal: Meal): MealReminder =
        meals.firstOrNull { it.meal == meal } ?: MealReminder(meal, true, ReminderSchedule.defaultTime(meal))

    /** Reminders that should currently be scheduled. */
    val active: List<MealReminder> get() = if (enabled) meals.filter { it.enabled } else emptyList()

    fun isActive(meal: Meal): Boolean = enabled && forMeal(meal).enabled
}

object ReminderSchedule {

    fun defaultTime(meal: Meal): LocalTime = when (meal) {
        Meal.BREAKFAST -> LocalTime.of(9, 30)
        Meal.LUNCH -> LocalTime.of(13, 30)
        Meal.SNACKS -> LocalTime.of(17, 30)
        Meal.DINNER -> LocalTime.of(21, 0)
    }

    /** Time until the next [time] strictly after [now] (today if still ahead, otherwise tomorrow). */
    fun delayUntilNext(now: LocalDateTime, time: LocalTime): Duration {
        var next = now.toLocalDate().atTime(time)
        if (!next.isAfter(now)) next = next.plusDays(1)
        return Duration.between(now, next)
    }

    /** A reminder fires only when it is still switched on and nothing is logged for that meal today. */
    fun shouldNotify(settings: ReminderSettings, meal: Meal, mealHasEntriesToday: Boolean): Boolean =
        settings.isActive(meal) && !mealHasEntriesToday
}
