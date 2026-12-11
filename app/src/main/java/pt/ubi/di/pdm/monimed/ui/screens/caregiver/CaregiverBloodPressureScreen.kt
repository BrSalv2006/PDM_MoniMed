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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import pt.ubi.di.pdm.monimed.R
import pt.ubi.di.pdm.monimed.ui.components.BloodPressureRecordCard
import pt.ubi.di.pdm.monimed.ui.components.PatientDropdownSelector
import pt.ubi.di.pdm.monimed.ui.components.ScreenHeader
import pt.ubi.di.pdm.monimed.ui.model.PreviewFixtures
import pt.ubi.di.pdm.monimed.ui.state.BloodPressureUi
import pt.ubi.di.pdm.monimed.ui.state.PatientUi
import pt.ubi.di.pdm.monimed.ui.theme.MoniMedTheme

/**
 * Caregiver blood pressure history screen filtered by patient.
 */
@Composable
fun CaregiverBloodPressureScreen(
    patients: List<PatientUi>,
    records: List<BloodPressureUi>,
    modifier: Modifier = Modifier
) {
    var selectedPatientId by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedPatient = remember(patients, selectedPatientId) {
        patients.firstOrNull { it.id == selectedPatientId } ?: patients.firstOrNull()
    }

    val filteredRecords = remember(records, selectedPatient) {
        val patient = selectedPatient
        if (patient == null) records else records.filter { it.patientId == patient.id }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background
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
                        BloodPressureRecordCard(record = record)
                    }

                    item(contentType = "spacer_bottom") { Spacer(modifier = Modifier.height(24.dp)) }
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
