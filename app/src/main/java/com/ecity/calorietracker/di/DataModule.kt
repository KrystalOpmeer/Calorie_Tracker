package com.ecity.calorietracker.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import com.ecity.calorietracker.data.local.AppDatabase
import com.ecity.calorietracker.data.local.dao.FavouriteDao
import com.ecity.calorietracker.data.local.dao.FoodDao
import com.ecity.calorietracker.data.local.dao.LogDao
import com.ecity.calorietracker.data.local.dao.WeightDao
import com.ecity.calorietracker.data.seed.AssetCatalogSource
import com.ecity.calorietracker.data.seed.CatalogSource
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import java.time.Clock
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DataModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, AppDatabase.NAME).build()

    @Provides fun provideFoodDao(db: AppDatabase): FoodDao = db.foodDao()
    @Provides fun provideLogDao(db: AppDatabase): LogDao = db.logDao()
    @Provides fun provideFavouriteDao(db: AppDatabase): FavouriteDao = db.favouriteDao()
    @Provides fun provideWeightDao(db: AppDatabase): WeightDao = db.weightDao()

    @Provides
    @Singleton
    fun providePreferencesDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create { context.preferencesDataStoreFile("settings") }

    @Provides
    fun provideClock(): Clock = Clock.systemDefaultZone()

    @Provides
    @IoDispatcher
    fun provideIoDispatcher(): CoroutineDispatcher = Dispatchers.IO
}

@Module
@InstallIn(SingletonComponent::class)
abstract class CatalogModule {
    @Binds
    abstract fun bindCatalogSource(impl: AssetCatalogSource): CatalogSource
}
