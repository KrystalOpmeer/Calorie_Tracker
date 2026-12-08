package com.ecity.calorietracker.ui.profile

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ecity.calorietracker.data.export.LogExporter
import com.ecity.calorietracker.data.repository.FoodRepository
import com.ecity.calorietracker.data.repository.LogRepository
import com.ecity.calorietracker.data.repository.ProfileRepository
import com.ecity.calorietracker.data.repository.WeightCheckIn
import com.ecity.calorietracker.domain.model.Meal
import com.ecity.calorietracker.domain.model.ThemeMode
import com.ecity.calorietracker.domain.model.UserProfile
import com.ecity.calorietracker.domain.reminder.ReminderSettings
import com.ecity.calorietracker.domain.target.TargetBreakdown
import com.ecity.calorietracker.domain.validation.BodyDetailsValidator
import com.ecity.calorietracker.domain.validation.BodyField
import com.ecity.calorietracker.domain.validation.BodyValidation
import com.ecity.calorietracker.domain.validation.ManualTargetValidator
import com.ecity.calorietracker.domain.validation.parseDecimal
import com.ecity.calorietracker.ui.common.ProfileForm
import com.ecity.calorietracker.ui.common.ProfileFormStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject

enum class ProfileDialog { MANUAL_TARGET, LOG_WEIGHT }

data class ProfileUiState(
    val profile: UserProfile? = null,
    /** Breakdown for the saved details (used for the floor note). */
    val breakdown: TargetBreakdown? = null,
    val form: ProfileForm = ProfileForm(),
    val errors: Set<BodyField> = emptySet(),
    val currentYear: Int = 0,
    val hasUnsavedChanges: Boolean = false,
    val customFoodCount: Int = 0,
    val dialog: ProfileDialog? = null,
    val dialogText: String = "",
    val dialogError: Boolean = false,
    /** Set when a weight check-in is far enough from the profile weight to offer recalculation. */
    val recalcOfferKg: Double? = null,
    val reminders: ReminderSettings = ReminderSettings(),
    /** Meal whose reminder time picker is open. */
    val editingReminder: Meal? = null,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val isExporting: Boolean = false,
)

sealed interface ProfileEvent {
    data class DetailsSaved(val targetKcal: Int) : ProfileEvent
    data class TargetUpdated(val targetKcal: Int) : ProfileEvent
    data object WeightLogged : ProfileEvent
    data class ShareCsv(val uri: Uri) : ProfileEvent
    data object NothingToExport : ProfileEvent
    data object ExportFailed : ProfileEvent
}

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val profileRepository: ProfileRepository,
    private val logRepository: LogRepository,
    private val weightCheckIn: WeightCheckIn,
    private val logExporter: LogExporter,
    foodRepository: FoodRepository,
    private val clock: Clock,
) : ViewModel() {

    private val formStore = ProfileFormStore(savedStateHandle)
    private val showErrors = savedStateHandle.getStateFlow(KEY_SHOW_ERRORS, false)
    private val dialog = savedStateHandle.getStateFlow<String?>(KEY_DIALOG, null)
    private val dialogText = savedStateHandle.getStateFlow(KEY_DIALOG_TEXT, "")
    private val dialogError = savedStateHandle.getStateFlow(KEY_DIALOG_ERROR, false)
    private val recalcOffer = savedStateHandle.getStateFlow<Double?>(KEY_RECALC_OFFER, null)
    private val editingReminder = savedStateHandle.getStateFlow<String?>(KEY_EDITING_REMINDER, null)
    private val exporting = MutableStateFlow(false)

    private val events = Channel<ProfileEvent>(Channel.BUFFERED)
    val eventFlow: Flow<ProfileEvent> = events.receiveAsFlow()

    init {
        // Fill the edit form from the saved profile once (not again after process death).
        if (!formStore.isInitialized) {
            viewModelScope.launch {
                profileRepository.profile.filterNotNull().first().let { formStore.set(ProfileForm.from(it.details)) }
            }
        }
    }

    private val dialogState = combine(dialog, dialogText, dialogError, recalcOffer) { d, t, e, r ->
        DialogState(d?.let(ProfileDialog::valueOf), t, e, r)
    }

    private val settingsState = combine(
        profileRepository.reminderSettings,
        editingReminder,
        profileRepository.themeMode,
        exporting,
    ) { reminders, editing, theme, isExporting ->
        SettingsState(reminders, editing?.let(Meal::valueOf), theme, isExporting)
    }

    val uiState: StateFlow<ProfileUiState> = combine(
        profileRepository.profile,
        formStore.form,
        showErrors,
        foodRepository.observeCustomFoods().map { it.size },
        combine(dialogState, settingsState, ::Pair),
    ) { profile, form, show, customCount, (d, settings) ->
        val year = profileRepository.currentYear()
        val validation = form.validate(year)
        val formDetails = (validation as? BodyValidation.Valid)?.details
        ProfileUiState(
            profile = profile,
            breakdown = profile?.let { profileRepository.breakdownFor(it.details) },
            form = form,
            errors = if (show) (validation as? BodyValidation.Invalid)?.errors.orEmpty() else emptySet(),
            currentYear = year,
            hasUnsavedChanges = profile != null && form != ProfileForm.from(profile.details) &&
                (formDetails == null || formDetails != profile.details),
            customFoodCount = customCount,
            dialog = d.dialog,
            dialogText = d.text,
            dialogError = d.error,
            recalcOfferKg = d.recalcOffer,
            reminders = settings.reminders,
            editingReminder = settings.editingReminder,
            themeMode = settings.themeMode,
            isExporting = settings.isExporting,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProfileUiState())

    fun onFormChange(form: ProfileForm) = formStore.set(form)

    fun saveDetails() {
        val details = (formStore.form.value.validate(profileRepository.currentYear()) as? BodyValidation.Valid)?.details
        if (details == null) {
            savedStateHandle[KEY_SHOW_ERRORS] = true
            return
        }
        savedStateHandle[KEY_SHOW_ERRORS] = false
        viewModelScope.launch {
            val previousWeight = profileRepository.profile.first()?.details?.weightKg
            val target = profileRepository.updateDetails(details)
            if (previousWeight != details.weightKg) logRepository.logWeight(LocalDate.now(clock), details.weightKg)
            formStore.set(ProfileForm.from(details))
            events.send(ProfileEvent.DetailsSaved(target))
        }
    }

    fun recalculate() {
        viewModelScope.launch {
            profileRepository.recalculateTarget()?.let { events.send(ProfileEvent.TargetUpdated(it)) }
        }
    }

    fun openManualTarget() = openDialog(ProfileDialog.MANUAL_TARGET, uiState.value.profile?.targetKcal?.toString().orEmpty())

    fun openLogWeight() = openDialog(ProfileDialog.LOG_WEIGHT, "")

    private fun openDialog(which: ProfileDialog, text: String) {
        savedStateHandle[KEY_DIALOG_TEXT] = text
        savedStateHandle[KEY_DIALOG_ERROR] = false
        savedStateHandle[KEY_DIALOG] = which.name
    }

    fun onDialogTextChange(value: String) {
        val filtered = when (dialog.value?.let(ProfileDialog::valueOf)) {
            ProfileDialog.MANUAL_TARGET -> value.filter(Char::isDigit).take(5)
            else -> value.filter { it.isDigit() || it == '.' || it == ',' }.take(6)
        }
        savedStateHandle[KEY_DIALOG_TEXT] = filtered
        savedStateHandle[KEY_DIALOG_ERROR] = false
    }

    fun dismissDialog() {
        savedStateHandle[KEY_DIALOG] = null
    }

    fun confirmDialog() {
        when (dialog.value?.let(ProfileDialog::valueOf)) {
            ProfileDialog.MANUAL_TARGET -> {
                val kcal = ManualTargetValidator.parse(dialogText.value) ?: return showDialogError()
                dismissDialog()
                viewModelScope.launch {
                    profileRepository.setManualTarget(kcal)
                    events.send(ProfileEvent.TargetUpdated(kcal))
                }
            }
            ProfileDialog.LOG_WEIGHT -> {
                if (!BodyDetailsValidator.isValidWeight(dialogText.value)) return showDialogError()
                val kg = parseDecimal(dialogText.value) ?: return showDialogError()
                dismissDialog()
                logWeight(kg)
            }
            null -> Unit
        }
    }

    private fun showDialogError() {
        savedStateHandle[KEY_DIALOG_ERROR] = true
    }

    /** Logs a weight check-in; offers to recalculate when it is > 2 kg from the profile weight. */
    fun logWeight(kg: Double) {
        viewModelScope.launch {
            if (weightCheckIn.log(kg)) {
                savedStateHandle[KEY_RECALC_OFFER] = kg
            } else {
                events.send(ProfileEvent.WeightLogged)
            }
        }
    }

    fun acceptRecalcOffer() {
        val kg = recalcOffer.value ?: return
        savedStateHandle[KEY_RECALC_OFFER] = null
        viewModelScope.launch {
            val target = weightCheckIn.acceptRecalculation(kg) ?: return@launch
            profileRepository.profile.first()?.let { formStore.set(ProfileForm.from(it.details)) }
            events.send(ProfileEvent.TargetUpdated(target))
        }
    }

    fun declineRecalcOffer() {
        savedStateHandle[KEY_RECALC_OFFER] = null
    }

    /** Master reminder switch. The screen asks for the notification permission before enabling. */
    fun setRemindersEnabled(enabled: Boolean) {
        viewModelScope.launch { profileRepository.setRemindersEnabled(enabled) }
    }

    fun setMealReminderEnabled(meal: Meal, enabled: Boolean) {
        viewModelScope.launch { profileRepository.setMealReminderEnabled(meal, enabled) }
    }

    fun openReminderTime(meal: Meal) {
        savedStateHandle[KEY_EDITING_REMINDER] = meal.name
    }

    fun dismissReminderTime() {
        savedStateHandle[KEY_EDITING_REMINDER] = null
    }

    fun setReminderTime(hour: Int, minute: Int) {
        val meal = editingReminder.value?.let(Meal::valueOf) ?: return
        dismissReminderTime()
        viewModelScope.launch { profileRepository.setMealReminderTime(meal, LocalTime.of(hour, minute)) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { profileRepository.setThemeMode(mode) }
    }

    fun exportCsv() {
        if (exporting.value) return
        exporting.value = true
        viewModelScope.launch {
            val event = try {
                logExporter.export()?.let { ProfileEvent.ShareCsv(it) } ?: ProfileEvent.NothingToExport
            } catch (e: java.io.IOException) {
                ProfileEvent.ExportFailed
            } finally {
                exporting.value = false
            }
            events.send(event)
        }
    }

    private data class SettingsState(
        val reminders: ReminderSettings,
        val editingReminder: Meal?,
        val themeMode: ThemeMode,
        val isExporting: Boolean,
    )

    private data class DialogState(val dialog: ProfileDialog?, val text: String, val error: Boolean, val recalcOffer: Double?)

    private companion object {
        const val KEY_SHOW_ERRORS = "showErrors"
        const val KEY_DIALOG = "dialog"
        const val KEY_DIALOG_TEXT = "dialogText"
        const val KEY_DIALOG_ERROR = "dialogError"
        const val KEY_RECALC_OFFER = "recalcOfferKg"
        const val KEY_EDITING_REMINDER = "editingReminder"
    }
}
