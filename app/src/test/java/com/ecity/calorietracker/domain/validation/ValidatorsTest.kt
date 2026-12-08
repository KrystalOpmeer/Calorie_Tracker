package com.ecity.calorietracker.domain.validation

import com.ecity.calorietracker.domain.model.ActivityLevel
import com.ecity.calorietracker.domain.model.Goal
import com.ecity.calorietracker.domain.model.Pace
import com.ecity.calorietracker.domain.model.Sex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ValidatorsTest {

    private fun body(
        sex: Sex? = Sex.FEMALE, year: String = "1995", height: String = "162", weight: String = "58,5",
        activity: ActivityLevel? = ActivityLevel.LIGHT, goal: Goal? = Goal.LOSE,
    ) = BodyDetailsValidator.validate("  Priya ", sex, year, height, weight, activity, goal, Pace.QUARTER, 2026)

    @Test fun `valid body details parse comma decimals and trim name`() {
        val v = body() as BodyValidation.Valid
        assertEquals("Priya", v.details.name)
        assertEquals(58.5, v.details.weightKg, 0.0)
        assertEquals(1995, v.details.birthYear)
    }

    @Test fun `every missing or out-of-range body field is reported`() {
        val v = body(sex = null, year = "2020", height = "90", weight = "", activity = null, goal = null) as BodyValidation.Invalid
        assertEquals(BodyField.entries.toSet(), v.errors)
    }

    @Test fun `age bounds 13 to 100`() {
        assertTrue(body(year = "2013") is BodyValidation.Valid)
        assertTrue(body(year = "2014") is BodyValidation.Invalid)
        assertTrue(body(year = "1926") is BodyValidation.Valid)
        assertTrue(body(year = "1925") is BodyValidation.Invalid)
    }

    @Test fun `custom food requires all fields`() {
        assertEquals(CustomFoodField.entries.toSet(), CustomFoodValidator.validate(" ", "", "", null))
        assertTrue(CustomFoodValidator.validate("Canteen thali", "1 plate", "650", "Lunch / dinner").isEmpty())
    }

    @Test fun `custom food kcal must be 1 to 3000`() {
        assertEquals(setOf(CustomFoodField.KCAL), CustomFoodValidator.validate("A", "1", "0", "Other"))
        assertTrue(CustomFoodValidator.validate("A", "1", "1", "Other").isEmpty())
        assertTrue(CustomFoodValidator.validate("A", "1", "3000", "Other").isEmpty())
        assertEquals(setOf(CustomFoodField.KCAL), CustomFoodValidator.validate("A", "1", "3001", "Other"))
        assertEquals(setOf(CustomFoodField.KCAL), CustomFoodValidator.validate("A", "1", "12.5", "Other"))
    }

    @Test fun `manual target range`() {
        assertEquals(1800, ManualTargetValidator.parse(" 1800 "))
        assertNull(ManualTargetValidator.parse("999"))
        assertNull(ManualTargetValidator.parse("abc"))
    }
}
