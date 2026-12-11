package pt.ubi.di.pdm.monimed.ui.screens.caregiver

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import pt.ubi.di.pdm.monimed.R
import pt.ubi.di.pdm.monimed.ui.components.BloodPressureCrisisDialog
import pt.ubi.di.pdm.monimed.ui.components.BloodPressureInputsRow
import pt.ubi.di.pdm.monimed.ui.components.BloodPressureRecordCard
import pt.ubi.di.pdm.monimed.ui.components.PatientDropdownSelector
import pt.ubi.di.pdm.monimed.ui.components.ScreenHeader
import pt.ubi.di.pdm.monimed.ui.components.moniMedSafeContentInsets
import pt.ubi.di.pdm.monimed.ui.model.PreviewFixtures
import pt.ubi.di.pdm.monimed.ui.state.BloodPressureStatus
import pt.ubi.di.pdm.monimed.ui.state.BloodPressureUi
import pt.ubi.di.pdm.monimed.ui.state.PatientUi
import pt.ubi.di.pdm.monimed.ui.state.classifyBloodPressure
import pt.ubi.di.pdm.monimed.ui.theme.MoniMedTheme

/**
 * Caregiver blood pressure history screen filtered by patient, with add and delete support.
 */
@Composable
fun CaregiverBloodPressureScreen(
    patients: List<PatientUi>,
    records: List<BloodPressureUi>,
    modifier: Modifier = Modifier,
    onRecordBloodPressure: (patientId: String, systolic: Int, diastolic: Int) -> Unit = { _, _, _ -> },
    onDeleteBloodPressure: ((String) -> Unit)? = null
) {
    var selectedPatientId by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedPatient = remember(patients, selectedPatientId) {
        patients.firstOrNull { it.id == selectedPatientId } ?: patients.firstOrNull()
    }
    var showAddDialog by remember { mutableStateOf(false) }
    var crisisReading by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var pendingDeleteRecord by remember { mutableStateOf<BloodPressureUi?>(null) }

    val filteredRecords = remember(records, selectedPatient) {
        val patient = selectedPatient
        if (patient == null) records else records.filter { it.patientId == patient.id }
    }

    if (showAddDialog && patients.isNotEmpty()) {
        var dialogPatientId by remember(selectedPatient?.id) {
            mutableStateOf(selectedPatient?.id ?: patients.first().id)
        }
        val dialogPatient = patients.firstOrNull { it.id == dialogPatientId } ?: patients.first()
        val systolicState = rememberTextFieldState()
        val diastolicState = rememberTextFieldState()
        val systolic = systolicState.text.toString().toIntOrNull()
        val diastolic = diastolicState.text.toString().toIntOrNull()
        val inRange = systolic != null && diastolic != null && systolic in 40..280 && diastolic in 30..200
        val orderValid = systolic == null || diastolic == null || systolic > diastolic
        val canSave = inRange && orderValid

        fun submit() {
            if (!canSave) return
            onRecordBloodPressure(dialogPatient.id, systolic, diastolic)
            showAddDialog = false
            if (classifyBloodPressure(systolic, diastolic) == BloodPressureStatus.GRADE_3_CRISIS) {
                crisisReading = systolic to diastolic
            }
        }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = {
                Text(
                    text = stringResource(R.string.bp_dialog_add_title),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    PatientDropdownSelector(
                        patients = patients,
                        selectedPatient = dialogPatient,
                        onPatientSelected = { dialogPatientId = it.id }
                    )
                    BloodPressureInputsRow(
                        systolicState = systolicState,
                        diastolicState = diastolicState,
                        onDone = ::submit
                    )
                    if (inRange && !orderValid) {
                        Text(
                            text = stringResource(R.string.bp_validation_systolic_gt_diastolic),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = ::submit,
                    enabled = canSave
                ) {
                    Text(
                        text = stringResource(R.string.action_save),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showAddDialog = false }) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        )
    }

    crisisReading?.let { (sys, dia) ->
        BloodPressureCrisisDialog(
            systolic = sys,
            diastolic = dia,
            isPatient = false,
            onDismiss = { crisisReading = null }
        )
    }

    pendingDeleteRecord?.let { record ->
        AlertDialog(
            onDismissRequest = { pendingDeleteRecord = null },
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
                    onClick = {
                        pendingDeleteRecord = null
                        onDeleteBloodPressure?.invoke(record.id)
                    },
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
                OutlinedButton(onClick = { pendingDeleteRecord = null }) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = moniMedSafeContentInsets,
        floatingActionButton = {
            if (patients.isNotEmpty()) {
                FloatingActionButton(
                    onClick = { showAddDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = stringResource(R.string.bp_add_cd)
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            ScreenHeader(
                title = stringResource(R.string.bp_screen_title),
                subtitle = pluralStringResource(
                    R.plurals.bp_subtitle_count,
                    filteredRecords.size,
                    filteredRecords.size
                )
            )

            if (patients.isNotEmpty()) {
                PatientDropdownSelector(
                    patients = patients,
                    selectedPatient = selectedPatient,
                    onPatientSelected = { selectedPatientId = it.id },
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                )
            }

            if (filteredRecords.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.Favorite,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.dashboard_no_bp_records),
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(contentType = "spacer_top") { Spacer(modifier = Modifier.height(4.dp)) }

                    items(
                        items = filteredRecords,
                        key = { it.id },
                        contentType = { "bp_record" }
                    ) { record ->
                        BloodPressureRecordCard(
                            record = record,
                            onDelete = if (onDeleteBloodPressure != null) {
                                { pendingDeleteRecord = record }
                            } else {
                                null
                            }
                        )
                    }

                    item(contentType = "spacer_bottom") { Spacer(modifier = Modifier.height(80.dp)) }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun CaregiverBloodPressureScreenPreview() {
    MoniMedTheme {
        CaregiverBloodPressureScreen(
            patients = PreviewFixtures.patients,
            records = PreviewFixtures.bloodPressureRecords
        )
    }
}
