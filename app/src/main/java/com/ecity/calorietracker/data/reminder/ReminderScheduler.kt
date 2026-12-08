package com.ecity.calorietracker.data.reminder

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.ecity.calorietracker.domain.model.Meal
import com.ecity.calorietracker.domain.reminder.ReminderSchedule
import com.ecity.calorietracker.domain.reminder.ReminderSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Clock
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Keeps one unique one-time job per meal, each due at that meal's next reminder time.
 * When a job runs it schedules the following day's (see [ReminderWorker]).
 */
@Singleton
class ReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val clock: Clock,
) {
    private val workManager get() = WorkManager.getInstance(context)

    /**
     * Brings scheduled work in line with [settings]. With [replace] false (app start) existing
     * jobs are left alone, so a reminder that started the app process is not cancelled; with
     * [replace] true (the user changed a setting) jobs are rescheduled at the new times.
     */
    fun sync(settings: ReminderSettings, replace: Boolean) {
        Meal.entries.forEach { meal ->
            val reminder = settings.forMeal(meal)
            if (settings.isActive(meal)) {
                workManager.enqueueUniqueWork(
                    uniqueName(meal),
                    if (replace) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP,
                    request(meal, reminder.time),
                )
            } else {
                workManager.cancelUniqueWork(uniqueName(meal))
            }
        }
    }

    /** Called from a running reminder: queues tomorrow's after the current one finishes. */
    fun scheduleNext(meal: Meal, time: LocalTime) {
        workManager.enqueueUniqueWork(uniqueName(meal), ExistingWorkPolicy.APPEND_OR_REPLACE, request(meal, time))
    }

    private fun request(meal: Meal, time: LocalTime): OneTimeWorkRequest {
        val delay = ReminderSchedule.delayUntilNext(LocalDateTime.now(clock), time)
        return OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delay.toMillis(), TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(ReminderWorker.KEY_MEAL to meal.name))
            .addTag(TAG)
            .build()
    }

    companion object {
        const val TAG = "meal-reminder"
        fun uniqueName(meal: Meal) = "reminder-${meal.name.lowercase()}"
    }
}
