package com.ecity.calorietracker.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ecity.calorietracker.R
import com.ecity.calorietracker.domain.model.Meal
import com.ecity.calorietracker.domain.model.Servings
import kotlinx.coroutines.launch

/** Everything the food detail sheet shows. Pure UI state, built by a ViewModel. */
data class FoodSheetUi(
    val name: String,
    val cuisine: String?,
    val category: String?,
    val servingLabel: String?,
    val kcalPerServing: Int,
    val servings: Double,
    val meal: Meal,
    /** Null when the food no longer exists, so it cannot be favourited. */
    val isFavourite: Boolean?,
    val isEdit: Boolean,
) {
    val totalKcal: Int get() = Servings.kcalFor(kcalPerServing, servings)
    val canDecrease: Boolean get() = servings > Servings.MIN
    val canIncrease: Boolean get() = servings < Servings.MAX
}

/**
 * Modal bottom sheet for adding a food (or editing a logged entry): servings stepper,
 * live total, meal picker and favourite toggle.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FoodDetailSheet(
    state: FoodSheetUi,
    onServingsChange: (Double) -> Unit,
    onMealChange: (Meal) -> Unit,
    onToggleFavourite: () -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    // Animate the sheet away before reporting the action, so it doesn't vanish abruptly.
    fun closeThen(action: () -> Unit) {
        scope.launch { sheetState.hide() }.invokeOnCompletion { action() }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(state.name, style = MaterialTheme.typography.titleLarge)
                    val subtitle = listOfNotNull(state.cuisine, state.category).joinToString(" · ")
                    if (subtitle.isNotEmpty()) {
                        Text(
                            subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        if (state.servingLabel.isNullOrBlank()) {
                            stringResource(R.string.kcal_value, state.kcalPerServing)
                        } else {
                            stringResource(R.string.kcal_per_serving, state.kcalPerServing, state.servingLabel)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                if (state.isFavourite != null) {
                    IconToggleButton(checked = state.isFavourite, onCheckedChange = { onToggleFavourite() }) {
                        Icon(
                            if (state.isFavourite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            contentDescription = stringResource(
                                if (state.isFavourite) R.string.cd_remove_favourite else R.string.cd_add_favourite,
                            ),
                            tint = if (state.isFavourite) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            ServingsStepper(state, onServingsChange)

            Text(
                stringResource(R.string.total_kcal, state.totalKcal),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { liveRegion = LiveRegionMode.Polite },
                textAlign = TextAlign.Center,
            )

            Text(stringResource(R.string.meal_label), style = MaterialTheme.typography.labelLarge)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                Meal.entries.forEachIndexed { index, meal ->
                    SegmentedButton(
                        selected = state.meal == meal,
                        onClick = { onMealChange(meal) },
                        shape = SegmentedButtonDefaults.itemShape(index, Meal.entries.size),
                        icon = {},
                        label = { Text(meal.label(), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium) },
                    )
                }
            }

            Button(
                onClick = { closeThen(onConfirm) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            ) {
                Text(stringResource(if (state.isEdit) R.string.save else R.string.add))
            }
            if (onDelete != null) {
                TextButton(
                    onClick = { closeThen(onDelete) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun ServingsStepper(state: FoodSheetUi, onServingsChange: (Double) -> Unit) {
    val countText = servingsText(state.servings, null)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        FilledTonalIconButton(
            onClick = { onServingsChange(Servings.decrement(state.servings)) },
            enabled = state.canDecrease,
        ) {
            Icon(Icons.Filled.Remove, contentDescription = stringResource(R.string.cd_decrease_servings))
        }
        Text(
            Servings.format(state.servings),
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .widthIn(min = 96.dp)
                .semantics { contentDescription = countText },
        )
        FilledTonalIconButton(
            onClick = { onServingsChange(Servings.increment(state.servings)) },
            enabled = state.canIncrease,
        ) {
            Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.cd_increase_servings))
        }
    }
}
