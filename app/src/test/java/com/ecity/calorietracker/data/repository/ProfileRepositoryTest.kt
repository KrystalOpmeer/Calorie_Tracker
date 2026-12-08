package com.ecity.calorietracker.data.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ecity.calorietracker.domain.model.ActivityLevel
import com.ecity.calorietracker.domain.model.BodyDetails
import com.ecity.calorietracker.domain.model.Goal
import com.ecity.calorietracker.domain.model.Pace
import com.ecity.calorietracker.domain.model.Sex
import com.ecity.calorietracker.testutil.TestEnvironment
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ProfileRepositoryTest {

    private lateinit var env: TestEnvironment
    private val repo get() = env.profileRepository

    // Test clock is 2026 → age 30. Target 2080 (see TargetCalculatorTest).
    private val details = BodyDetails("Arun", Sex.MALE, 1996, 175.0, 75.0, ActivityLevel.MODERATE, Goal.LOSE, Pace.HALF)

    @Before fun setUp() { env = TestEnvironment("") }
    @After fun tearDown() = env.close()

    @Test fun `no profile before onboarding and default target`() = runBlocking {
        assertFalse(repo.isOnboarded.first())
        assertNull(repo.profile.first())
        assertEquals(ProfileRepository.DEFAULT_TARGET_KCAL, repo.targetKcal.first())
    }

    @Test fun `onboarding stores profile and accepted target`() = runBlocking {
        repo.completeOnboarding(details, repo.breakdownFor(details).target, targetIsManual = false)
        assertTrue(repo.isOnboarded.first())
        val p = requireNotNull(repo.profile.first())
        assertEquals(details, p.details)
        assertEquals(2080, p.targetKcal)
        assertFalse(p.targetIsManual)
        assertEquals(2080, repo.targetKcal.first())
    }

    @Test fun `editing details recalculates a calculated target`() = runBlocking {
        repo.completeOnboarding(details, 2080, targetIsManual = false)
        // Maintain instead of lose: 2633.06 → 2630
        assertEquals(2630, repo.updateDetails(details.copy(goal = Goal.MAINTAIN)))
        assertEquals(2630, repo.targetKcal.first())
    }

    @Test fun `editing details keeps a manual target`() = runBlocking {
        repo.completeOnboarding(details, 1900, targetIsManual = true)
        assertEquals(1900, repo.updateDetails(details.copy(goal = Goal.MAINTAIN)))
        assertTrue(requireNotNull(repo.profile.first()).targetIsManual)
        // Explicit recalculation clears the manual flag.
        assertEquals(2630, repo.recalculateTarget())
        assertFalse(requireNotNull(repo.profile.first()).targetIsManual)
    }

    @Test fun `accepted weight check-in updates weight and target`() = runBlocking {
        repo.completeOnboarding(details, 2080, targetIsManual = false)
        // 72 kg: BMR = 720 + 1093.75 − 150 + 5 = 1668.75; × 1.55 = 2586.56; − 550 = 2036.56 → 2040
        assertEquals(2040, repo.updateWeightAndRecalculate(72.0))
        assertEquals(72.0, requireNotNull(repo.profile.first()).details.weightKg, 0.0)
        assertEquals(2040, repo.targetKcal.first())
    }

    @Test fun `manual target is stored`() = runBlocking {
        repo.completeOnboarding(details, 2080, targetIsManual = false)
        repo.setManualTarget(1750)
        val p = requireNotNull(repo.profile.first())
        assertEquals(1750, p.targetKcal)
        assertTrue(p.targetIsManual)
    }

    @Test fun `weights are logged per day and replaced`() = runBlocking {
        val day = java.time.LocalDate.of(2026, 12, 7)
        env.logRepository.logWeight(day, 75.0)
        env.logRepository.logWeight(day, 74.6)
        assertEquals(74.6, requireNotNull(env.logRepository.observeLatestWeight().first()).weightKg, 0.0)
        assertEquals(1, env.logRepository.observeWeights(day.minusDays(7), day).first().size)
    }
}
