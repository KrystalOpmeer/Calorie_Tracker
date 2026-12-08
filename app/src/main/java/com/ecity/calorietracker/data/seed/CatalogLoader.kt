package com.ecity.calorietracker.data.seed

import android.content.Context
import com.ecity.calorietracker.data.repository.ProfileRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** Lets the UI retry loading the food catalogue after it failed, without touching WorkManager itself. */
class CatalogLoader @Inject constructor(
    @ApplicationContext private val context: Context,
    private val profileRepository: ProfileRepository,
) {
    suspend fun retry() {
        profileRepository.setCatalogLoadFailed(false)
        SeedCatalogWorker.enqueue(context)
    }
}
