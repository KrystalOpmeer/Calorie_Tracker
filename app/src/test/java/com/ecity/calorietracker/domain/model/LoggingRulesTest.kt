package com.ecity.calorietracker.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

class LoggingRulesTest {

    @Test fun `default meal by time of day`() {
        assertEquals(Meal.BREAKFAST, Meal.defaultFor(LocalTime.of(0, 0)))
        assertEquals(Meal.BREAKFAST, Meal.defaultFor(LocalTime.of(10, 59)))
        assertEquals(Meal.LUNCH, Meal.defaultFor(LocalTime.of(11, 0)))
        assertEquals(Meal.LUNCH, Meal.defaultFor(LocalTime.of(15, 59)))
        assertEquals(Meal.SNACKS, Meal.defaultFor(LocalTime.of(16, 0)))
        assertEquals(Meal.SNACKS, Meal.defaultFor(LocalTime.of(18, 59)))
        assertEquals(Meal.DINNER, Meal.defaultFor(LocalTime.of(19, 0)))
        assertEquals(Meal.DINNER, Meal.defaultFor(LocalTime.of(23, 59)))
    }

    @Test fun `kcal is rounded kcalPerServing times servings`() {
        assertEquals(102, Servings.kcalFor(102, 1.0))
        assertEquals(153, Servings.kcalFor(102, 1.5))
        assertEquals(38, Servings.kcalFor(75, 0.5)) // 37.5 rounds half up
        assertEquals(0, Servings.kcalFor(0, 3.0))
    }

    @Test fun `stepper moves in halves and respects bounds`() {
        assertEquals(1.5, Servings.increment(1.0), 0.0)
        assertEquals(0.5, Servings.decrement(1.0), 0.0)
        assertEquals(0.5, Servings.decrement(0.5), 0.0)
        assertEquals(Servings.MAX, Servings.increment(Servings.MAX), 0.0)
    }

    @Test fun `sanitize snaps and clamps`() {
        assertEquals(0.5, Servings.sanitize(0.0), 0.0)
        assertEquals(1.5, Servings.sanitize(1.4), 0.0)
        assertEquals(20.0, Servings.sanitize(99.0), 0.0)
        assertEquals(1.0, Servings.sanitize(Double.NaN), 0.0)
    }

    @Test fun `servings format`() {
        assertEquals("1", Servings.format(1.0))
        assertEquals("0.5", Servings.format(0.5))
        assertEquals("2.5", Servings.format(2.5))
    }

    @Test fun `day summary remaining and over`() {
        val under = DaySummary(mapOf(Meal.BREAKFAST to 322, Meal.LUNCH to 520), 2000)
        assertEquals(842, under.eatenKcal)
        assertEquals(1158, under.remainingKcal)
        assertFalse(under.isOver)
        assertEquals(0, under.totalFor(Meal.DINNER))

        val over = DaySummary(mapOf(Meal.DINNER to 2100), 2000)
        assertEquals(-100, over.remainingKcal)
        assertTrue(over.isOver)
        assertEquals(1.05f, over.progress, 0.0001f)
    }
}
