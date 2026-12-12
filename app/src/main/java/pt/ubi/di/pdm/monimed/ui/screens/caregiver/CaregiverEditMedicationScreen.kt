package pt.ubi.di.pdm.monimed.ui.screens.caregiver

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import pt.ubi.di.pdm.monimed.R
import pt.ubi.di.pdm.monimed.ui.components.MoniMedTimePickerDialog
import pt.ubi.di.pdm.monimed.ui.components.PatientDropdownSelector
import pt.ubi.di.pdm.monimed.ui.components.digitsOnlyTransformation
import pt.ubi.di.pdm.monimed.ui.components.moniMedSafeContentInsets
import pt.ubi.di.pdm.monimed.ui.components.moniMedTopBarInsets
import pt.ubi.di.pdm.monimed.ui.model.PreviewFixtures
import pt.ubi.di.pdm.monimed.ui.state.MedicationUi
import pt.ubi.di.pdm.monimed.ui.state.PatientUi
import pt.ubi.di.pdm.monimed.ui.theme.MoniMedTheme
import java.util.Locale

/**
 * Shared medication creation and editing form supporting multiple daily schedules.
 */
@Composable
fun CaregiverEditMedicationScreen(
    onSave: (
        patientId: String,
        name: String,
        dosage: String,
        schedules: List<String>,
        currentStock: Int,
        minimumStock: Int
    ) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    existingMedication: MedicationUi? = null,
    patients: List<PatientUi> = emptyList(),
    initialPatientId: String? = null,
    showPatientSelector: Boolean = true
) {
    val isEditing = existingMedication != null

    var selectedPatientId by rememberSaveable(existingMedication?.id, initialPatientId) {
        mutableStateOf(existingMedication?.patientId ?: initialPatientId)
    }
    val selectedPatient = remember(patients, selectedPatientId) {
        patients.firstOrNull { it.id == selectedPatientId } ?: patients.firstOrNull()
    }
    val schedules = rememberSaveable(
        existingMedication?.id,
        saver = listSaver(
            save = { it.toList() },
            restore = { it.toMutableStateList() }
        )
    ) {
        mutableStateListOf<String>().apply {
            addAll(existingMedication?.schedules ?: listOf("08:00"))
        }
    }
    var showTimePicker by remember { mutableStateOf(false) }

    key(existingMedication?.id) {
        val nameState = rememberTextFieldState(existingMedication?.name.orEmpty())
        val dosageState = rememberTextFieldState(existingMedication?.dosage.orEmpty())
        val currentStockState = rememberTextFieldState(
            existingMedication?.currentStock?.toString() ?: "20"
        )
        val minimumStockState = rememberTextFieldState(
            existingMedication?.minimumStock?.toString() ?: "5"
        )

        val currentStock = currentStockState.text.toString().toIntOrNull()
        val minimumStock = minimumStockState.text.toString().toIntOrNull()
        val canSave = nameState.text.isNotBlank() &&
            dosageState.text.isNotBlank() &&
            schedules.isNotEmpty() &&
            currentStock != null &&
            minimumStock != null &&
            (!showPatientSelector || selectedPatient != null)

        fun submit() {
            val patientId = selectedPatient?.id
                ?: existingMedication?.patientId
                ?: initialPatientId
                ?: return
            if (!canSave) return
            onSave(
                patientId,
                nameState.text.toString().trim(),
                dosageState.text.toString().trim(),
                schedules.toList(),
                currentStock,
                minimumStock
            )
        }

        if (showTimePicker) {
            MoniMedTimePickerDialog(
                title = stringResource(R.string.edit_med_add_time_dialog_title),
                confirmText = stringResource(R.string.action_add),
                initialHour = 8,
                initialMinute = 0,
                onConfirm = { formatted ->
                    if (formatted !in schedules) {
                        schedules.add(formatted)
                        schedules.sort()
                    }
                    showTimePicker = false
                },
                onDismiss = { showTimePicker = false }
            )
        }

        Scaffold(
            modifier = modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = moniMedSafeContentInsets,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            stringResource(
                                if (isEditing) R.string.edit_med_title_edit else R.string.edit_med_title_new
                            )
                        )
                    },
                    windowInsets = moniMedTopBarInsets,
                    navigationIcon = {
                        IconButton(onClick = onNavigateBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.action_back)
                            )
                        }
                    }
                )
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
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Spacer(modifier = Modifier.height(6.dp))

                if (!isEditing && showPatientSelector && patients.isNotEmpty()) {
                    PatientDropdownSelector(
                        patients = patients,
                        selectedPatient = selectedPatient,
                        onPatientSelected = { selectedPatientId = it.id }
                    )
                }

                OutlinedTextField(
                    state = nameState,
                    label = { Text(stringResource(R.string.edit_med_name_label)) },
                    placeholder = { Text(stringResource(R.string.edit_med_name_placeholder)) },
                    leadingIcon = { Icon(Icons.Default.Medication, contentDescription = null) },
                    lineLimits = TextFieldLineLimits.SingleLine,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Next
                    ),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    state = dosageState,
                    label = { Text(stringResource(R.string.med_detail_dosage)) },
                    placeholder = { Text(stringResource(R.string.edit_med_dosage_placeholder)) },
                    lineLimits = TextFieldLineLimits.SingleLine,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.edit_med_daily_schedules),
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.semantics { heading() }
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        schedules.forEach { slot ->
                            InputChip(
                                selected = true,
                                onClick = { if (schedules.size > 1) schedules.remove(slot) },
                                label = { Text(text = slot, maxLines = 1, softWrap = false) },
                                trailingIcon = if (schedules.size > 1) {
                                    {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = stringResource(R.string.edit_med_remove_schedule_cd)
                                        )
                                    }
                                } else {
                                    null
                                }
                            )
                        }

                        OutlinedButton(
                            onClick = { showTimePicker = true },
                            shape = MaterialTheme.shapes.small
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.edit_med_add_hour_button),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        state = currentStockState,
                        label = { Text(stringResource(R.string.med_detail_current_stock)) },
                        inputTransformation = digitsOnlyTransformation(maxLength = 4),
                        lineLimits = TextFieldLineLimits.SingleLine,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Next
                        ),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.weight(1f)
                    )

                    OutlinedTextField(
                        state = minimumStockState,
                        label = { Text(stringResource(R.string.med_detail_min_stock)) },
                        inputTransformation = digitsOnlyTransformation(maxLength = 4),
                        lineLimits = TextFieldLineLimits.SingleLine,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done
                        ),
                        onKeyboardAction = { performDefaultAction ->
                            submit()
                            performDefaultAction()
                        },
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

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
                        .height(54.dp)
                ) {
                    Icon(Icons.Default.Check, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(
                            if (isEditing) R.string.action_save_changes else R.string.edit_med_add_button
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun CaregiverEditMedicationScreenPreview() {
    MoniMedTheme {
        CaregiverEditMedicationScreen(
            patients = PreviewFixtures.patients,
            onSave = { _, _, _, _, _, _ -> },
            onNavigateBack = {}
        )
    }
}
