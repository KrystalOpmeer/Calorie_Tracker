package com.ecity.calorietracker.data.repository

import com.ecity.calorietracker.domain.target.TargetCalculator
import kotlinx.coroutines.flow.first
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

/**
 * Logging a weight and deciding whether to offer a target recalculation. Shared by the
 * Profile and Progress screens.
 */
class WeightCheckIn @Inject constructor(
    private val logRepository: LogRepository,
    private val profileRepository: ProfileRepository,
    private val clock: Clock,
) {
    /**
     * Saves [weightKg] for today. Returns true when it differs from the profile weight by more
     * than 2 kg, i.e. the caller should offer to recalculate the target.
     */
    suspend fun log(weightKg: Double): Boolean {
        logRepository.logWeight(LocalDate.now(clock), weightKg)
        val profileWeight = profileRepository.profile.first()?.details?.weightKg ?: return false
        return TargetCalculator.shouldOfferRecalculation(profileWeight, weightKg)
    }

    /** The user accepted: update the profile weight and recalculate. Returns the new target. */
    suspend fun acceptRecalculation(weightKg: Double): Int? =
        profileRepository.updateWeightAndRecalculate(weightKg)
}
