package com.ecity.calorietracker.data.seed

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/** One-time background job that seeds or upgrades the food catalogue. */
class SeedCatalogWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface SeederEntryPoint {
        fun catalogSeeder(): CatalogSeeder
        fun profileRepository(): com.ecity.calorietracker.data.repository.ProfileRepository
    }

    override suspend fun doWork(): Result {
        val deps = EntryPointAccessors.fromApplication(applicationContext, SeederEntryPoint::class.java)
        return try {
            deps.catalogSeeder().seedIfNeeded()
            deps.profileRepository().setCatalogLoadFailed(false)
            Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "Catalogue seeding failed", e)
            if (runAttemptCount < MAX_ATTEMPTS) {
                Result.retry()
            } else {
                // Lets the search screen show an error with a Retry button instead of spinning forever.
                deps.profileRepository().setCatalogLoadFailed(true)
                Result.failure()
            }
        }
    }

    companion object {
        private const val TAG = "SeedCatalogWorker"
        private const val UNIQUE_NAME = "seed-food-catalog"
        private const val MAX_ATTEMPTS = 3

        /** Enqueues the seeding job; a no-op if one is already pending or running. */
        fun enqueue(context: Context) {
            WorkManager.getInstance(context).enqueueUniqueWork(
                UNIQUE_NAME,
                ExistingWorkPolicy.KEEP,
                OneTimeWorkRequestBuilder<SeedCatalogWorker>().build(),
            )
        }
    }
}
