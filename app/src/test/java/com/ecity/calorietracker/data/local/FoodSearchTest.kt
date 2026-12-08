package com.ecity.calorietracker.data.local

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ecity.calorietracker.data.local.entity.LogEntryEntity
import com.ecity.calorietracker.domain.model.Meal
import com.ecity.calorietracker.testutil.SAMPLE_CSV
import com.ecity.calorietracker.testutil.TestEnvironment
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FoodSearchTest {

    private lateinit var env: TestEnvironment

    @Before fun setUp() {
        env = TestEnvironment(SAMPLE_CSV)
    }

    @After fun tearDown() = env.close()

    private fun names(query: String, category: String? = null) =
        runBlocking { env.foodRepository.search(query, category).map { it.name } }

    @Test fun `seeding then searching masa do returns Masala Dosa first`() = runBlocking {
        assertFalse(env.foodRepository.isCatalogReady.first())
        assertTrue(env.seeder.seedIfNeeded())
        assertTrue(env.foodRepository.isCatalogReady.first())

        val results = names("masa do")
        assertEquals("Masala Dosa", results.first())
        assertTrue(results.containsAll(listOf("Ghee Podi Masala Dosa", "Mysore Masala Dosa", "Masala Dosa Batter")))
    }

    @Test fun `seeding is skipped when catalogue is current`() = runBlocking {
        assertTrue(env.seeder.seedIfNeeded())
        assertFalse(env.seeder.seedIfNeeded())
        assertEquals(11, env.db.foodDao().catalogCount())
    }

    @Test fun `spelling variants find the same food`() = runBlocking {
        env.seeder.seedIfNeeded()
        assertEquals("Idli", names("idly").first())
        assertEquals("Kerala Porotta", names("parotta").single())
        assertEquals("Kerala Porotta", names("porota").single())
        assertEquals("Aloo Gobhi", names("gobi").single())
        assertEquals("Daal Tadka", names("dal").single())
        assertEquals("Chicken Biriyani", names("biryani").single())
    }

    @Test fun `quoted names are searchable`() = runBlocking {
        env.seeder.seedIfNeeded()
        assertEquals("Mini Tiffin (idli, medu vada, pongal, rava kesari, mini dosa)", names("pongal").single())
        assertEquals("Tea / coffee", names("coffee").single())
    }

    @Test fun `ranking - exact, then logged before, then prefix, then curated boost`() = runBlocking {
        env.seeder.seedIfNeeded()
        // Before any logs: exact match first, then names starting with the query ("Masala Dosa Batter"),
        // then curated (<= 435) "Ghee Podi Masala Dosa" ahead of non-curated "Mysore Masala Dosa".
        assertEquals(
            listOf("Masala Dosa", "Masala Dosa Batter", "Ghee Podi Masala Dosa", "Mysore Masala Dosa"),
            names("masala dosa"),
        )

        // Log Mysore Masala Dosa twice and Ghee Podi once: logged foods jump above prefix matches.
        val log = env.db.logDao()
        log.insert(entry("FOOD-440", "Mysore Masala Dosa", 1))
        log.insert(entry("FOOD-440", "Mysore Masala Dosa", 2))
        log.insert(entry("FOOD-072", "Ghee Podi Masala Dosa", 3))
        assertEquals(
            listOf("Masala Dosa", "Mysore Masala Dosa", "Ghee Podi Masala Dosa", "Masala Dosa Batter"),
            names("masala dosa"),
        )
    }

    @Test fun `category filter and blank query`() = runBlocking {
        env.seeder.seedIfNeeded()
        assertEquals(listOf("Masala Dosa Batter", "Mysore Masala Dosa"), names("dosa", category = "Grains"))
        assertTrue(names("   ").isEmpty())
        assertTrue(names("zzzz").isEmpty())
    }

    @Test fun `reseed with newer catalogue keeps logs, favourites and custom foods`() = runBlocking {
        env.seeder.seedIfNeeded()
        val custom = env.foodRepository.addCustomFood("Canteen Masala Dosa", "1 plate", 300, "Breakfast")
        assertEquals("CUSTOM-0001", custom.id)
        env.foodRepository.setFavourite("FOOD-003", true)
        env.db.logDao().insert(entry("FOOD-003", "Idli", 1))

        // New app version ships a CSV where Idli changed and Chicken Biriyani was removed.
        env.source.csv = SAMPLE_CSV.replace("FOOD-003,South Indian,Breakfast,Idli,2 pieces,102", "FOOD-003,South Indian,Breakfast,Idli,2 pieces,110")
            .lines().filterNot { it.startsWith("FOOD-600") }.joinToString("\n")
        env.source.version = 2
        assertFalse(env.foodRepository.isCatalogReady.first())
        assertTrue(env.seeder.seedIfNeeded())

        assertEquals(10, env.db.foodDao().catalogCount())
        assertEquals(110, env.db.foodDao().getById("FOOD-003")?.kcalPerServing)
        assertTrue(names("biryani").isEmpty())
        // Custom food survives and is still in the FTS index.
        assertEquals("Canteen Masala Dosa", names("canteen").single())
        assertEquals(listOf("FOOD-003"), env.foodRepository.observeFavourites().first().map { it.id })
        assertEquals(1, env.db.logDao().all().size)
        assertEquals(2, env.profileRepository.catalogVersion.first())
    }

    @Test fun `custom food ids increment`() = runBlocking {
        val a = env.foodRepository.addCustomFood("A", "1", 10, "Snacks")
        val b = env.foodRepository.addCustomFood("B", "1", 10, "Snacks")
        assertEquals("CUSTOM-0001", a.id)
        assertEquals("CUSTOM-0002", b.id)
    }

    private fun entry(foodId: String, name: String, createdAt: Long) = LogEntryEntity(
        date = "2026-12-07", meal = Meal.BREAKFAST, foodId = foodId, foodName = name,
        servings = 1.0, kcal = 100, createdAt = createdAt,
    )
}
