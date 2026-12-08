package com.ecity.calorietracker.ui.profile

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ecity.calorietracker.R
import com.ecity.calorietracker.domain.model.Sex
import com.ecity.calorietracker.domain.validation.BodyField
import com.ecity.calorietracker.domain.validation.ManualTargetValidator
import com.ecity.calorietracker.ui.common.ActivityLevelPicker
import com.ecity.calorietracker.ui.common.BodyDetailsFields
import com.ecity.calorietracker.ui.common.GoalPicker
import com.ecity.calorietracker.ui.common.RecalcOfferDialog
import com.ecity.calorietracker.ui.common.TargetBreakdownText
import com.ecity.calorietracker.ui.common.formatNumber
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    onAddCustomFood: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    fun showMessage(message: String) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.eventFlow.collect { event ->
            val message = when (event) {
                is ProfileEvent.DetailsSaved -> context.getString(R.string.details_saved, event.targetKcal)
                is ProfileEvent.TargetUpdated -> context.getString(R.string.target_updated, event.targetKcal)
                ProfileEvent.WeightLogged -> context.getString(R.string.weight_logged)
                ProfileEvent.NothingToExport -> context.getString(R.string.export_empty)
                ProfileEvent.ExportFailed -> context.getString(R.string.export_failed)
                is ProfileEvent.ShareCsv -> {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/csv"
                        putExtra(Intent.EXTRA_STREAM, event.uri)
                        putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.export_subject))
                        clipData = ClipData.newRawUri(null, event.uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    try {
                        context.startActivity(Intent.createChooser(send, context.getString(R.string.export_chooser_title)))
                        null
                    } catch (_: ActivityNotFoundException) {
                        context.getString(R.string.export_failed)
                    }
                }
            }
            message?.let(::showMessage)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = { TopAppBar(title = { Text(stringResource(R.string.profile_title)) }) },
    ) { padding ->
        val profile = state.profile ?: return@Scaffold
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (profile.details.name.isNotBlank()) {
                Text(stringResource(R.string.profile_greeting, profile.details.name), style = MaterialTheme.typography.titleLarge)
            }

            // Daily target
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionTitle(R.string.section_target)
                    Text(
                        stringResource(R.string.target_kcal_per_day, profile.targetKcal),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        stringResource(if (profile.targetIsManual) R.string.target_custom else R.string.target_calculated),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (!profile.targetIsManual) {
                        state.breakdown?.let { TargetBreakdownText(it, isFemale = profile.details.sex == Sex.FEMALE) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = viewModel::recalculate, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(stringResource(R.string.recalculate))
                        }
                        OutlinedButton(onClick = viewModel::openManualTarget, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(stringResource(R.string.set_my_own))
                        }
                    }
                }
            }

            // Weight
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionTitle(R.string.section_weight)
                    Text(stringResource(R.string.profile_weight_value, formatNumber(profile.details.weightKg)))
                    Button(onClick = viewModel::openLogWeight, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.log_weight))
                    }
                }
            }

            // Custom foods
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionTitle(R.string.section_custom_foods)
                    Text(pluralStringResource(R.plurals.custom_foods_count, state.customFoodCount, state.customFoodCount))
                    OutlinedButton(onClick = onAddCustomFood, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.add_custom_food))
                    }
                }
            }

            RemindersCard(
                settings = state.reminders,
                onEnabledChange = viewModel::setRemindersEnabled,
                onMealEnabledChange = viewModel::setMealReminderEnabled,
                onEditTime = viewModel::openReminderTime,
                onPermissionDenied = { showMessage(context.getString(R.string.notification_permission_denied)) },
            )
            AppearanceCard(state.themeMode, viewModel::setThemeMode)
            DataCard(state.isExporting, viewModel::exportCsv)

            // Editable details
            SectionTitle(R.string.section_details)
            BodyDetailsFields(state.form, state.errors, state.currentYear, viewModel::onFormChange)
            Text(stringResource(R.string.field_activity), style = MaterialTheme.typography.labelLarge)
            ActivityLevelPicker(
                selected = state.form.activityLevel,
                onSelect = { viewModel.onFormChange(state.form.copy(activityLevel = it)) },
                showError = BodyField.ACTIVITY in state.errors,
            )
            GoalPicker(
                goal = state.form.goal,
                pace = state.form.pace,
                onGoal = { viewModel.onFormChange(state.form.copy(goal = it)) },
                onPace = { viewModel.onFormChange(state.form.copy(pace = it)) },
                showError = BodyField.GOAL in state.errors,
            )
            Button(
                onClick = viewModel::saveDetails,
                enabled = state.hasUnsavedChanges,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(bottom = 8.dp),
            ) { Text(stringResource(R.string.save_changes)) }
        }
    }

    state.dialog?.let { dialog -> InputDialog(dialog, state, viewModel) }

    state.editingReminder?.let { meal ->
        ReminderTimeDialog(
            initial = state.reminders.forMeal(meal).time,
            onConfirm = viewModel::setReminderTime,
            onDismiss = viewModel::dismissReminderTime,
        )
    }

    state.recalcOfferKg?.let { kg ->
        val profileWeight = state.profile?.details?.weightKg ?: return@let
        RecalcOfferDialog(kg, profileWeight, viewModel::acceptRecalcOffer, viewModel::declineRecalcOffer)
    }
}

@Composable
private fun SectionTitle(res: Int) {
    Text(stringResource(res), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
}

@Composable
private fun InputDialog(dialog: ProfileDialog, state: ProfileUiState, viewModel: ProfileViewModel) {
    val (title, label, error) = when (dialog) {
        ProfileDialog.MANUAL_TARGET -> Triple(
            R.string.set_my_own,
            R.string.manual_target_label,
            stringResource(R.string.error_manual_target, ManualTargetValidator.RANGE.first, ManualTargetValidator.RANGE.last),
        )
        ProfileDialog.LOG_WEIGHT -> Triple(R.string.log_weight_title, R.string.field_weight, stringResource(R.string.error_weight))
    }
    AlertDialog(
        onDismissRequest = viewModel::dismissDialog,
        title = { Text(stringResource(title)) },
        text = {
            OutlinedTextField(
                value = state.dialogText,
                onValueChange = viewModel::onDialogTextChange,
                label = { Text(stringResource(label)) },
                isError = state.dialogError,
                supportingText = if (state.dialogError) { { Text(error) } } else null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (dialog == ProfileDialog.LOG_WEIGHT) KeyboardType.Decimal else KeyboardType.Number,
                ),
            )
        },
        confirmButton = { TextButton(onClick = viewModel::confirmDialog) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = viewModel::dismissDialog) { Text(stringResource(R.string.cancel)) } },
    )
}
