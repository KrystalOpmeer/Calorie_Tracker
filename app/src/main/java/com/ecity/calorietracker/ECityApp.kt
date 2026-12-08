package com.ecity.calorietracker

import android.app.Application
import com.ecity.calorietracker.data.reminder.ReminderNotifier
import com.ecity.calorietracker.data.reminder.ReminderScheduler
import com.ecity.calorietracker.data.repository.ProfileRepository
import com.ecity.calorietracker.data.seed.SeedCatalogWorker
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectIndexed
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class ECityApp : Application() {

    @Inject lateinit var profileRepository: ProfileRepository
    @Inject lateinit var reminderScheduler: ReminderScheduler
    @Inject lateinit var reminderNotifier: ReminderNotifier

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        // Seeds the food catalogue on first launch, or re-seeds it after an update that ships a
        // newer foods.csv. The worker returns immediately when the catalogue is already current.
        SeedCatalogWorker.enqueue(this)

        reminderNotifier.createChannel()
        // Keep reminder jobs in step with settings: on start only fill gaps (KEEP), so a reminder
        // that launched this process is not cancelled; after a settings change, reschedule.
        appScope.launch {
            profileRepository.reminderSettings.collectIndexed { index, settings ->
                reminderScheduler.sync(settings, replace = index > 0)
            }
        }
    }
}
