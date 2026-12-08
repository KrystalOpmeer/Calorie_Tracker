package com.ecity.calorietracker.domain.target

import com.ecity.calorietracker.domain.model.ActivityLevel
import com.ecity.calorietracker.domain.model.BodyDetails
import com.ecity.calorietracker.domain.model.Goal
import com.ecity.calorietracker.domain.model.Pace
import com.ecity.calorietracker.domain.model.Sex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Hand-worked examples. Each comment shows the arithmetic:
 * BMR = 10w + 6.25h − 5a + s; maintenance = BMR × factor; target = round10(maintenance ± adj), floored.
 */
class TargetCalculatorTest {

    @Test fun `male 30y 175cm 75kg moderate, lose 0_5 kg per week`() {
        // BMR = 750 + 1093.75 − 150 + 5 = 1698.75
        // maintenance = 1698.75 × 1.55 = 2633.0625; − 550 = 2083.06 → 2080
        val r = TargetCalculator.calculate(Sex.MALE, 30, 175.0, 75.0, ActivityLevel.MODERATE, Goal.LOSE, Pace.HALF)
        assertEquals(1698.75, r.bmr, 1e-9)
        assertEquals(2633.0625, r.maintenance, 1e-9)
        assertEquals(-550, r.adjustment)
        assertEquals(2080, r.calculated)
        assertEquals(2080, r.target)
        assertFalse(r.floorApplied)
    }

    @Test fun `female 35y 165cm 68kg light, maintain`() {
        // BMR = 680 + 1031.25 − 175 − 161 = 1375.25; × 1.375 = 1890.97 → 1890
        val r = TargetCalculator.calculate(Sex.FEMALE, 35, 165.0, 68.0, ActivityLevel.LIGHT, Goal.MAINTAIN, Pace.HALF)
        assertEquals(1375.25, r.bmr, 1e-9)
        assertEquals(0, r.adjustment)
        assertEquals(1890, r.target)
    }

    @Test fun `male 45y 180cm 90kg very active, gain 0_25 kg per week`() {
        // BMR = 900 + 1125 − 225 + 5 = 1805; × 1.725 = 3113.625; + 275 = 3388.6 → 3390
        val r = TargetCalculator.calculate(Sex.MALE, 45, 180.0, 90.0, ActivityLevel.VERY_ACTIVE, Goal.GAIN, Pace.QUARTER)
        assertEquals(1805.0, r.bmr, 1e-9)
        assertEquals(275, r.adjustment)
        assertEquals(3390, r.target)
    }

    @Test fun `female 26y 158cm 62kg sedentary, lose 0_25 kg per week`() {
        // BMR = 620 + 987.5 − 130 − 161 = 1316.5; × 1.2 = 1579.8; − 275 = 1304.8 → 1300 (above floor)
        val r = TargetCalculator.calculate(Sex.FEMALE, 26, 158.0, 62.0, ActivityLevel.SEDENTARY, Goal.LOSE, Pace.QUARTER)
        assertEquals(1300, r.target)
        assertFalse(r.floorApplied)
    }

    @Test fun `female floor of 1200 applies and is reported`() {
        // BMR = 550 + 1000 − 140 − 161 = 1249; × 1.2 = 1498.8; − 550 = 948.8 → 950 → floor 1200
        val r = TargetCalculator.calculate(Sex.FEMALE, 28, 160.0, 55.0, ActivityLevel.SEDENTARY, Goal.LOSE, Pace.HALF)
        assertEquals(950, r.calculated)
        assertEquals(1200, r.floor)
        assertEquals(1200, r.target)
        assertTrue(r.floorApplied)
    }

    @Test fun `male floor of 1500 applies and is reported`() {
        // BMR = 450 + 937.5 − 300 + 5 = 1092.5; × 1.2 = 1311; − 550 = 761 → 760 → floor 1500
        val r = TargetCalculator.calculate(Sex.MALE, 60, 150.0, 45.0, ActivityLevel.SEDENTARY, Goal.LOSE, Pace.HALF)
        assertEquals(760, r.calculated)
        assertEquals(1500, r.target)
        assertTrue(r.floorApplied)
    }

    @Test fun `male result just above the female floor still gets the male floor`() {
        // BMR = 550 + 1000 − 175 + 5 = 1380; × 1.2 = 1656; − 275 = 1381 → 1380 < 1500 → 1500
        val r = TargetCalculator.calculate(Sex.MALE, 35, 160.0, 55.0, ActivityLevel.SEDENTARY, Goal.LOSE, Pace.QUARTER)
        assertEquals(1380, r.calculated)
        assertEquals(1500, r.target)
    }

    @Test fun `rounds to nearest 10 with halves up`() {
        assertEquals(2080, TargetCalculator.roundToNearest10(2083.06))
        assertEquals(2090, TargetCalculator.roundToNearest10(2085.0))
        assertEquals(2080, TargetCalculator.roundToNearest10(2084.99))
        assertEquals(1890, TargetCalculator.roundToNearest10(1890.97 - 1.0))
    }

    @Test fun `age comes from current year minus birth year`() {
        val details = BodyDetails("A", Sex.MALE, 1996, 175.0, 75.0, ActivityLevel.MODERATE, Goal.LOSE, Pace.HALF)
        val r = TargetCalculator.calculate(details, currentYear = 2026)
        assertEquals(30, r.age)
        assertEquals(2080, r.target)
    }

    @Test fun `recalculation is offered only beyond 2 kg`() {
        assertFalse(TargetCalculator.shouldOfferRecalculation(70.0, 72.0))
        assertFalse(TargetCalculator.shouldOfferRecalculation(70.0, 68.0))
        assertFalse(TargetCalculator.shouldOfferRecalculation(70.0, 71.5))
        assertTrue(TargetCalculator.shouldOfferRecalculation(70.0, 72.1))
        assertTrue(TargetCalculator.shouldOfferRecalculation(70.0, 67.5))
    }
}
