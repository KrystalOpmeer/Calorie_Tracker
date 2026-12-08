package com.ecity.calorietracker.ui.progress

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ecity.calorietracker.data.repository.LogRepository
import com.ecity.calorietracker.data.repository.ProfileRepository
import com.ecity.calorietracker.data.repository.WeightCheckIn
import com.ecity.calorietracker.domain.progress.ProgressSummary
import com.ecity.calorietracker.domain.validation.BodyDetailsValidator
import com.ecity.calorietracker.domain.validation.parseDecimal
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

enum class ProgressRange(val days: Int) { WEEK(7), MONTH(30) }

data class ProgressUiState(
    val range: ProgressRange = ProgressRange.WEEK,
    val summary: ProgressSummary? = null,
    val profileWeightKg: Double? = null,
    val isWeightDialogOpen: Boolean = false,
    val weightText: String = "",
    val weightError: Boolean = false,
    val recalcOfferKg: Double? = null,
)

sealed interface ProgressEvent {
    data object WeightLogged : ProgressEvent
    data class TargetUpdated(val targetKcal: Int) : ProgressEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ProgressViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val logRepository: LogRepository,
    profileRepository: ProfileRepository,
    private val weightCheckIn: WeightCheckIn,
    private val clock: Clock,
) : ViewModel() {

    private val range = savedStateHandle.getStateFlow(KEY_RANGE, ProgressRange.WEEK.name)
    private val dialogOpen = savedStateHandle.getStateFlow(KEY_DIALOG, false)
    private val weightText = savedStateHandle.getStateFlow(KEY_WEIGHT_TEXT, "")
    private val weightError = savedStateHandle.getStateFlow(KEY_WEIGHT_ERROR, false)
    private val recalcOffer = savedStateHandle.getStateFlow<Double?>(KEY_RECALC_OFFER, null)

    private val events = Channel<ProgressEvent>(Channel.BUFFERED)
    val eventFlow: Flow<ProgressEvent> = events.receiveAsFlow()

    private val summary: Flow<ProgressSummary> = range.flatMapLatest { name ->
        val r = ProgressRange.valueOf(name)
        val end = LocalDate.now(clock)
        val start = end.minusDays(r.days - 1L)
        combine(
            logRepository.observeDailyTotals(start, end),
            logRepository.observeWeights(start, end),
            profileRepository.targetKcal,
        ) { totals, weights, target ->
            ProgressSummary.build(
                end = end,
                dayCount = r.days,
                totals = totals.associate { it.date to it.kcal },
                targetKcal = target,
                weights = weights.map { it.date to it.weightKg },
            )
        }
    }

    private val dialog = combine(dialogOpen, weightText, weightError, recalcOffer) { open, text, error, offer ->
        DialogState(open, text, error, offer)
    }

    val uiState: StateFlow<ProgressUiState> =
        combine(range, summary, profileRepository.profile, dialog) { r, s, profile, d ->
            ProgressUiState(
                range = ProgressRange.valueOf(r),
                summary = s,
                profileWeightKg = profile?.details?.weightKg,
                isWeightDialogOpen = d.open,
                weightText = d.text,
                weightError = d.error,
                recalcOfferKg = d.offer,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProgressUiState())

    fun onRangeSelected(value: ProgressRange) {
        savedStateHandle[KEY_RANGE] = value.name
    }

    fun openWeightDialog() {
        savedStateHandle[KEY_WEIGHT_TEXT] = ""
        savedStateHandle[KEY_WEIGHT_ERROR] = false
        savedStateHandle[KEY_DIALOG] = true
    }

    fun onWeightTextChange(value: String) {
        savedStateHandle[KEY_WEIGHT_TEXT] = value.filter { it.isDigit() || it == '.' || it == ',' }.take(6)
        savedStateHandle[KEY_WEIGHT_ERROR] = false
    }

    fun dismissWeightDialog() {
        savedStateHandle[KEY_DIALOG] = false
    }

    fun confirmWeight() {
        val text = weightText.value
        val kg = parseDecimal(text)
        if (kg == null || !BodyDetailsValidator.isValidWeight(text)) {
            savedStateHandle[KEY_WEIGHT_ERROR] = true
            return
        }
        savedStateHandle[KEY_DIALOG] = false
        viewModelScope.launch {
            if (weightCheckIn.log(kg)) savedStateHandle[KEY_RECALC_OFFER] = kg
            else events.send(ProgressEvent.WeightLogged)
        }
    }

    fun acceptRecalcOffer() {
        val kg = recalcOffer.value ?: return
        savedStateHandle[KEY_RECALC_OFFER] = null
        viewModelScope.launch {
            weightCheckIn.acceptRecalculation(kg)?.let { events.send(ProgressEvent.TargetUpdated(it)) }
        }
    }

    fun declineRecalcOffer() {
        savedStateHandle[KEY_RECALC_OFFER] = null
    }

    private data class DialogState(val open: Boolean, val text: String, val error: Boolean, val offer: Double?)

    private companion object {
        const val KEY_RANGE = "range"
        const val KEY_DIALOG = "weightDialog"
        const val KEY_WEIGHT_TEXT = "weightText"
        const val KEY_WEIGHT_ERROR = "weightError"
        const val KEY_RECALC_OFFER = "recalcOfferKg"
    }
}
