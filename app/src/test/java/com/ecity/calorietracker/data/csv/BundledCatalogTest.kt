package com.ecity.calorietracker.data.csv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Parses the real bundled catalogue (unit tests run with the module directory as working dir). */
class BundledCatalogTest {

    private val foods by lazy { File("src/main/assets/foods.csv").bufferedReader().use { FoodCsv.read(it) } }

    @Test fun `every row of the bundled csv parses`() {
        assertEquals(5413, foods.size)
        assertEquals(foods.size, foods.map { it.id }.toSet().size)
        assertTrue(foods.all { it.name.isNotBlank() && it.searchTerms.isNotBlank() && it.kcalPerServing >= 0 })
    }

    @Test fun `quoted serving label survives`() {
        val tea = foods.first { it.id == "FOOD-001" }
        assertEquals("1 cup (150 ml, milk & sugar)", tea.servingLabel)
        assertEquals(75, tea.kcalPerServing)
    }
}
