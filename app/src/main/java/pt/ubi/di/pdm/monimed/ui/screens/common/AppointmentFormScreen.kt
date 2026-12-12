package pt.ubi.di.pdm.monimed.ui.screens.common

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import pt.ubi.di.pdm.monimed.R
import pt.ubi.di.pdm.monimed.data.repository.parseAppointmentDate
import pt.ubi.di.pdm.monimed.data.repository.parseAppointmentDateMillisOrToday
import pt.ubi.di.pdm.monimed.ui.components.MoniMedTimePickerDialog
import pt.ubi.di.pdm.monimed.ui.components.PatientDropdownSelector
import pt.ubi.di.pdm.monimed.ui.components.moniMedSafeContentInsets
import pt.ubi.di.pdm.monimed.ui.components.moniMedTopBarInsets
import pt.ubi.di.pdm.monimed.ui.model.PreviewFixtures
import pt.ubi.di.pdm.monimed.ui.state.AppointmentUi
import pt.ubi.di.pdm.monimed.ui.state.PatientUi
import pt.ubi.di.pdm.monimed.ui.theme.MoniMedTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Shared appointment creation and editing form for both Caregivers and Autonomous Patients.
 */
@Composable
fun AppointmentFormScreen(
    onSave: (
        patientId: String,
        specialty: String,
        date: String,
        time: String,
        location: String,
        notes: String?
    ) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    existingAppointment: AppointmentUi? = null,
    patients: List<PatientUi> = emptyList(),
    initialPatientId: String? = null,
    showPatientSelector: Boolean = false
) {
    val isEditing = existingAppointment != null

    var selectedPatientId by rememberSaveable(existingAppointment?.id, initialPatientId) {
        mutableStateOf(existingAppointment?.patientId ?: initialPatientId)
    }
    val selectedPatient = remember(patients, selectedPatientId) {
        patients.firstOrNull { it.id == selectedPatientId } ?: patients.firstOrNull()
    }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    key(existingAppointment?.id) {
        val specialtyState = rememberTextFieldState(existingAppointment?.specialty.orEmpty())
        val dateState = rememberTextFieldState(existingAppointment?.date.orEmpty())
        val timeState = rememberTextFieldState(existingAppointment?.time.orEmpty())
        val locationState = rememberTextFieldState(existingAppointment?.location.orEmpty())
        val notesState = rememberTextFieldState(existingAppointment?.notes.orEmpty())

        val today = LocalDate.now()
        val parsedAppointmentDate = parseAppointmentDate(dateState.text.toString())
        val isDateUnchanged = isEditing && dateState.text.toString().trim() == existingAppointment.date.trim()
        val canSave = specialtyState.text.isNotBlank() &&
            parsedAppointmentDate != null &&
            (!parsedAppointmentDate.isBefore(today) || isDateUnchanged) &&
            timeState.text.isNotBlank() &&
            locationState.text.isNotBlank() &&
            (!showPatientSelector || selectedPatient != null)

        if (showDatePicker) {
            val todayUtcStartMillis = remember(today) {
                today.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            }
            val initialMillis = remember(dateState.text.toString(), todayUtcStartMillis) {
                maxOf(parseAppointmentDateMillisOrToday(dateState.text.toString()), todayUtcStartMillis)
            }
            val datePickerState = rememberDatePickerState(
                initialSelectedDateMillis = initialMillis,
                selectableDates = object : SelectableDates {
                    override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                        utcTimeMillis >= todayUtcStartMillis

                    override fun isSelectableYear(year: Int): Boolean =
                        year >= today.year
                }
            )
            DatePickerDialog(
                onDismissRequest = { showDatePicker = false },
                confirmButton = {
                    TextButton(
                        onClick = {
                            datePickerState.selectedDateMillis?.let { millis ->
                                val picked = Instant.ofEpochMilli(millis)
                                    .atZone(ZoneOffset.UTC)
                                    .toLocalDate()
                                dateState.setTextAndPlaceCursorAtEnd(
                                    picked.format(APPOINTMENT_DATE_FORMATTER)
                                )
                            }
                            showDatePicker = false
                        }
                    ) {
                        Text(stringResource(R.string.action_confirm))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDatePicker = false }) {
                        Text(stringResource(R.string.action_cancel))
                    }
                }
            ) {
                DatePicker(
                    state = datePickerState,
                    modifier = Modifier.verticalScroll(rememberScrollState())
                )
            }
        }

        if (showTimePicker) {
            val currentTime = timeState.text.toString()
            val parsedHour = currentTime.substringBefore(":").toIntOrNull()?.coerceIn(0, 23) ?: 10
            val parsedMinute = currentTime.substringAfter(":", "0").toIntOrNull()?.coerceIn(0, 59) ?: 0
            MoniMedTimePickerDialog(
                title = stringResource(R.string.appointment_form_select_time),
                confirmText = stringResource(R.string.action_confirm),
                initialHour = parsedHour,
                initialMinute = parsedMinute,
                onConfirm = { formatted ->
                    timeState.setTextAndPlaceCursorAtEnd(formatted)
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
                    windowInsets = moniMedTopBarInsets,
                    title = {
                        Text(
                            stringResource(
                                if (isEditing) {
                                    R.string.appointment_form_title_edit
                                } else {
                                    R.string.appointment_form_title_new
                                }
                            )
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
                    state = specialtyState,
                    label = { Text(stringResource(R.string.appointment_form_specialty_label)) },
                    placeholder = { Text(stringResource(R.string.appointment_form_specialty_placeholder)) },
                    leadingIcon = { Icon(Icons.Default.MedicalServices, contentDescription = null) },
                    lineLimits = TextFieldLineLimits.SingleLine,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Next
                    ),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                )

                AppointmentPickerField(
                    state = dateState,
                    label = stringResource(R.string.appointment_form_date_label),
                    placeholder = stringResource(R.string.appointment_form_date_placeholder),
                    leadingIcon = Icons.Default.CalendarMonth,
                    onClick = { showDatePicker = true }
                )

                AppointmentPickerField(
                    state = timeState,
                    label = stringResource(R.string.appointment_form_time_label),
                    placeholder = stringResource(R.string.appointment_form_time_placeholder),
                    leadingIcon = Icons.Default.AccessTime,
                    onClick = { showTimePicker = true }
                )

                OutlinedTextField(
                    state = locationState,
                    label = { Text(stringResource(R.string.appointment_form_location_label)) },
                    placeholder = { Text(stringResource(R.string.appointment_form_location_placeholder)) },
                    leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null) },
                    lineLimits = TextFieldLineLimits.SingleLine,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Next
                    ),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    state = notesState,
                    label = { Text(stringResource(R.string.appointment_form_notes_label)) },
                    placeholder = { Text(stringResource(R.string.appointment_form_notes_placeholder)) },
                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.Notes, contentDescription = null) },
                    lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 2, maxHeightInLines = 4),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(10.dp))

                Button(
                    onClick = {
                        val patientId = selectedPatient?.id
                            ?: existingAppointment?.patientId
                            ?: initialPatientId
                            ?: return@Button
                        onSave(
                            patientId,
                            specialtyState.text.toString().trim(),
                            dateState.text.toString().trim(),
                            timeState.text.toString().trim(),
                            locationState.text.toString().trim(),
                            notesState.text.toString().trim().ifBlank { null }
                        )
                    },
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
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(
                            if (isEditing) {
                                R.string.action_save_changes
                            } else {
                                R.string.appointment_form_schedule_button
                            }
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

@Composable
private fun AppointmentPickerField(
    state: TextFieldState,
    label: String,
    placeholder: String,
    leadingIcon: ImageVector,
    onClick: () -> Unit
) {
    val valueText = state.text.toString().ifBlank { placeholder }
    val accessibleText = stringResource(R.string.appointment_form_picker_value_cd, label, valueText)

    // Overlay a transparent clickable Box above the disabled OutlinedTextField so BasicTextField
    // never intercepts touch events while TalkBack announces a single Button with the chosen value.
    Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            state = state,
            readOnly = true,
            enabled = false,
            label = { Text(label) },
            placeholder = { Text(placeholder) },
            leadingIcon = { Icon(leadingIcon, contentDescription = null) },
            trailingIcon = { Icon(Icons.Default.ArrowDropDown, contentDescription = null) },
            lineLimits = TextFieldLineLimits.SingleLine,
            colors = OutlinedTextFieldDefaults.colors(
                disabledTextColor = MaterialTheme.colorScheme.onSurface,
                disabledBorderColor = MaterialTheme.colorScheme.outline,
                disabledLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                disabledTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                disabledPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant
            ),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier
                .fillMaxWidth()
                .clearAndSetSemantics {}
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .clip(MaterialTheme.shapes.medium)
                .clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
                .semantics {
                    contentDescription = accessibleText
                }
        )
    }
}

private val APPOINTMENT_DATE_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.ROOT)

@Preview(showBackground = true)
@Composable
private fun AppointmentFormScreenPreview() {
    MoniMedTheme {
        AppointmentFormScreen(
            patients = PreviewFixtures.patients,
            showPatientSelector = true,
            onSave = { _, _, _, _, _, _ -> },
            onNavigateBack = {}
        )
    }
}
