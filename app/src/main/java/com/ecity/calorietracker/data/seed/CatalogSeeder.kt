package com.ecity.calorietracker.data.seed

import com.ecity.calorietracker.data.csv.FoodCsv
import com.ecity.calorietracker.data.local.dao.FoodDao
import com.ecity.calorietracker.data.repository.ProfileRepository
import com.ecity.calorietracker.di.IoDispatcher
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Loads the bundled CSV into the `food` table when the stored catalogVersion is older than
 * the bundled one (first launch, or an app update with a newer CSV). Only catalogue rows are
 * replaced; log entries, favourites, weights and custom foods are left untouched.
 */
@Singleton
class CatalogSeeder @Inject constructor(
    private val source: CatalogSource,
    private val foodDao: FoodDao,
    private val profileRepository: ProfileRepository,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {
    private val mutex = Mutex()

    /** @return true if the catalogue was (re)seeded, false if it was already current. */
    suspend fun seedIfNeeded(): Boolean = mutex.withLock {
        withContext(ioDispatcher) {
            val stored = profileRepository.catalogVersion.first()
            if (stored >= source.version && foodDao.catalogCount() > 0) return@withContext false
            val foods = source.open().use { FoodCsv.read(it) }
            check(foods.isNotEmpty()) { "Bundled food catalogue is empty" }
            foodDao.replaceCatalog(foods)
            profileRepository.setCatalogVersion(source.version)
            true
        }
    }
}
