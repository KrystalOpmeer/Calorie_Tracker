package com.ecity.calorietracker.domain.export

import com.ecity.calorietracker.domain.model.Meal
import org.junit.Assert.assertEquals
import org.junit.Test

class LogCsvWriterTest {

    @Test fun `header only when there are no rows`() {
        assertEquals("date,meal,food_id,food_name,servings,kcal\r\n", LogCsvWriter.write(emptyList()))
    }

    @Test fun `plain rows are written unquoted`() {
        val csv = LogCsvWriter.write(
            listOf(
                ExportRow("2026-12-07", Meal.BREAKFAST, "FOOD-003", "Idli", 2.0, 204),
                ExportRow("2026-12-07", Meal.SNACKS, "FOOD-001", "Tea", 1.5, 113),
            ),
        )
        assertEquals(
            "date,meal,food_id,food_name,servings,kcal\r\n" +
                "2026-12-07,breakfast,FOOD-003,Idli,2,204\r\n" +
                "2026-12-07,snacks,FOOD-001,Tea,1.5,113\r\n",
            csv,
        )
    }

    @Test fun `fields with commas quotes or newlines are quoted`() {
        assertEquals("\"Mini Tiffin (idli, vada)\"", LogCsvWriter.escape("Mini Tiffin (idli, vada)"))
        assertEquals("\"Amma's \"\"special\"\" dosa\"", LogCsvWriter.escape("Amma's \"special\" dosa"))
        assertEquals("\"two\nlines\"", LogCsvWriter.escape("two\nlines"))
        assertEquals("Tea / coffee", LogCsvWriter.escape("Tea / coffee"))
    }

    @Test fun `formula-like food names are neutralised`() {
        assertEquals("'=HYPERLINK(1)", LogCsvWriter.neutraliseFormula("=HYPERLINK(1)"))
        assertEquals("'+91 snack", LogCsvWriter.neutraliseFormula("+91 snack"))
        assertEquals("'@home curry", LogCsvWriter.neutraliseFormula("@home curry"))
        assertEquals("Dosa", LogCsvWriter.neutraliseFormula("Dosa"))
        assertEquals("", LogCsvWriter.neutraliseFormula(""))
    }

    @Test fun `servings are locale independent without trailing zeros`() {
        assertEquals("1", LogCsvWriter.formatServings(1.0))
        assertEquals("0.5", LogCsvWriter.formatServings(0.5))
        assertEquals("20", LogCsvWriter.formatServings(20.0))
        assertEquals("2.5", LogCsvWriter.formatServings(2.5))
    }

    @Test fun `a formula name with a comma is both neutralised and quoted`() {
        val csv = LogCsvWriter.write(listOf(ExportRow("2026-12-07", Meal.DINNER, "CUSTOM-0001", "=1+1,x", 1.0, 100)))
        assertEquals("2026-12-07,dinner,CUSTOM-0001,\"'=1+1,x\",1,100\r\n", csv.lines()[1] + "\r\n")
    }
}
