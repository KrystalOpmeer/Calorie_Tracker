package com.ecity.calorietracker.domain.progress

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ProgressSummaryTest {

    private val end = LocalDate.of(2026, 12, 7)

    @Test fun `one entry per day oldest first with gaps filled`() {
        val s = ProgressSummary.build(end, 7, mapOf("2026-12-03" to 1500), 2000, emptyList())
        assertEquals(7, s.days.size)
        assertEquals(LocalDate.of(2026, 12, 1), s.days.first().date)
        assertEquals(end, s.days.last().date)
        assertEquals(1500, s.days[2].kcal)
        assertTrue(s.days[2].hasLog)
        assertEquals(0, s.days[0].kcal)
        assertFalse(s.days[0].hasLog)
    }

    @Test fun `totals outside the range are ignored`() {
        val s = ProgressSummary.build(end, 7, mapOf("2026-11-30" to 900, "2026-12-08" to 900), 2000, emptyList())
        assertTrue(s.loggedDays.isEmpty())
    }

    @Test fun `no average and zero on target when nothing logged`() {
        val s = ProgressSummary.build(end, 7, emptyMap(), 2000, emptyList())
        assertNull(s.averageKcal)
        assertEquals(0, s.daysOnTarget)
    }

    @Test fun `average counts logged days only and rounds half up`() {
        val s = ProgressSummary.build(end, 7, mapOf("2026-12-06" to 1000, "2026-12-07" to 1001), 2000, emptyList())
        assertEquals(1001, s.averageKcal) // 1000.5 → 1001
    }

    @Test fun `a logged zero kcal day still counts as logged`() {
        val s = ProgressSummary.build(end, 7, mapOf("2026-12-07" to 0), 2000, emptyList())
        assertEquals(1, s.loggedDays.size)
        assertEquals(0, s.averageKcal)
    }

    @Test fun `on target is within ten percent inclusive`() {
        assertTrue(ProgressSummary.isOnTarget(1800, 2000))
        assertTrue(ProgressSummary.isOnTarget(2200, 2000))
        assertFalse(ProgressSummary.isOnTarget(1799, 2000))
        assertFalse(ProgressSummary.isOnTarget(2201, 2000))
        assertFalse(ProgressSummary.isOnTarget(0, 0))
    }

    @Test fun `weights are filtered to the range and sorted`() {
        val s = ProgressSummary.build(
            end, 7, emptyMap(), 2000,
            listOf("2026-12-05" to 74.0, "2026-11-01" to 90.0, "2026-12-02" to 75.0),
        )
        assertEquals(listOf(75.0, 74.0), s.weights.map { it.weightKg })
        assertEquals(74.0, s.latestWeight?.weightKg)
        assertEquals(-1.0, s.weightChangeKg ?: 0.0, 1e-9)
    }

    @Test fun `weight change needs two weights`() {
        val s = ProgressSummary.build(end, 7, emptyMap(), 2000, listOf("2026-12-05" to 74.0))
        assertNull(s.weightChangeKg)
    }
}
