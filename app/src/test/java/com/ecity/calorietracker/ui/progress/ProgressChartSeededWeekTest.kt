package com.ecity.calorietracker.ui.progress

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ecity.calorietracker.data.repository.WeightCheckIn
import com.ecity.calorietracker.domain.model.ActivityLevel
import com.ecity.calorietracker.domain.model.BodyDetails
import com.ecity.calorietracker.domain.model.Goal
import com.ecity.calorietracker.domain.model.Meal
import com.ecity.calorietracker.domain.model.Pace
import com.ecity.calorietracker.domain.model.Sex
import com.ecity.calorietracker.domain.progress.ProgressSummary
import com.ecity.calorietracker.testutil.SAMPLE_CSV
import com.ecity.calorietracker.testutil.TestEnvironment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.util.Locale

/**
 * Phase 4 finish line: a week of logs seeded into Room flows through ProgressViewModel and
 * ProgressChartData into exactly the bars, labels, target line and stats the charts draw.
 *
 * Test clock: Monday 2026-12-07, so the 7-day range is Tue 1 Dec – Mon 7 Dec. Target 2000 kcal.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class ProgressChartSeededWeekTest {

    private lateinit var env: TestEnvironment
    private lateinit var viewModel: ProgressViewModel

    private val details = BodyDetails("Arun", Sex.MALE, 1996, 175.0, 75.0, ActivityLevel.MODERATE, Goal.LOSE, Pace.HALF)

    @Before fun setUp() = runBlocking<Unit> {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        env = TestEnvironment(SAMPLE_CSV)
        env.seeder.seedIfNeeded()
        env.profileRepository.completeOnboarding(details, targetKcal = 2000, targetIsManual = true)

        val foods = env.db.foodDao()
        val biriyani = requireNotNull(foods.getById("FOOD-600")) // 520 kcal
        val tea = requireNotNull(foods.getById("FOOD-001")) // 75 kcal
        val idli = requireNotNull(foods.getById("FOOD-003")) // 102 kcal
        val log = env.logRepository
        fun day(d: Int) = LocalDate.of(2026, 12, d)

        log.addEntry(day(1), Meal.LUNCH, biriyani, 2.0) //            2080  on target
        log.addEntry(day(1), Meal.DINNER, biriyani, 2.0)
        //                                                  2 Dec:     —    nothing logged
        log.addEntry(day(3), Meal.LUNCH, biriyani, 2.0) //            1115  under
        log.addEntry(day(3), Meal.SNACKS, tea, 1.0)
        log.addEntry(day(4), Meal.DINNER, biriyani, 3.5) //           1820  on target (−9%)
        log.addEntry(day(5), Meal.LUNCH, biriyani, 4.5) //            2340  over
        log.addEntry(day(6), Meal.BREAKFAST, idli, 20.0) //           2040  on target
        log.addEntry(day(7), Meal.BREAKFAST, tea, 1.0) //               75  under
        log.addEntry(LocalDate.of(2026, 11, 30), Meal.LUNCH, biriyani, 1.0) // outside the week

        log.logWeight(LocalDate.of(2026, 11, 20), 80.0) // outside the week, inside 30 days
        log.logWeight(day(1), 76.0)
        log.logWeight(day(4), 75.4)
        log.logWeight(day(7), 74.8)

        viewModel = ProgressViewModel(
            SavedStateHandle(),
            env.logRepository,
            env.profileRepository,
            WeightCheckIn(env.logRepository, env.profileRepository, env.clock),
            env.clock,
        )
    }

    @After fun tearDown() {
        env.close()
        Dispatchers.resetMain()
    }

    private fun awaitSummary(days: Int, predicate: (ProgressSummary) -> Boolean = { true }): ProgressSummary =
        runBlocking {
            withTimeout(10_000) {
                viewModel.uiState.first { s -> s.summary?.let { it.days.size == days && predicate(it) } == true }
            }.summary!!
        }

    @Test fun `seven day bars match the seeded week`() {
        val summary = awaitSummary(7) { it.loggedDays.size == 6 }
        val chart = ProgressChartData.intake(summary, ProgressRange.WEEK, Locale.US)

        assertEquals(listOf(2080, 0, 1115, 1820, 2340, 2040, 75), chart.values)
        assertEquals(listOf("Tue", "Wed", "Thu", "Fri", "Sat", "Sun", "Mon"), chart.labels)
        assertEquals(2000, chart.targetKcal)
        assertEquals(2340 * 1.15, chart.maxY, 0.001)
        assertEquals(1, chart.labelSpacing)
    }

    @Test fun `seven day stats ignore the unlogged day`() {
        val summary = awaitSummary(7) { it.loggedDays.size == 6 }
        // (2080 + 1115 + 1820 + 2340 + 2040 + 75) / 6 = 1578.3
        assertEquals(1578, summary.averageKcal)
        assertEquals(3, summary.daysOnTarget)
        assertEquals(LocalDate.of(2026, 12, 2), summary.days.single { !it.hasLog }.date)
    }

    @Test fun `seven day weight line uses day offsets within the week`() {
        val summary = awaitSummary(7) { it.weights.size == 3 }
        val chart = requireNotNull(ProgressChartData.weight(summary, ProgressRange.WEEK, Locale.US))

        assertEquals(listOf(0L, 3L, 6L), chart.x)
        assertEquals(listOf(76.0, 75.4, 74.8), chart.y)
        assertEquals(6.0, chart.maxX, 0.0)
        assertEquals(73.0, chart.minY, 0.0)
        assertEquals(77.0, chart.maxY, 0.0)
        assertEquals(74.8, summary.latestWeight?.weightKg)
        assertEquals(-1.2, summary.weightChangeKg ?: 0.0, 1e-9)
    }

    @Test fun `thirty day view includes earlier logs and weights`() {
        viewModel.onRangeSelected(ProgressRange.MONTH)
        val summary = awaitSummary(30) { it.loggedDays.size == 7 }
        val chart = ProgressChartData.intake(summary, ProgressRange.MONTH, Locale.US)

        assertEquals(30, chart.values.size)
        assertEquals("8 Nov", chart.labels.first())
        assertEquals("7 Dec", chart.labels.last())
        assertEquals(7, chart.labelSpacing)
        assertEquals(520, chart.values[22]) // 30 Nov
        assertEquals(listOf(2080, 0, 1115, 1820, 2340, 2040, 75), chart.values.takeLast(7))
        // (9470 + 520) / 7 = 1427.1
        assertEquals(1427, summary.averageKcal)

        val weight = requireNotNull(ProgressChartData.weight(summary, ProgressRange.MONTH, Locale.US))
        assertEquals(listOf(12L, 23L, 26L, 29L), weight.x)
        assertEquals(-5.2, summary.weightChangeKg ?: 0.0, 1e-9)
    }

    @Test fun `no weight chart with fewer than two weights`() {
        val summary = ProgressSummary.build(LocalDate.of(2026, 12, 7), 7, emptyMap(), 2000, listOf("2026-12-07" to 70.0))
        assertNull(ProgressChartData.weight(summary, ProgressRange.WEEK, Locale.US))
    }
}
