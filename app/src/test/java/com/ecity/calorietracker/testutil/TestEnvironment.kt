package com.ecity.calorietracker.testutil

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.ecity.calorietracker.data.local.AppDatabase
import com.ecity.calorietracker.data.repository.FoodRepository
import com.ecity.calorietracker.data.repository.LogRepository
import com.ecity.calorietracker.data.repository.ProfileRepository
import com.ecity.calorietracker.data.seed.CatalogSeeder
import com.ecity.calorietracker.data.seed.CatalogSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import java.io.File
import java.io.Reader
import java.nio.file.Files
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/** A catalogue backed by an in-memory CSV string. */
class StringCatalogSource(var csv: String, override var version: Int = 1) : CatalogSource {
    override fun open(): Reader = csv.reader()
}

/** In-memory Room database plus a throwaway DataStore, wired the way Hilt wires production. */
class TestEnvironment(csv: String) {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val dir: File = Files.createTempDirectory("ecity-test").toFile()

    /** Fixed clock: 2026-12-07 09:00 IST; advance with [tick]. */
    var clock: Clock = Clock.fixed(Instant.parse("2026-12-07T03:30:00Z"), ZoneId.of("Asia/Kolkata"))
        private set
    private val clockProxy = object : Clock() {
        override fun getZone(): ZoneId = clock.zone
        override fun withZone(zone: ZoneId?): Clock = clock.withZone(zone)
        override fun instant(): Instant = clock.instant()
    }

    fun tick(millis: Long = 1_000) {
        clock = Clock.offset(clock, Duration.ofMillis(millis))
    }

    val db: AppDatabase = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    val source = StringCatalogSource(csv)
    val profileRepository = ProfileRepository(
        PreferenceDataStoreFactory.create(scope = scope) { File(dir, "test.preferences_pb") },
        clockProxy,
    )
    val seeder = CatalogSeeder(source, db.foodDao(), profileRepository, Dispatchers.IO)
    val foodRepository = FoodRepository(db.foodDao(), db.favouriteDao(), profileRepository, source, Dispatchers.IO)
    val logRepository = LogRepository(db.logDao(), db.foodDao(), db.weightDao(), clockProxy, Dispatchers.IO)

    fun close() {
        db.close()
        scope.cancel()
        dir.deleteRecursively()
    }
}

const val SAMPLE_CSV = """Food ID,Cuisine,Food Category,Food Name,Serving,Calories (kcal)
FOOD-001,Not published,Beverage,Tea / coffee,"1 cup (150 ml, milk & sugar)",75
FOOD-003,South Indian,Breakfast,Idli,2 pieces,102
FOOD-004,South Indian,Breakfast,"Mini Tiffin (idli, medu vada, pongal, rava kesari, mini dosa)",1 platter,550
FOOD-072,South Indian (Karnataka),Breakfast,Ghee Podi Masala Dosa,1 dosa,350
FOOD-078,South Indian (Karnataka),Breakfast,Masala Dosa,1 dosa (150 g),220
FOOD-090,Kerala,Bread,Kerala Porotta,1 piece,180
FOOD-120,North Indian,Curry,Aloo Gobhi,1 bowl,160
FOOD-440,Not published,Grains,Mysore Masala Dosa,1 dosa (160 g),368
FOOD-441,Not published,Grains,Masala Dosa Batter,100 g,140
FOOD-500,Not published,Dal,Daal Tadka,1 bowl,190
FOOD-600,Not published,Non-veg,Chicken Biriyani,1 plate,520
"""
