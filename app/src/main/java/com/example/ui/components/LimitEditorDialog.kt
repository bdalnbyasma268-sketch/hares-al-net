package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.NetGuardSettings
import java.util.Locale

private enum class LimitUnit { MB, GB }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LimitEditorDialog(
    currentLimitBytes: Long,
    isWhatsAppLimit: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (Long) -> Unit
) {
    var selectedUnit by remember {
        mutableStateOf(if (currentLimitBytes >= NetGuardSettings.GB) LimitUnit.GB else LimitUnit.MB)
    }
    var inputText by remember {
        mutableStateOf(
            if (currentLimitBytes >= NetGuardSettings.GB) {
                val gbVal = currentLimitBytes.toDouble() / NetGuardSettings.GB.toDouble()
                if (gbVal % 1.0 == 0.0) String.format(Locale.US, "%.0f", gbVal)
                else String.format(Locale.US, "%.2f", gbVal)
            } else {
                val mbVal = currentLimitBytes / NetGuardSettings.MB
                mbVal.toString()
            }
        )
    }
    var showError by remember { mutableStateOf(false) }

    val presets = if (isWhatsAppLimit) {
        listOf(
            Triple(R.string.preset_50mb, 50.0, LimitUnit.MB),
            Triple(R.string.preset_100mb, 100.0, LimitUnit.MB),
            Triple(R.string.preset_200mb, 200.0, LimitUnit.MB),
            Triple(R.string.preset_500mb, 500.0, LimitUnit.MB),
            Triple(R.string.preset_1gb, 1.0, LimitUnit.GB)
        )
    } else {
        listOf(
            Triple(R.string.preset_500mb, 500.0, LimitUnit.MB),
            Triple(R.string.preset_600mb, 600.0, LimitUnit.MB),
            Triple(R.string.preset_1gb, 1.0, LimitUnit.GB),
            Triple(R.string.preset_2gb, 2.0, LimitUnit.GB),
            Triple(R.string.preset_5gb, 5.0, LimitUnit.GB)
        )
    }

    val minBytes = if (isWhatsAppLimit) {
        NetGuardSettings.MIN_WHATSAPP_LIMIT_BYTES
    } else {
        NetGuardSettings.MIN_DAILY_LIMIT_BYTES
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = stringResource(
                    if (isWhatsAppLimit) R.string.dialog_wa_limit_title else R.string.dialog_limit_title
                ),
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(
                        if (isWhatsAppLimit) R.string.dialog_wa_limit_subtitle else R.string.dialog_limit_subtitle
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(16.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    presets.forEach { (labelRes, presetValue, presetUnit) ->
                        val isSelected = selectedUnit == presetUnit &&
                            inputText.toDoubleOrNull() == presetValue
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                selectedUnit = presetUnit
                                inputText = if (presetValue % 1.0 == 0.0) {
                                    presetValue.toInt().toString()
                                } else {
                                    presetValue.toString()
                                }
                                showError = false
                            },
                            label = {
                                Text(
                                    text = stringResource(labelRes),
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.testTag("preset_chip_${presetValue.toInt()}_${presetUnit.name.lowercase()}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedUnit == LimitUnit.GB,
                        onClick = {
                            selectedUnit = LimitUnit.GB
                            showError = false
                        },
                        label = { Text(stringResource(R.string.unit_gb)) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("unit_gb_chip")
                    )
                    FilterChip(
                        selected = selectedUnit == LimitUnit.MB,
                        onClick = {
                            selectedUnit = LimitUnit.MB
                            showError = false
                        },
                        label = { Text(stringResource(R.string.unit_mb)) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("unit_mb_chip")
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = inputText,
                    onValueChange = { raw ->
                        val cleaned = raw.filter { it.isDigit() || it == '.' }
                        if (cleaned.count { it == '.' } <= 1) {
                            inputText = cleaned
                            showError = false
                        }
                    },
                    label = { Text(stringResource(R.string.dialog_limit_input_label)) },
                    suffix = {
                        Text(
                            text = if (selectedUnit == LimitUnit.GB) {
                                stringResource(R.string.unit_gb)
                            } else {
                                stringResource(R.string.unit_mb)
                            }
                        )
                    },
                    singleLine = true,
                    isError = showError,
                    supportingText = if (showError) {
                        {
                            Text(
                                stringResource(
                                    if (isWhatsAppLimit) R.string.error_invalid_wa_limit else R.string.error_invalid_limit
                                )
                            )
                        }
                    } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("daily_limit_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val numeric = inputText.toDoubleOrNull()
                    val multiplier = if (selectedUnit == LimitUnit.GB) {
                        NetGuardSettings.GB.toDouble()
                    } else {
                        NetGuardSettings.MB.toDouble()
                    }
                    val bytes = numeric?.times(multiplier)?.toLong()
                    if (bytes == null ||
                        bytes < minBytes ||
                        bytes > NetGuardSettings.MAX_DAILY_LIMIT_BYTES
                    ) {
                        showError = true
                    } else {
                        onSave(bytes)
                    }
                },
                modifier = Modifier.testTag("save_limit_button")
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("cancel_limit_button")
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
