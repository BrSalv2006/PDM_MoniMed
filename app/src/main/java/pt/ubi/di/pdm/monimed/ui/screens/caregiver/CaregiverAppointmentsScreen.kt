package pt.ubi.di.pdm.monimed.ui.screens.caregiver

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import pt.ubi.di.pdm.monimed.R
import pt.ubi.di.pdm.monimed.ui.components.PatientDropdownSelector
import pt.ubi.di.pdm.monimed.ui.components.ScreenHeader
import pt.ubi.di.pdm.monimed.ui.model.PreviewFixtures
import pt.ubi.di.pdm.monimed.ui.state.AppointmentUi
import pt.ubi.di.pdm.monimed.ui.state.PatientUi
import pt.ubi.di.pdm.monimed.ui.theme.MoniMedTheme

/**
 * Caregiver appointments overview filtered by patient with add/edit/delete actions.
 */
@Composable
fun CaregiverAppointmentsScreen(
    patients: List<PatientUi>,
    appointments: List<AppointmentUi>,
    onAddAppointment: (patientId: String?) -> Unit,
    onEditAppointment: (AppointmentUi) -> Unit,
    onDeleteAppointment: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedPatientId by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedPatient = remember(patients, selectedPatientId) {
        patients.firstOrNull { it.id == selectedPatientId } ?: patients.firstOrNull()
    }

    val filteredAppointments = remember(appointments, selectedPatient) {
        val patient = selectedPatient
        if (patient == null) appointments else appointments.filter { it.patientId == patient.id }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { onAddAppointment(selectedPatient?.id) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.appointments_add_cd))
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            ScreenHeader(
                title = stringResource(R.string.appointments_title),
                subtitle = pluralStringResource(
                    R.plurals.appointments_subtitle_count,
                    filteredAppointments.size,
                    filteredAppointments.size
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

            if (filteredAppointments.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.dashboard_no_appointments),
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
                        items = filteredAppointments,
                        key = { it.id },
                        contentType = { "appointment" }
                    ) { appointment ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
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
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .semantics(mergeDescendants = true) {},
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = MaterialTheme.shapes.medium,
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(
                                                text = appointment.shortDate,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                text = appointment.time,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(14.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = appointment.specialty,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Default.LocationOn,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = appointment.location,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (!appointment.notes.isNullOrBlank()) {
                                            Text(
                                                text = appointment.notes,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(top = 4.dp)
                                            )
                                        }
                                    }
                                }

                                IconButton(onClick = { onEditAppointment(appointment) }) {
                                    Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.action_edit))
                                }
                                IconButton(onClick = { onDeleteAppointment(appointment.id) }) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = stringResource(R.string.action_delete),
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }

                    item(contentType = "spacer_bottom") { Spacer(modifier = Modifier.height(80.dp)) }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun CaregiverAppointmentsScreenPreview() {
    MoniMedTheme {
        CaregiverAppointmentsScreen(
            patients = PreviewFixtures.patients,
            appointments = PreviewFixtures.appointments,
            onAddAppointment = {},
            onEditAppointment = {},
            onDeleteAppointment = {}
        )
    }
}
