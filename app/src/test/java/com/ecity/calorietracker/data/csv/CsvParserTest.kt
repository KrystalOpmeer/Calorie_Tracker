package com.ecity.calorietracker.data.csv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CsvParserTest {

    @Test fun `plain fields`() {
        assertEquals(listOf(listOf("a", "b", "c")), CsvParser.parse("a,b,c\n"))
    }

    @Test fun `quoted field containing commas and brackets`() {
        val rows = CsvParser.parse("FOOD-001,Not published,Beverage,Tea / coffee,\"1 cup (150 ml, milk & sugar)\",75\n")
        assertEquals(listOf("FOOD-001", "Not published", "Beverage", "Tea / coffee", "1 cup (150 ml, milk & sugar)", "75"), rows.single())
    }

    @Test fun `doubled quotes inside quoted field`() {
        val rows = CsvParser.parse("\"He said \"\"hi\"\"\",x")
        assertEquals(listOf("He said \"hi\"", "x"), rows.single())
    }

    @Test fun `quoted field with newline`() {
        val rows = CsvParser.parse("\"line1\nline2\",b\r\nc,d\r\n")
        assertEquals(listOf(listOf("line1\nline2", "b"), listOf("c", "d")), rows)
    }

    @Test fun `empty fields and missing trailing newline`() {
        assertEquals(listOf(listOf("a", "", "c"), listOf("", "", "")), CsvParser.parse("a,,c\n,,"))
    }

    @Test fun `quoted last field followed by end of input`() {
        assertEquals(listOf(listOf("a", "b,c")), CsvParser.parse("a,\"b,c\""))
    }

    @Test fun `skips BOM and blank lines`() {
        assertEquals(listOf(listOf("h1", "h2"), listOf("1", "2")), CsvParser.parse("﻿h1,h2\n\n1,2\n"))
    }

    @Test fun `food csv maps rows and normalises search terms`() {
        val csv = """
            Food ID,Cuisine,Food Category,Food Name,Serving,Calories (kcal)
            FOOD-004,South Indian,Breakfast,"Mini Tiffin (idli, medu vada, pongal, rava kesari, mini dosa)",1 platter,550
            FOOD-010,Kerala,Bread,Kerala Porotta,1 piece,180.6
            FOOD-011,Kerala,Bread,Broken row,1 piece
        """.trimIndent()
        val foods = FoodCsv.read(csv.reader())
        assertEquals(2, foods.size)
        assertEquals("Mini Tiffin (idli, medu vada, pongal, rava kesari, mini dosa)", foods[0].name)
        assertEquals("1 platter", foods[0].servingLabel)
        assertEquals(550, foods[0].kcalPerServing)
        assertEquals("kerala parotta", foods[1].searchTerms)
        assertEquals(181, foods[1].kcalPerServing)
    }

    @Test fun `food row with non numeric calories is rejected`() {
        assertNull(FoodCsv.toFood(listOf("FOOD-1", "c", "cat", "n", "s", "abc")))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `wrong header is rejected`() {
        FoodCsv.read("id,name\n1,x\n".reader())
    }
}
