package com.ecity.calorietracker.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.ecity.calorietracker.ui.common.TargetBreakdownText

@Composable
fun OnboardingScreen(
    onFinished: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.finished.collect { onFinished() } }
    BackHandler(enabled = state.step > 0) { viewModel.back() }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (state.step > 0) {
                IconButton(onClick = { viewModel.back() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                }
            }
            if (!state.isResultStep) {
                Text(
                    stringResource(R.string.onboarding_step, state.step + 1, OnboardingUiState.INPUT_STEPS),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
            }
        }
        LinearProgressIndicator(
            progress = { (state.step + 1f) / (OnboardingUiState.INPUT_STEPS + 1) },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        )
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (state.step) {
                0 -> {
                    Title(R.string.onboarding_body_title)
                    Text(
                        stringResource(R.string.onboarding_body_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    BodyDetailsFields(state.form, state.errors, state.currentYear, viewModel::onFormChange)
                }
                1 -> {
                    Title(R.string.onboarding_activity_title)
                    ActivityLevelPicker(
                        selected = state.form.activityLevel,
                        onSelect = { viewModel.onFormChange(state.form.copy(activityLevel = it)) },
                        showError = BodyField.ACTIVITY in state.errors,
                    )
                }
                2 -> {
                    Title(R.string.onboarding_goal_title)
                    GoalPicker(
                        goal = state.form.goal,
                        pace = state.form.pace,
                        onGoal = { viewModel.onFormChange(state.form.copy(goal = it)) },
                        onPace = { viewModel.onFormChange(state.form.copy(pace = it)) },
                        showError = BodyField.GOAL in state.errors,
                    )
                }
                else -> ResultStep(state, viewModel)
            }
        }
        if (!state.isResultStep) {
            Button(
                onClick = viewModel::next,
                modifier = Modifier.fillMaxWidth().padding(16.dp).heightIn(min = 56.dp),
            ) { Text(stringResource(R.string.next)) }
        }
    }
}

@Composable
private fun Title(res: Int) {
    Text(
        stringResource(res),
        style = MaterialTheme.typography.headlineSmall,
        modifier = Modifier.semantics { heading() },
    )
}

@Composable
private fun ResultStep(state: OnboardingUiState, viewModel: OnboardingViewModel) {
    val breakdown = state.breakdown ?: return
    Title(R.string.onboarding_result_title)
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                stringResource(R.string.target_kcal_per_day, breakdown.target),
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.primary,
            )
            TargetBreakdownText(breakdown, isFemale = state.form.sex == Sex.FEMALE)
        }
    }
    Text(
        stringResource(R.string.onboarding_result_subtitle),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (state.isEditingTarget) {
        OutlinedTextField(
            value = state.manualTarget,
            onValueChange = viewModel::onManualTargetChange,
            label = { Text(stringResource(R.string.manual_target_label)) },
            isError = state.manualTargetError,
            supportingText = if (state.manualTargetError) {
                { Text(stringResource(R.string.error_manual_target, ManualTargetValidator.RANGE.first, ManualTargetValidator.RANGE.last)) }
            } else null,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = viewModel::acceptManual,
            enabled = !state.isSaving,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        ) { Text(stringResource(R.string.use_this_target)) }
        TextButton(onClick = viewModel::cancelEditingTarget, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.cancel))
        }
    } else {
        Button(
            onClick = viewModel::accept,
            enabled = !state.isSaving,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        ) { Text(stringResource(R.string.accept)) }
        OutlinedButton(
            onClick = viewModel::startEditingTarget,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) { Text(stringResource(R.string.edit_target)) }
    }
}
