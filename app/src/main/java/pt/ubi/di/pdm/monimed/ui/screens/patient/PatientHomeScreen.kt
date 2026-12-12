package pt.ubi.di.pdm.monimed.ui.screens.patient

import android.app.NotificationManager
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.seconds
import pt.ubi.di.pdm.monimed.R
import pt.ubi.di.pdm.monimed.data.sync.normalizePortuguesePhone
import pt.ubi.di.pdm.monimed.ui.components.FullScreenIntentWarningCard
import pt.ubi.di.pdm.monimed.ui.components.SignOutConfirmDialog
import pt.ubi.di.pdm.monimed.ui.components.SosEmergencyBottomBar
import pt.ubi.di.pdm.monimed.ui.components.digitsOnlyTransformation
import pt.ubi.di.pdm.monimed.ui.components.isIgnoringBatteryOptimizations
import pt.ubi.di.pdm.monimed.ui.components.moniMedSafeContentInsets
import pt.ubi.di.pdm.monimed.ui.components.moniMedTopBarInsets
import pt.ubi.di.pdm.monimed.ui.components.openBatteryOptimizationSettings
import pt.ubi.di.pdm.monimed.ui.components.openOverlayPermissionSettings
import pt.ubi.di.pdm.monimed.ui.model.PreviewFixtures
import pt.ubi.di.pdm.monimed.ui.state.AppointmentUi
import pt.ubi.di.pdm.monimed.ui.state.BloodPressureUi
import pt.ubi.di.pdm.monimed.ui.state.MedicationUi
import pt.ubi.di.pdm.monimed.ui.state.findCurrentDueMedicationSlot
import pt.ubi.di.pdm.monimed.ui.theme.LocalMoniMedStatusColors
import pt.ubi.di.pdm.monimed.ui.theme.MoniMedTheme
import pt.ubi.di.pdm.monimed.ui.viewmodel.CaregiverUnlockResult
import java.time.LocalTime
import java.time.LocalDateTime

/**
 * Accessible home screen shared by Dependent and Autonomous Patients.
 */
@Composable
fun PatientHomeScreen(
    patientName: String,
    isAutonomous: Boolean,
    medications: List<MedicationUi>,
    nextAppointment: AppointmentUi?,
    latestBloodPressure: BloodPressureUi?,
    onOpenMedications: () -> Unit,
    onMarkNextDoseGroup: (scheduledAt: LocalDateTime, List<MedicationUi>) -> Unit,
    onOpenBloodPressure: () -> Unit,
    onOpenAppointments: () -> Unit,
    onOpenSos: () -> Unit,
    modifier: Modifier = Modifier,
    autonomousSosPhone: String = "",
    fallDetectionEnabled: Boolean = true,
    needsRemoteReauth: Boolean = false,
    onUpdateSosPhone: (String) -> Unit = {},
    onUpdateFallDetection: (Boolean) -> Unit = {},
    onVerifyCaregiverPin: suspend (String) -> CaregiverUnlockResult = { CaregiverUnlockResult.InvalidCode },
    onCheckPendingUploads: suspend () -> Boolean = { false },
    onSignOut: () -> Unit = {},
    currentTimeOverride: LocalTime? = null,
    notificationSettings: @Composable () -> Unit = {}
) {
    val context = LocalContext.current
    val statusColors = LocalMoniMedStatusColors.current
    val scope = rememberCoroutineScope()
    var showAccountDialog by remember { mutableStateOf(false) }
    var showCaregiverUnlockDialog by remember { mutableStateOf(false) }
    var showSignOutConfirmDialog by remember { mutableStateOf(false) }
    var hasUnsyncedChanges by remember { mutableStateOf(false) }
    var needsFullScreenIntentPermission by remember(fallDetectionEnabled) {
        mutableStateOf(
            if (fallDetectionEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val nm = context.getSystemService(NotificationManager::class.java)
                nm != null && !nm.canUseFullScreenIntent()
            } else {
                false
            }
        )
    }
    var needsOverlayPermission by remember(fallDetectionEnabled) {
        mutableStateOf(fallDetectionEnabled && !Settings.canDrawOverlays(context))
    }
    var needsBatteryExemption by remember {
        mutableStateOf(!isIgnoringBatteryOptimizations(context))
    }
    var currentTime by remember { mutableStateOf(LocalDateTime.now()) }
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(lifecycleOwner, currentTimeOverride) {
        if (currentTimeOverride != null) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            currentTime = LocalDateTime.now()
            while (true) {
                delay(30.seconds)
                currentTime = LocalDateTime.now()
            }
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        currentTime = LocalDateTime.now()
        if (fallDetectionEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val nm = context.getSystemService(NotificationManager::class.java)
            needsFullScreenIntentPermission = nm != null && !nm.canUseFullScreenIntent()
        } else {
            needsFullScreenIntentPermission = false
        }
        needsOverlayPermission = fallDetectionEnabled && !Settings.canDrawOverlays(context)
        needsBatteryExemption = !isIgnoringBatteryOptimizations(context)
    }
    val activeMedications = remember(medications) { medications.filter { it.isActive } }
    val dueSlot = remember(activeMedications, currentTime, currentTimeOverride) {
        findCurrentDueMedicationSlot(
            medications = activeMedications,
            now = currentTimeOverride?.let { currentTime.toLocalDate().atTime(it) } ?: currentTime
        )
    }
    val hasPendingDosesToday = remember(activeMedications) {
        activeMedications.any { !it.takenToday }
    }

    if (!isAutonomous && showAccountDialog) {
        AlertDialog(
            onDismissRequest = { showAccountDialog = false },
            title = { Text(stringResource(R.string.settings_title)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    notificationSettings()
                }
            },
            confirmButton = {
                TextButton(onClick = { showAccountDialog = false }) {
                    Text(stringResource(R.string.action_close))
                }
            }
        )
    }

    if (isAutonomous && showAccountDialog) {
        val editedSosPhoneState = rememberTextFieldState(autonomousSosPhone)
        var editedFallDetection by remember(fallDetectionEnabled) {
            mutableStateOf(fallDetectionEnabled)
        }
        val cleanedSosPhone = editedSosPhoneState.text.toString().trim()
        val normalizedSosPhone = if (cleanedSosPhone.isEmpty()) null else normalizePortuguesePhone(cleanedSosPhone)
        val isSosPhoneValid = cleanedSosPhone.isEmpty() || normalizedSosPhone != null

        fun saveSosAndClose() {
            if (!isSosPhoneValid) return
            val targetPhone = normalizedSosPhone.orEmpty()
            if (targetPhone != autonomousSosPhone.trim()) {
                onUpdateSosPhone(targetPhone)
            }
            if (editedFallDetection != fallDetectionEnabled) {
                onUpdateFallDetection(editedFallDetection)
            }
            showAccountDialog = false
        }
        AlertDialog(
            onDismissRequest = { showAccountDialog = false },
            title = { Text(stringResource(R.string.patient_my_account_cd), fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    notificationSettings()
                    Text(
                        text = stringResource(R.string.patient_sos_contact_title),
                        style = MaterialTheme.typography.labelLarge
                    )
                    OutlinedTextField(
                        state = editedSosPhoneState,
                        label = { Text(stringResource(R.string.patient_sos_phone_field)) },
                        isError = !isSosPhoneValid,
                        supportingText = if (!isSosPhoneValid) {
                            { Text(stringResource(R.string.auth_error_invalid_phone_format)) }
                        } else {
                            null
                        },
                        lineLimits = TextFieldLineLimits.SingleLine,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Phone,
                            imeAction = ImeAction.Done
                        ),
                        onKeyboardAction = { performDefaultAction ->
                            saveSosAndClose()
                            performDefaultAction()
                        },
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.settings_fall_detection_title),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = editedFallDetection,
                            onCheckedChange = { editedFallDetection = it }
                        )
                    }
                    TextButton(
                        onClick = {
                            scope.launch {
                                hasUnsyncedChanges = onCheckPendingUploads()
                                showAccountDialog = false
                                showSignOutConfirmDialog = true
                            }
                        },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text(
                            stringResource(R.string.patient_switch_account_button),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = ::saveSosAndClose,
                    enabled = isSosPhoneValid,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showAccountDialog = false }) {
                    Text(stringResource(R.string.action_close))
                }
            }
        )
    }

    if (!isAutonomous && showCaregiverUnlockDialog) {
        val pinInputState = rememberTextFieldState()
        var pinErrorRes by remember { mutableStateOf<Int?>(null) }
        var isVerifyingPin by remember { mutableStateOf(false) }

        fun verifyAndProceedToSignOut() {
            if (isVerifyingPin) return
            val entered = pinInputState.text.toString().trim()
            if (entered.length != 6) {
                pinErrorRes = R.string.dependent_caregiver_unlock_invalid_pin
                return
            }
            scope.launch {
                isVerifyingPin = true
                pinErrorRes = null
                try {
                    when (onVerifyCaregiverPin(entered)) {
                        CaregiverUnlockResult.Valid -> {
                            showCaregiverUnlockDialog = false
                            hasUnsyncedChanges = onCheckPendingUploads()
                            showSignOutConfirmDialog = true
                        }
                        CaregiverUnlockResult.InvalidCode -> {
                            pinErrorRes = R.string.dependent_caregiver_unlock_invalid_pin
                        }
                        CaregiverUnlockResult.RateLimited -> {
                            pinErrorRes = R.string.dependent_caregiver_unlock_rate_limited
                        }
                        CaregiverUnlockResult.NetworkError -> {
                            pinErrorRes = R.string.dependent_caregiver_unlock_network_error
                        }
                    }
                } finally {
                    isVerifyingPin = false
                }
            }
        }
        AlertDialog(
            onDismissRequest = {
                if (!isVerifyingPin) showCaregiverUnlockDialog = false
            },
            title = {
                Text(
                    stringResource(R.string.dependent_caregiver_unlock_title),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = stringResource(R.string.dependent_caregiver_unlock_body),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        state = pinInputState,
                        label = { Text(stringResource(R.string.dependent_caregiver_unlock_pin_label)) },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.pin_input_placeholder),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        },
                        enabled = !isVerifyingPin,
                        inputTransformation = digitsOnlyTransformation(maxLength = 6),
                        lineLimits = TextFieldLineLimits.SingleLine,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done
                        ),
                        onKeyboardAction = { performDefaultAction ->
                            verifyAndProceedToSignOut()
                            performDefaultAction()
                        },
                        textStyle = MaterialTheme.typography.headlineSmall.copy(
                            textAlign = TextAlign.Center,
                            fontWeight = FontWeight.Bold
                        ),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    )
                    pinErrorRes?.let { errorRes ->
                        Text(
                            text = stringResource(errorRes),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = ::verifyAndProceedToSignOut,
                    enabled = !isVerifyingPin,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    if (isVerifyingPin) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.onError,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.dependent_caregiver_unlock_confirm),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showCaregiverUnlockDialog = false },
                    enabled = !isVerifyingPin
                ) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        )
    }

    if (showSignOutConfirmDialog) {
        SignOutConfirmDialog(
            title = stringResource(R.string.patient_switch_account_title),
            confirmBody = stringResource(R.string.patient_switch_account_confirm_body),
            pendingWarning = stringResource(R.string.patient_switch_account_pending_warning),
            confirmButtonText = stringResource(R.string.patient_switch_account_confirm_button),
            hasPendingChanges = hasUnsyncedChanges,
            onConfirm = {
                showSignOutConfirmDialog = false
                onSignOut()
            },
            onDismiss = { showSignOutConfirmDialog = false }
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = moniMedSafeContentInsets,
        topBar = {
            TopAppBar(
                windowInsets = moniMedTopBarInsets,
                title = {
                    Column(
                        modifier = if (!isAutonomous) {
                            Modifier.combinedClickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {},
                                onLongClick = { showCaregiverUnlockDialog = true }
                            )
                        } else {
                            Modifier
                        }
                    ) {
                        Text(
                            text = stringResource(R.string.label_greeting, patientName),
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = stringResource(
                                if (isAutonomous) {
                                    R.string.patient_mode_autonomous
                                } else {
                                    R.string.patient_mode_dependent
                                }
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { showAccountDialog = true }) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = stringResource(R.string.settings_title)
                        )
                    }
                }
            )
        },
        bottomBar = {
            SosEmergencyBottomBar(onSosClick = onOpenSos)
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Spacer(modifier = Modifier.height(4.dp))

            if (fallDetectionEnabled && needsFullScreenIntentPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                FullScreenIntentWarningCard(
                    title = stringResource(R.string.fall_fsi_prompt_title),
                    body = stringResource(R.string.fall_fsi_prompt_body),
                    buttonText = stringResource(R.string.settings_fsi_button)
                )
            }

            if (fallDetectionEnabled && needsOverlayPermission) {
                FullScreenIntentWarningCard(
                    title = stringResource(R.string.fall_overlay_prompt_title),
                    body = stringResource(R.string.fall_overlay_prompt_body),
                    buttonText = stringResource(R.string.fall_overlay_prompt_button),
                    onGrantClick = { openOverlayPermissionSettings(context) }
                )
            }

            if (needsBatteryExemption) {
                FullScreenIntentWarningCard(
                    title = stringResource(R.string.battery_warning_title),
                    body = stringResource(R.string.battery_warning_body),
                    buttonText = stringResource(R.string.battery_warning_button),
                    onGrantClick = { openBatteryOptimizationSettings(context) }
                )
            }

            if (needsRemoteReauth) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = statusColors.warning.copy(alpha = 0.14f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudOff,
                            contentDescription = null,
                            tint = statusColors.warning
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(
                                if (isAutonomous) {
                                    R.string.patient_reauth_autonomous
                                } else {
                                    R.string.patient_reauth_dependent
                                }
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Next dose highlight card (shown only within [-30m, +2h] of scheduled intake time)
            val allDosesDoneToday = dueSlot == null && !hasPendingDosesToday
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(
                    containerColor = when {
                        allDosesDoneToday -> statusColors.success.copy(alpha = 0.12f)
                        dueSlot != null -> MaterialTheme.colorScheme.primaryContainer
                        else -> MaterialTheme.colorScheme.surface
                    }
                )
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (allDosesDoneToday) {
                                Icons.Default.CheckCircle
                            } else {
                                Icons.Default.Schedule
                            },
                            contentDescription = null,
                            tint = if (allDosesDoneToday) {
                                statusColors.success
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = when {
                                dueSlot != null ->
                                    stringResource(R.string.patient_next_dose_slot, dueSlot.slot)
                                allDosesDoneToday ->
                                    stringResource(R.string.patient_meds_up_to_date)
                                else ->
                                    stringResource(R.string.patient_no_meds_due_now_title)
                            },
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.semantics { heading() }
                        )
                    }

                    if (dueSlot != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        dueSlot.medications.forEach { med ->
                            Text(
                                text = stringResource(R.string.patient_dose_bullet, med.name, med.dosage),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(vertical = 2.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = { onMarkNextDoseGroup(dueSlot.scheduledAt, dueSlot.medications) },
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
                                text = stringResource(R.string.patient_confirm_dose_now),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(
                                if (allDosesDoneToday) {
                                    R.string.patient_all_doses_recorded
                                } else {
                                    R.string.patient_no_meds_due_now_body
                                }
                            ),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            val activeCount = activeMedications.size
            val pendingCount = remember(activeMedications) {
                activeMedications.count { !it.takenToday }
            }
            AccessibleActionCard(
                icon = Icons.Default.Medication,
                title = stringResource(R.string.patient_my_meds_title),
                subtitle = stringResource(
                    R.string.common_summary_pair,
                    pluralStringResource(R.plurals.patient_my_meds_active, activeCount, activeCount),
                    pluralStringResource(R.plurals.patient_my_meds_pending, pendingCount, pendingCount)
                ),
                accentColor = MaterialTheme.colorScheme.primary,
                onClick = onOpenMedications
            )

            AccessibleActionCard(
                icon = Icons.Default.Favorite,
                title = stringResource(R.string.bp_screen_title),
                subtitle = if (latestBloodPressure != null) {
                    stringResource(
                        R.string.patient_bp_last_summary,
                        latestBloodPressure.systolic,
                        latestBloodPressure.diastolic,
                        stringResource(latestBloodPressure.status.patientLabelRes)
                    )
                } else {
                    stringResource(R.string.patient_bp_record_today)
                },
                accentColor = statusColors.success,
                onClick = onOpenBloodPressure
            )

            if (isAutonomous) {
                AccessibleActionCard(
                    icon = Icons.Default.CalendarMonth,
                    title = stringResource(R.string.patient_my_appointments_title),
                    subtitle = if (nextAppointment != null) {
                        stringResource(
                            R.string.patient_next_appointment_summary,
                            nextAppointment.specialty,
                            nextAppointment.shortDate,
                            nextAppointment.time
                        )
                    } else {
                        stringResource(R.string.patient_manage_appointments)
                    },
                    accentColor = MaterialTheme.colorScheme.tertiary,
                    onClick = onOpenAppointments
                )
            } else if (nextAppointment != null) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics(mergeDescendants = true) {},
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.dashboard_next_appointment_title),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = stringResource(
                                    R.string.patient_dependent_next_appointment_detail,
                                    nextAppointment.specialty,
                                    nextAppointment.date,
                                    nextAppointment.time
                                ),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = nextAppointment.location,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun AccessibleActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accentColor: Color,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = accentColor.copy(alpha = 0.14f),
                modifier = Modifier.size(60.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.padding(14.dp)
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun PatientHomeScreenPreview() {
    MoniMedTheme {
        PatientHomeScreen(
            patientName = PreviewFixtures.patients.first().name,
            isAutonomous = false,
            medications = PreviewFixtures.medications.take(2),
            nextAppointment = PreviewFixtures.appointments.first(),
            latestBloodPressure = PreviewFixtures.bloodPressureRecords.first(),
            onOpenMedications = {},
            onMarkNextDoseGroup = { _, _ -> },
            onOpenBloodPressure = {},
            onOpenAppointments = {},
            onOpenSos = {},
            onSignOut = {}
        )
    }
}
