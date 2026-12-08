package com.ecity.calorietracker.ui.common

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.ecity.calorietracker.R
import com.ecity.calorietracker.domain.model.ActivityLevel
import com.ecity.calorietracker.domain.model.Goal
import com.ecity.calorietracker.domain.model.Pace
import com.ecity.calorietracker.domain.model.Sex
import com.ecity.calorietracker.domain.target.TargetBreakdown
import com.ecity.calorietracker.domain.validation.BodyDetailsValidator
import com.ecity.calorietracker.domain.validation.BodyField
import kotlin.math.roundToInt

@get:StringRes
val ActivityLevel.labelRes: Int
    get() = when (this) {
        ActivityLevel.SEDENTARY -> R.string.activity_sedentary
        ActivityLevel.LIGHT -> R.string.activity_light
        ActivityLevel.MODERATE -> R.string.activity_moderate
        ActivityLevel.VERY_ACTIVE -> R.string.activity_very_active
    }

@get:StringRes
val ActivityLevel.descriptionRes: Int
    get() = when (this) {
        ActivityLevel.SEDENTARY -> R.string.activity_sedentary_desc
        ActivityLevel.LIGHT -> R.string.activity_light_desc
        ActivityLevel.MODERATE -> R.string.activity_moderate_desc
        ActivityLevel.VERY_ACTIVE -> R.string.activity_very_active_desc
    }

@get:StringRes
val Goal.labelRes: Int
    get() = when (this) {
        Goal.LOSE -> R.string.goal_lose
        Goal.MAINTAIN -> R.string.goal_maintain
        Goal.GAIN -> R.string.goal_gain
    }

@get:StringRes
val Pace.labelRes: Int
    get() = when (this) {
        Pace.QUARTER -> R.string.pace_quarter
        Pace.HALF -> R.string.pace_half
    }

/** Name, sex, year of birth, height and weight. */
@Composable
fun BodyDetailsFields(
    form: ProfileForm,
    errors: Set<BodyField>,
    currentYear: Int,
    onChange: (ProfileForm) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = form.name,
            onValueChange = { onChange(form.copy(name = it.take(40))) },
            label = { Text(stringResource(R.string.field_name)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth(),
        )
        Text(stringResource(R.string.field_sex), style = MaterialTheme.typography.labelLarge)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            Sex.entries.forEachIndexed { index, sex ->
                SegmentedButton(
                    selected = form.sex == sex,
                    onClick = { onChange(form.copy(sex = sex)) },
                    shape = SegmentedButtonDefaults.itemShape(index, Sex.entries.size),
                    label = { Text(stringResource(if (sex == Sex.MALE) R.string.sex_male else R.string.sex_female)) },
                )
            }
        }
        if (BodyField.SEX in errors) ErrorText(stringResource(R.string.error_sex))
        NumberField(
            value = form.birthYear,
            onValueChange = { onChange(form.copy(birthYear = it.filter(Char::isDigit).take(4))) },
            label = R.string.field_birth_year,
            error = if (BodyField.BIRTH_YEAR in errors) {
                stringResource(
                    R.string.error_birth_year,
                    currentYear - BodyDetailsValidator.MAX_AGE,
                    currentYear - BodyDetailsValidator.MIN_AGE,
                )
            } else null,
            decimal = false,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            NumberField(
                value = form.heightCm,
                onValueChange = { onChange(form.copy(heightCm = it.take(6))) },
                label = R.string.field_height,
                error = if (BodyField.HEIGHT in errors) stringResource(R.string.error_height) else null,
                modifier = Modifier.weight(1f),
            )
            NumberField(
                value = form.weightKg,
                onValueChange = { onChange(form.copy(weightKg = it.take(6))) },
                label = R.string.field_weight,
                error = if (BodyField.WEIGHT in errors) stringResource(R.string.error_weight) else null,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
fun NumberField(
    value: String,
    onValueChange: (String) -> Unit,
    @StringRes label: Int,
    error: String?,
    modifier: Modifier = Modifier,
    decimal: Boolean = true,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { text -> onValueChange(text.filter { it.isDigit() || (decimal && (it == '.' || it == ',')) }) },
        label = { Text(stringResource(label)) },
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number,
            imeAction = ImeAction.Next,
        ),
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
fun ErrorText(text: String) {
    Text(text, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
}

/** One selectable card per activity level, with a description. */
@Composable
fun ActivityLevelPicker(selected: ActivityLevel?, onSelect: (ActivityLevel) -> Unit, showError: Boolean) {
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ActivityLevel.entries.forEach { level ->
            OutlinedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectable(selected = selected == level, role = Role.RadioButton, onClick = { onSelect(level) }),
            ) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = selected == level, onClick = null)
                    Column(Modifier.padding(start = 12.dp)) {
                        Text(stringResource(level.labelRes), style = MaterialTheme.typography.titleSmall)
                        Text(
                            stringResource(level.descriptionRes),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        if (showError) ErrorText(stringResource(R.string.error_choose_one))
    }
}

/** Lose / maintain / gain, plus pace when not maintaining. */
@Composable
fun GoalPicker(goal: Goal?, pace: Pace, onGoal: (Goal) -> Unit, onPace: (Pace) -> Unit, showError: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.field_goal), style = MaterialTheme.typography.labelLarge)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            Goal.entries.forEachIndexed { index, g ->
                SegmentedButton(
                    selected = goal == g,
                    onClick = { onGoal(g) },
                    shape = SegmentedButtonDefaults.itemShape(index, Goal.entries.size),
                    label = { Text(stringResource(g.labelRes), maxLines = 1) },
                )
            }
        }
        if (showError) ErrorText(stringResource(R.string.error_choose_one))
        if (goal != null && goal != Goal.MAINTAIN) {
            Text(stringResource(R.string.field_pace), style = MaterialTheme.typography.labelLarge)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                Pace.entries.forEachIndexed { index, p ->
                    SegmentedButton(
                        selected = pace == p,
                        onClick = { onPace(p) },
                        shape = SegmentedButtonDefaults.itemShape(index, Pace.entries.size),
                        label = { Text(stringResource(p.labelRes)) },
                    )
                }
            }
        }
    }
}

/** How the target was worked out, and the floor note when it applied. */
@Composable
fun TargetBreakdownText(breakdown: TargetBreakdown, isFemale: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val muted = MaterialTheme.colorScheme.onSurfaceVariant
        Text(stringResource(R.string.breakdown_bmr, breakdown.bmr.roundToInt()), color = muted, style = MaterialTheme.typography.bodyMedium)
        Text(stringResource(R.string.breakdown_maintenance, breakdown.maintenance.roundToInt()), color = muted, style = MaterialTheme.typography.bodyMedium)
        val adj = breakdown.adjustment
        Text(
            stringResource(R.string.breakdown_adjustment, if (adj > 0) "+$adj" else adj.toString()),
            color = muted,
            style = MaterialTheme.typography.bodyMedium,
        )
        if (breakdown.floorApplied) {
            Text(
                stringResource(
                    if (isFemale) R.string.floor_applied_female else R.string.floor_applied_male,
                    breakdown.calculated,
                    breakdown.floor,
                ),
                color = MaterialTheme.colorScheme.tertiary,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}
