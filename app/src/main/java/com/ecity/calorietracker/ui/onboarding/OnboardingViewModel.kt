package com.ecity.calorietracker.ui.onboarding

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ecity.calorietracker.data.repository.LogRepository
import com.ecity.calorietracker.data.repository.ProfileRepository
import com.ecity.calorietracker.domain.model.BodyDetails
import com.ecity.calorietracker.domain.target.TargetBreakdown
import com.ecity.calorietracker.domain.validation.BodyField
import com.ecity.calorietracker.domain.validation.BodyValidation
import com.ecity.calorietracker.domain.validation.ManualTargetValidator
import com.ecity.calorietracker.ui.common.ProfileForm
import com.ecity.calorietracker.ui.common.ProfileFormStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

data class OnboardingUiState(
    val step: Int = 0,
    val form: ProfileForm = ProfileForm(),
    /** Errors for the current step, shown only after the user tried to continue. */
    val errors: Set<BodyField> = emptySet(),
    val currentYear: Int,
    val breakdown: TargetBreakdown? = null,
    val isEditingTarget: Boolean = false,
    val manualTarget: String = "",
    val manualTargetError: Boolean = false,
    val isSaving: Boolean = false,
) {
    val isResultStep: Boolean get() = step == RESULT_STEP

    companion object {
        /** Steps 0–2 collect input; step 3 shows the calculated target. */
        const val INPUT_STEPS = 3
        const val RESULT_STEP = 3
    }
}

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val profileRepository: ProfileRepository,
    private val logRepository: LogRepository,
    private val clock: Clock,
) : ViewModel() {

    private val formStore = ProfileFormStore(savedStateHandle)
    private val step = savedStateHandle.getStateFlow(KEY_STEP, 0)
    private val showErrors = savedStateHandle.getStateFlow(KEY_SHOW_ERRORS, false)
    private val editingTarget = savedStateHandle.getStateFlow(KEY_EDITING, false)
    private val manualTarget = savedStateHandle.getStateFlow(KEY_MANUAL, "")
    private val manualError = savedStateHandle.getStateFlow(KEY_MANUAL_ERROR, false)
    private val saving = savedStateHandle.getStateFlow(KEY_SAVING, false)

    private val events = Channel<Unit>(Channel.BUFFERED)
    /** Emits once onboarding is saved. */
    val finished: Flow<Unit> = events.receiveAsFlow()

    private val year get() = profileRepository.currentYear()

    val uiState: StateFlow<OnboardingUiState> = combine(
        combine(step, formStore.form, showErrors) { s, f, e -> Triple(s, f, e) },
        combine(editingTarget, manualTarget, manualError, saving, ::TargetEdit),
    ) { (s, form, show), edit ->
        val details = (form.validate(year) as? BodyValidation.Valid)?.details
        OnboardingUiState(
            step = s,
            form = form,
            errors = if (show) errorsForStep(s, form) else emptySet(),
            currentYear = year,
            breakdown = if (s == OnboardingUiState.RESULT_STEP) details?.let(profileRepository::breakdownFor) else null,
            isEditingTarget = edit.editing,
            manualTarget = edit.manual,
            manualTargetError = edit.error,
            isSaving = edit.saving,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), OnboardingUiState(currentYear = year))

    fun onFormChange(form: ProfileForm) = formStore.set(form)

    fun next() {
        val s = step.value
        if (s >= OnboardingUiState.RESULT_STEP) return
        if (errorsForStep(s, formStore.form.value).isNotEmpty()) {
            savedStateHandle[KEY_SHOW_ERRORS] = true
            return
        }
        savedStateHandle[KEY_SHOW_ERRORS] = false
        savedStateHandle[KEY_STEP] = s + 1
    }

    /** @return false when already on the first step (let the system handle back). */
    fun back(): Boolean {
        val s = step.value
        if (s == 0) return false
        savedStateHandle[KEY_SHOW_ERRORS] = false
        savedStateHandle[KEY_EDITING] = false
        savedStateHandle[KEY_STEP] = s - 1
        return true
    }

    fun startEditingTarget() {
        savedStateHandle[KEY_MANUAL] = uiState.value.breakdown?.target?.toString().orEmpty()
        savedStateHandle[KEY_EDITING] = true
    }

    fun cancelEditingTarget() {
        savedStateHandle[KEY_EDITING] = false
        savedStateHandle[KEY_MANUAL_ERROR] = false
    }

    fun onManualTargetChange(value: String) {
        savedStateHandle[KEY_MANUAL] = value.filter(Char::isDigit).take(5)
        savedStateHandle[KEY_MANUAL_ERROR] = false
    }

    fun accept() {
        val details = validDetails() ?: return
        save(details, profileRepository.breakdownFor(details).target, manual = false)
    }

    fun acceptManual() {
        val details = validDetails() ?: return
        val kcal = ManualTargetValidator.parse(manualTarget.value)
        if (kcal == null) {
            savedStateHandle[KEY_MANUAL_ERROR] = true
            return
        }
        save(details, kcal, manual = true)
    }

    private fun validDetails(): BodyDetails? =
        (formStore.form.value.validate(year) as? BodyValidation.Valid)?.details

    private fun save(details: BodyDetails, target: Int, manual: Boolean) {
        if (saving.value) return
        savedStateHandle[KEY_SAVING] = true
        viewModelScope.launch {
            logRepository.logWeight(LocalDate.now(clock), details.weightKg)
            profileRepository.completeOnboarding(details, target, manual)
            events.send(Unit)
        }
    }

    private fun errorsForStep(step: Int, form: ProfileForm): Set<BodyField> {
        val all = (form.validate(year) as? BodyValidation.Invalid)?.errors.orEmpty()
        val fields = when (step) {
            0 -> setOf(BodyField.SEX, BodyField.BIRTH_YEAR, BodyField.HEIGHT, BodyField.WEIGHT)
            1 -> setOf(BodyField.ACTIVITY)
            2 -> setOf(BodyField.GOAL)
            else -> emptySet()
        }
        return all intersect fields
    }

    private data class TargetEdit(val editing: Boolean, val manual: String, val error: Boolean, val saving: Boolean)

    companion object {
        private const val KEY_STEP = "step"
        private const val KEY_SHOW_ERRORS = "showErrors"
        private const val KEY_EDITING = "editingTarget"
        private const val KEY_MANUAL = "manualTarget"
        private const val KEY_MANUAL_ERROR = "manualTargetError"
        private const val KEY_SAVING = "saving"
    }
}
