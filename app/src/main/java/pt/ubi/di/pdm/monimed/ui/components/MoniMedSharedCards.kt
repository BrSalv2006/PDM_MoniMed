package pt.ubi.di.pdm.monimed.ui.components

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import pt.ubi.di.pdm.monimed.R
import pt.ubi.di.pdm.monimed.ui.state.AppointmentUi
import pt.ubi.di.pdm.monimed.ui.state.BloodPressureStatus
import pt.ubi.di.pdm.monimed.ui.state.BloodPressureUi
import pt.ubi.di.pdm.monimed.ui.state.MedicationUi
import pt.ubi.di.pdm.monimed.ui.theme.LocalMoniMedStatusColors
import pt.ubi.di.pdm.monimed.ui.theme.SosEmergencyBackground
import java.util.Locale

/** Safe system-bar + display-cutout insets preserving edge-to-edge backgrounds without double IME padding. */
val moniMedSafeContentInsets: WindowInsets
    @Composable get() = WindowInsets.systemBars.union(WindowInsets.displayCutout)

val moniMedTopBarInsets: WindowInsets
    @Composable get() = TopAppBarDefaults.windowInsets.union(
        WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)
    )

val moniMedNavigationBarInsets: WindowInsets
    @Composable get() = NavigationBarDefaults.windowInsets.union(
        WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
    )

/** Resolves the semantic display color for this ESC/ESH blood pressure status tier. */
@Composable
fun BloodPressureStatus.statusColor(simplifiedForPatient: Boolean = false): Color {
    val statusColors = LocalMoniMedStatusColors.current
    return when (this) {
        BloodPressureStatus.LOW -> statusColors.low
        BloodPressureStatus.OPTIMAL,
        BloodPressureStatus.NORMAL -> statusColors.success
        BloodPressureStatus.HIGH_NORMAL ->
            if (simplifiedForPatient) statusColors.success else statusColors.warning
        BloodPressureStatus.GRADE_1,
        BloodPressureStatus.GRADE_2,
        BloodPressureStatus.GRADE_3_CRISIS -> statusColors.sos
    }
}

/** Displays a blood pressure reading summary card shared by caregiver and patient histories. */
@Composable
fun BloodPressureRecordCard(
    record: BloodPressureUi,
    modifier: Modifier = Modifier,
    simplifiedForPatient: Boolean = false,
    onDelete: (() -> Unit)? = null
) {
    val badgeColor = record.status.statusColor(simplifiedForPatient = simplifiedForPatient)
    val badgeLabelRes = if (simplifiedForPatient) {
        record.status.patientLabelRes
    } else {
        record.status.labelRes
    }
    Card(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = badgeColor.copy(alpha = 0.14f),
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Favorite,
                    contentDescription = null,
                    tint = badgeColor,
                    modifier = Modifier.padding(12.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.bp_value_mmhg, record.systolic, record.diastolic),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = record.recordedLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = badgeColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = stringResource(badgeLabelRes),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = badgeColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
            if (onDelete != null) {
                Spacer(modifier = Modifier.width(4.dp))
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = stringResource(R.string.action_delete),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

/** Shared centered numeric systolic/diastolic inputs for Patient and Caregiver BP recording forms. */
@Composable
fun BloodPressureInputsRow(
    systolicState: TextFieldState,
    diastolicState: TextFieldState,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedTextField(
            state = systolicState,
            label = { Text(stringResource(R.string.patient_bp_systolic_label)) },
            placeholder = {
                Text(
                    text = stringResource(R.string.patient_bp_systolic_placeholder),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            inputTransformation = digitsOnlyTransformation(maxLength = 3),
            lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Next
            ),
            textStyle = MaterialTheme.typography.headlineSmall.copy(
                textAlign = TextAlign.Center,
                fontWeight = FontWeight.Bold
            ),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.weight(1f)
        )

        OutlinedTextField(
            state = diastolicState,
            label = { Text(stringResource(R.string.patient_bp_diastolic_label)) },
            placeholder = {
                Text(
                    text = stringResource(R.string.patient_bp_diastolic_placeholder),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            inputTransformation = digitsOnlyTransformation(maxLength = 3),
            lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Done
            ),
            onKeyboardAction = { performDefaultAction ->
                onDone()
                performDefaultAction()
            },
            textStyle = MaterialTheme.typography.headlineSmall.copy(
                textAlign = TextAlign.Center,
                fontWeight = FontWeight.Bold
            ),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.weight(1f)
        )
    }
}

/** Urgent modal alert shown when a recorded blood pressure reaches ESC/ESH Grade 3 (Crisis). */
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

/** Shared schedule-slot toggle chips + primary mark/undo button reused across Patient & Caregiver screens. */
@Composable
fun MedicationDoseToggleControls(
    medication: MedicationUi,
    onToggleTaken: (MedicationUi, slot: String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val statusColors = LocalMoniMedStatusColors.current
    Column(modifier = modifier.fillMaxWidth()) {
        if (medication.schedules.size > 1) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                medication.schedules.forEach { slot ->
                    val isTaken = slot in medication.takenSlotsToday
                    val slotCd = stringResource(
                        if (isTaken) {
                            R.string.patient_meds_slot_taken_cd
                        } else {
                            R.string.patient_meds_slot_pending_cd
                        },
                        slot
                    )
                    FilterChip(
                        selected = isTaken,
                        onClick = { onToggleTaken(medication, slot) },
                        label = {
                            Text(
                                text = slot,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (isTaken) {
                                    Icons.Default.CheckCircle
                                } else {
                                    Icons.Default.Schedule
                                },
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = statusColors.success.copy(alpha = 0.14f),
                            selectedLabelColor = statusColors.success,
                            selectedLeadingIconColor = statusColors.success
                        ),
                        modifier = Modifier.semantics { contentDescription = slotCd }
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        val nextPendingSlot = medication.schedules.firstOrNull { it !in medication.takenSlotsToday }
        if (medication.takenToday) {
            val undoSlot = medication.schedules.lastOrNull()
            OutlinedButton(
                onClick = { onToggleTaken(medication, undoSlot) },
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = statusColors.success
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.patient_meds_taken_undo),
                    color = statusColors.success,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } else {
            val buttonLabel = if (nextPendingSlot != null) {
                stringResource(R.string.patient_meds_mark_slot_taken, nextPendingSlot)
            } else {
                stringResource(R.string.patient_meds_mark_taken)
            }
            Button(
                onClick = { onToggleTaken(medication, nextPendingSlot) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
            ) {
                Text(
                    text = buttonLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** Displays a scheduled medical appointment with edit and delete actions. */
@Composable
fun AppointmentCard(
    appointment: AppointmentUi,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showDeleteDialog by remember(appointment.id) { mutableStateOf(false) }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(text = stringResource(R.string.appointment_delete_dialog_title)) },
            text = {
                Text(
                    text = stringResource(R.string.appointment_delete_dialog_body, appointment.specialty),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        onDelete()
                    }
                ) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        color = MaterialTheme.colorScheme.error,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        )
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                modifier = Modifier.width(68.dp)
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = appointment.shortDate,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = appointment.time,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .semantics(mergeDescendants = true) {}
            ) {
                Text(
                    text = appointment.specialty,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = appointment.location,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (!appointment.notes.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = appointment.notes,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                IconButton(onClick = onEdit) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = stringResource(R.string.action_edit),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = { showDeleteDialog = true }) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = stringResource(R.string.action_delete),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

/** Confirms signing out or switching accounts, warning about unsynced local changes when present. */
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

/** Prompts the user to enable Android 14+ full-screen intent alerts on the lockscreen. */
@Composable
fun FullScreenIntentWarningCard(
    title: String,
    body: String,
    buttonText: String,
    modifier: Modifier = Modifier,
    onGrantClick: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val statusColors = LocalMoniMedStatusColors.current
    val handleClick = onGrantClick ?: {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val intent = Intent(
                Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                "package:${context.packageName}".toUri()
            )
            try {
                context.startActivity(intent)
            } catch (_: ActivityNotFoundException) {
            }
        }
    }
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = statusColors.warning.copy(alpha = 0.14f)
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.NotificationsActive,
                    contentDescription = null,
                    tint = statusColors.warning
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = handleClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = statusColors.warning,
                    contentColor = Color.White
                ),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = buttonText,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** Displays centered informational and error feedback banners on authentication forms. */
@Composable
fun AuthMessageBanners(
    infoMessage: String?,
    errorMessage: String?,
    modifier: Modifier = Modifier
) {
    val statusColors = LocalMoniMedStatusColors.current
    if (!infoMessage.isNullOrBlank()) {
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = infoMessage,
            style = MaterialTheme.typography.bodyMedium,
            color = statusColors.success,
            textAlign = TextAlign.Center,
            modifier = modifier.fillMaxWidth()
        )
    }
    if (!errorMessage.isNullOrBlank()) {
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = errorMessage,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
            textAlign = TextAlign.Center,
            modifier = modifier.fillMaxWidth()
        )
    }
}

/** Shared blood pressure deletion confirmation dialog used across Caregiver and Autonomous history screens. */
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

/** Shared 24-hour Material 3 time picker dialog with dial/keyboard toggle. */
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
    var showDial by remember { mutableStateOf(true) }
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
        if (showDial) {
            TimePicker(state = timePickerState)
        } else {
            TimeInput(state = timePickerState)
        }
    }
}
