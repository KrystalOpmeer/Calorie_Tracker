package com.ecity.calorietracker.data.csv

import com.ecity.calorietracker.data.local.entity.FoodEntity
import com.ecity.calorietracker.domain.search.SearchNormalizer
import java.io.Reader
import kotlin.math.roundToInt

/** Maps rows of the bundled `foods.csv` to [FoodEntity] rows. */
object FoodCsv {

    private val EXPECTED_HEADER = listOf(
        "Food ID", "Cuisine", "Food Category", "Food Name", "Serving", "Calories (kcal)",
    )

    /**
     * Reads every catalogue food from [reader]. The first record must be the header.
     * Malformed rows (wrong column count, blank id/name, unparsable calories) are skipped.
     */
    fun read(reader: Reader): List<FoodEntity> {
        val records = CsvParser.parse(reader).iterator()
        require(records.hasNext()) { "foods.csv is empty" }
        val header = records.next().map { it.trim() }
        require(header == EXPECTED_HEADER) { "Unexpected foods.csv header: $header" }
        val foods = ArrayList<FoodEntity>(6000)
        records.forEach { row -> toFood(row)?.let(foods::add) }
        return foods
    }

    fun toFood(row: List<String>): FoodEntity? {
        if (row.size != 6) return null
        val (id, cuisine, category, name, serving) = row.map { it.trim() }
        val kcal = row[5].trim().toDoubleOrNull()?.roundToInt() ?: return null
        if (id.isEmpty() || name.isEmpty() || kcal < 0) return null
        return FoodEntity(
            id = id,
            name = name,
            cuisine = cuisine,
            category = category,
            servingLabel = serving,
            kcalPerServing = kcal,
            isCustom = false,
            searchTerms = SearchNormalizer.normalize(name),
        )
    }
}
