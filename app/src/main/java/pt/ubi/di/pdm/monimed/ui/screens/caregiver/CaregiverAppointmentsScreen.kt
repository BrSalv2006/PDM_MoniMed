package pt.ubi.di.pdm.monimed.ui.screens.caregiver

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import pt.ubi.di.pdm.monimed.R
import pt.ubi.di.pdm.monimed.ui.components.AppointmentCard
import pt.ubi.di.pdm.monimed.ui.components.CaregiverPatientScopedScaffold
import pt.ubi.di.pdm.monimed.ui.model.PreviewFixtures
import pt.ubi.di.pdm.monimed.ui.state.AppointmentUi
import pt.ubi.di.pdm.monimed.ui.state.PatientUi
import pt.ubi.di.pdm.monimed.ui.theme.MoniMedTheme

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
        if (selectedPatient == null) appointments else appointments.filter { it.patientId == selectedPatient.id }
    }

    CaregiverPatientScopedScaffold(
        patients = patients,
        selectedPatient = selectedPatient,
        onPatientSelected = { selectedPatientId = it.id },
        title = stringResource(R.string.appointments_title),
        subtitle = pluralStringResource(
            R.plurals.appointments_subtitle_count,
            filteredAppointments.size,
            filteredAppointments.size
        ),
        isEmpty = filteredAppointments.isEmpty(),
        emptyIcon = Icons.Default.CalendarMonth,
        emptyMessage = stringResource(R.string.dashboard_no_appointments),
        fabContentDescription = stringResource(R.string.appointments_add_cd),
        onFabClick = { onAddAppointment(selectedPatient?.id) },
        modifier = modifier
    ) {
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
                        AppointmentCard(
                            appointment = appointment,
                            onEdit = { onEditAppointment(appointment) },
                            onDelete = { onDeleteAppointment(appointment.id) }
                        )
                    }

                    item(contentType = "spacer_bottom") { Spacer(modifier = Modifier.height(80.dp)) }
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
