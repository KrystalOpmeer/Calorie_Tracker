package com.ecity.calorietracker.data.reminder

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.ecity.calorietracker.data.repository.LogRepository
import com.ecity.calorietracker.data.repository.ProfileRepository
import com.ecity.calorietracker.domain.model.Meal
import com.ecity.calorietracker.domain.reminder.ReminderSchedule
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first
import java.time.Clock
import java.time.LocalDate

/** Fires at a meal's reminder time: notifies if nothing is logged for it today, then queues tomorrow. */
class ReminderWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface ReminderEntryPoint {
        fun profileRepository(): ProfileRepository
        fun logRepository(): LogRepository
        fun notifier(): ReminderNotifier
        fun scheduler(): ReminderScheduler
        fun clock(): Clock
    }

    override suspend fun doWork(): Result {
        val meal = Meal.entries.firstOrNull { it.name == inputData.getString(KEY_MEAL) } ?: return Result.failure()
        val deps = EntryPointAccessors.fromApplication(applicationContext, ReminderEntryPoint::class.java)
        val settings = deps.profileRepository().reminderSettings.first()
        // Switched off since this was scheduled: stop the chain.
        if (!settings.isActive(meal)) return Result.success()

        val logged = deps.logRepository().hasEntries(LocalDate.now(deps.clock()), meal)
        if (ReminderSchedule.shouldNotify(settings, meal, logged)) deps.notifier().show(meal)
        deps.scheduler().scheduleNext(meal, settings.forMeal(meal).time)
        return Result.success()
    }

    companion object {
        const val KEY_MEAL = "meal"
    }
}
