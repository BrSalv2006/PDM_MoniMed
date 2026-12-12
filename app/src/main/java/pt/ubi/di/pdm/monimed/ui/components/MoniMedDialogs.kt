package pt.ubi.di.pdm.monimed.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import pt.ubi.di.pdm.monimed.R
import pt.ubi.di.pdm.monimed.ui.state.BloodPressureUi
import pt.ubi.di.pdm.monimed.ui.theme.LocalMoniMedStatusColors
import pt.ubi.di.pdm.monimed.ui.theme.SosEmergencyBackground
import java.util.Locale

@Composable
fun BloodPressureCrisisDialog(
    systolic: Int,
    diastolic: Int,
    isPatient: Boolean,
    onDismiss: () -> Unit,
    onTriggerSos: (() -> Unit)? = null
) {
    val statusColors = LocalMoniMedStatusColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = null,
                tint = statusColors.sos,
                modifier = Modifier.size(32.dp)
            )
        },
        title = {
            Text(
                text = stringResource(R.string.bp_crisis_dialog_title),
                color = statusColors.sos,
                fontWeight = FontWeight.ExtraBold
            )
        },
        text = {
            Text(
                text = stringResource(
                    if (isPatient) {
                        R.string.bp_crisis_dialog_body_patient
                    } else {
                        R.string.bp_crisis_dialog_body_caregiver
                    },
                    systolic,
                    diastolic
                ),
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            if (isPatient && onTriggerSos != null) {
                Button(
                    onClick = onTriggerSos,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SosEmergencyBackground,
                        contentColor = Color.White
                    )
                ) {
                    Text(
                        text = stringResource(R.string.bp_crisis_trigger_sos),
                        maxLines = 1,
                        softWrap = false,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = statusColors.sos,
                        contentColor = Color.White
                    )
                ) {
                    Text(
                        text = stringResource(R.string.action_close),
                        maxLines = 1,
                        softWrap = false,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        dismissButton = if (isPatient && onTriggerSos != null) {
            {
                OutlinedButton(onClick = onDismiss) {
                    Text(
                        text = stringResource(R.string.action_close),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        } else {
            null
        }
    )
}

@Composable
fun SignOutConfirmDialog(
    title: String,
    confirmBody: String,
    pendingWarning: String,
    confirmButtonText: String,
    hasPendingChanges: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = confirmBody,
                    style = MaterialTheme.typography.bodyMedium
                )
                if (hasPendingChanges) {
                    Text(
                        text = pendingWarning,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    text = confirmButtonText,
                    color = MaterialTheme.colorScheme.error,
                    maxLines = 1,
                    softWrap = false
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.action_cancel),
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    )
}

@Composable
fun BloodPressureDeleteDialog(
    record: BloodPressureUi,
    onConfirmDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.bp_delete_dialog_title),
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(
                text = stringResource(
                    R.string.bp_delete_dialog_body,
                    record.systolic,
                    record.diastolic
                )
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirmDelete,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                )
            ) {
                Text(
                    text = stringResource(R.string.action_delete),
                    maxLines = 1,
                    softWrap = false
                )
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.action_cancel),
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    )
}

@Composable
fun MoniMedTimePickerDialog(
    title: String,
    confirmText: String,
    initialHour: Int,
    initialMinute: Int,
    onConfirm: (formattedTime: String) -> Unit,
    onDismiss: () -> Unit
) {
    val timePickerState = rememberTimePickerState(
        initialHour = initialHour,
        initialMinute = initialMinute,
        is24Hour = true
    )
    var showDial by rememberSaveable { mutableStateOf(true) }
    TimePickerDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        modeToggleButton = {
            IconButton(onClick = { showDial = !showDial }) {
                Icon(
                    imageVector = if (showDial) Icons.Default.Keyboard else Icons.Default.Schedule,
                    contentDescription = stringResource(R.string.appointment_form_time_mode_toggle_cd)
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm(
                        String.format(
                            Locale.ROOT,
                            "%02d:%02d",
                            timePickerState.hour,
                            timePickerState.minute
                        )
                    )
                }
            ) {
                Text(confirmText)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    ) {
        Box(modifier = Modifier.verticalScroll(rememberScrollState())) {
            if (showDial) {
                TimePicker(state = timePickerState)
            } else {
                TimeInput(state = timePickerState)
            }
        }
    }
}
