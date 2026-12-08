package com.ecity.calorietracker.ui.common

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import com.ecity.calorietracker.R
import kotlin.math.abs

/** Dialog with one numeric field, used for weight check-ins. */
@Composable
fun WeightInputDialog(
    text: String,
    isError: Boolean,
    onTextChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.log_weight_title)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = onTextChange,
                label = { Text(stringResource(R.string.field_weight)) },
                isError = isError,
                supportingText = if (isError) { { Text(stringResource(R.string.error_weight)) } } else null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            )
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** "Your weight changed by more than 2 kg — recalculate?" */
@Composable
fun RecalcOfferDialog(newWeightKg: Double, profileWeightKg: Double, onAccept: () -> Unit, onDecline: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDecline,
        title = { Text(stringResource(R.string.recalc_offer_title)) },
        text = {
            Text(
                stringResource(
                    R.string.recalc_offer_body,
                    formatNumber(newWeightKg),
                    formatNumber(abs(newWeightKg - profileWeightKg)),
                ),
            )
        },
        confirmButton = { TextButton(onClick = onAccept) { Text(stringResource(R.string.recalc_offer_yes)) } },
        dismissButton = { TextButton(onClick = onDecline) { Text(stringResource(R.string.recalc_offer_no)) } },
    )
}
