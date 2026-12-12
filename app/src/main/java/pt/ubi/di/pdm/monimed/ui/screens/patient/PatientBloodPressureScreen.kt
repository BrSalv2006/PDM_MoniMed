package pt.ubi.di.pdm.monimed.ui.screens.patient

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import pt.ubi.di.pdm.monimed.R
import pt.ubi.di.pdm.monimed.notifications.SosNotificationDefaults
import pt.ubi.di.pdm.monimed.ui.components.BloodPressureCrisisDialog
import pt.ubi.di.pdm.monimed.ui.components.BloodPressureInputsRow
import pt.ubi.di.pdm.monimed.ui.components.SosEmergencyBottomBar
import pt.ubi.di.pdm.monimed.ui.components.moniMedSafeContentInsets
import pt.ubi.di.pdm.monimed.ui.components.moniMedTopBarInsets
import pt.ubi.di.pdm.monimed.ui.components.statusColor
import pt.ubi.di.pdm.monimed.ui.model.PreviewFixtures
import pt.ubi.di.pdm.monimed.ui.state.BloodPressureReading
import pt.ubi.di.pdm.monimed.ui.state.BloodPressureStatus
import pt.ubi.di.pdm.monimed.ui.state.BloodPressureUi
import pt.ubi.di.pdm.monimed.ui.state.classifyBloodPressure
import pt.ubi.di.pdm.monimed.ui.state.isValidBloodPressureReading
import pt.ubi.di.pdm.monimed.ui.theme.LocalMoniMedStatusColors
import pt.ubi.di.pdm.monimed.ui.theme.MoniMedTheme

/**
 * Blood pressure recording screen for Dependent and Autonomous Patients.
 */
@Composable
fun PatientBloodPressureScreen(
    latestRecord: BloodPressureUi?,
    onRecordBloodPressure: (systolic: Int, diastolic: Int) -> Unit,
    onOpenSos: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    canRecord: Boolean = true,
    onOpenHistory: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val statusColors = LocalMoniMedStatusColors.current
    val systolicState = rememberTextFieldState()
    val diastolicState = rememberTextFieldState()
    var savedMessage by remember { mutableStateOf(false) }
    var crisisSystolic by rememberSaveable { mutableStateOf<Int?>(null) }
    var crisisDiastolic by rememberSaveable { mutableStateOf<Int?>(null) }
    val crisisReading = if (crisisSystolic != null && crisisDiastolic != null) {
        BloodPressureReading(crisisSystolic!!, crisisDiastolic!!)
    } else {
        null
    }

    LaunchedEffect(systolicState.text, diastolicState.text) {
        if (systolicState.text.isNotEmpty() || diastolicState.text.isNotEmpty()) {
            savedMessage = false
        }
    }

    val systolic = systolicState.text.toString().toIntOrNull()
    val diastolic = diastolicState.text.toString().toIntOrNull()
    val inRange = systolic != null && diastolic != null && systolic in 40..280 && diastolic in 30..200
    val orderValid = systolic == null || diastolic == null || systolic > diastolic
    val canSave = canRecord && isValidBloodPressureReading(systolic, diastolic)

    fun submit() {
        if (!canSave || systolic == null || diastolic == null) return
        onRecordBloodPressure(systolic, diastolic)
        systolicState.clearText()
        diastolicState.clearText()
        savedMessage = true
        if (classifyBloodPressure(systolic, diastolic) == BloodPressureStatus.GRADE_3_CRISIS) {
            SosNotificationDefaults.showBpCrisisNotification(context, systolic, diastolic)
            crisisSystolic = systolic
            crisisDiastolic = diastolic
        }
    }

    crisisReading?.let { reading ->
        BloodPressureCrisisDialog(
            systolic = reading.systolic,
            diastolic = reading.diastolic,
            isPatient = true,
            onDismiss = {
                crisisSystolic = null
                crisisDiastolic = null
            },
            onTriggerSos = {
                crisisSystolic = null
                crisisDiastolic = null
                onOpenSos()
            }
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
                    Text(
                        stringResource(R.string.patient_bp_screen_title),
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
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
                .consumeWindowInsets(innerPadding)
                .imePadding()
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Spacer(modifier = Modifier.height(6.dp))

            if (latestRecord != null) {
                val statusColor = latestRecord.status.statusColor(simplifiedForPatient = true)

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics(mergeDescendants = true) {},
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Favorite,
                            contentDescription = null,
                            tint = statusColor,
                            modifier = Modifier.size(30.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.patient_bp_last_label),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = stringResource(
                                    R.string.bp_value_mmhg,
                                    latestRecord.systolic,
                                    latestRecord.diastolic
                                ),
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = latestRecord.recordedLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = statusColor.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = stringResource(latestRecord.status.patientLabelRes),
                                color = statusColor,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            BloodPressureInputsRow(
                systolicState = systolicState,
                diastolicState = diastolicState,
                onDone = ::submit
            )

            if (inRange && !orderValid) {
                Text(
                    text = stringResource(R.string.bp_validation_systolic_gt_diastolic),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (savedMessage) {
                Text(
                    text = stringResource(R.string.patient_bp_saved_success),
                    color = statusColors.success,
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Button(
                onClick = ::submit,
                enabled = canSave,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
            ) {
                Icon(Icons.Default.Check, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.patient_bp_save_button),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }

            if (onOpenHistory != null) {
                OutlinedButton(
                    onClick = onOpenHistory,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Icon(Icons.Default.History, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.patient_bp_history_button),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun PatientBloodPressureScreenPreview() {
    MoniMedTheme {
        PatientBloodPressureScreen(
            latestRecord = PreviewFixtures.bloodPressureRecords.first(),
            onRecordBloodPressure = { _, _ -> },
            onOpenHistory = {},
            onOpenSos = {},
            onNavigateBack = {}
        )
    }
}
