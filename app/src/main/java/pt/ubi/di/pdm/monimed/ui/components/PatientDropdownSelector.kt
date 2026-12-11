package pt.ubi.di.pdm.monimed.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import pt.ubi.di.pdm.monimed.R
import pt.ubi.di.pdm.monimed.ui.model.PreviewFixtures
import pt.ubi.di.pdm.monimed.ui.state.PatientUi
import pt.ubi.di.pdm.monimed.ui.theme.MoniMedTheme

/**
 * Reusable dropdown selector allowing the caregiver to choose which patient to view or edit.
 */
@Composable
fun PatientDropdownSelector(
    patients: List<PatientUi>,
    selectedPatient: PatientUi?,
    onPatientSelected: (PatientUi) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null
) {
    var expanded by remember { mutableStateOf(false) }
    val resolvedLabel = label ?: stringResource(R.string.label_patient_default)

    Box(modifier = modifier.fillMaxWidth()) {
        OutlinedButton(
            onClick = { if (patients.isNotEmpty()) expanded = true },
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(),
            enabled = patients.isNotEmpty()
        ) {
            Icon(
                imageVector = Icons.Default.Person,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(end = 8.dp)
            )
            Text(
                text = when {
                    patients.isEmpty() -> stringResource(R.string.selector_no_patients)
                    selectedPatient != null -> stringResource(
                        R.string.selector_selected_patient,
                        resolvedLabel,
                        selectedPatient.name
                    )
                    else -> stringResource(R.string.selector_choose_patient)
                },
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.Default.ArrowDropDown,
                contentDescription = stringResource(R.string.selector_select_patient_cd)
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            patients.forEach { patient ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = pluralStringResource(
                                R.plurals.selector_patient_with_age,
                                patient.age,
                                patient.name,
                                patient.age
                            ),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (patient.id == selectedPatient?.id) {
                                FontWeight.Bold
                            } else {
                                FontWeight.Normal
                            }
                        )
                    },
                    onClick = {
                        expanded = false
                        onPatientSelected(patient)
                    }
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun PatientDropdownSelectorPreview() {
    MoniMedTheme {
        PatientDropdownSelector(
            patients = PreviewFixtures.patients,
            selectedPatient = PreviewFixtures.patients.first(),
            onPatientSelected = {},
            modifier = Modifier.padding(16.dp)
        )
    }
}
