package com.ecity.calorietracker.testutil

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.room.Room
import com.ecity.calorietracker.data.local.AppDatabase
import com.ecity.calorietracker.data.local.dao.FavouriteDao
import com.ecity.calorietracker.data.local.dao.FoodDao
import com.ecity.calorietracker.data.local.dao.LogDao
import com.ecity.calorietracker.data.local.dao.WeightDao
import com.ecity.calorietracker.data.seed.CatalogSource
import com.ecity.calorietracker.di.CatalogModule
import com.ecity.calorietracker.di.DataModule
import com.ecity.calorietracker.di.IoDispatcher
import dagger.Module
import dagger.Provides
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.hilt.testing.TestInstallIn
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.File
import java.nio.file.Files
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import javax.inject.Singleton

/**
 * Replaces the production data bindings in Hilt UI tests: in-memory Room, a throwaway
 * DataStore, a clock fixed at Monday 2026-12-07 09:00 IST, and the small sample catalogue.
 */
@Module
@TestInstallIn(components = [SingletonComponent::class], replaces = [DataModule::class, CatalogModule::class])
object TestDataModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()

    @Provides fun provideFoodDao(db: AppDatabase): FoodDao = db.foodDao()
    @Provides fun provideLogDao(db: AppDatabase): LogDao = db.logDao()
    @Provides fun provideFavouriteDao(db: AppDatabase): FavouriteDao = db.favouriteDao()
    @Provides fun provideWeightDao(db: AppDatabase): WeightDao = db.weightDao()

    @Provides
    @Singleton
    fun provideDataStore(): DataStore<Preferences> {
        val dir: File = Files.createTempDirectory("ecity-ui-test").toFile().apply { deleteOnExit() }
        return PreferenceDataStoreFactory.create(scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)) {
            File(dir, "settings.preferences_pb")
        }
    }

    @Provides
    fun provideClock(): Clock = Clock.fixed(Instant.parse("2026-12-07T03:30:00Z"), ZoneId.of("Asia/Kolkata"))

    @Provides
    @IoDispatcher
    fun provideIoDispatcher(): CoroutineDispatcher = Dispatchers.IO

    @Provides
    @Singleton
    fun provideCatalogSource(): CatalogSource = StringCatalogSource(SAMPLE_CSV)
}
