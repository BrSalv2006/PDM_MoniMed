package pt.ubi.di.pdm.monimed.ui.screens.patient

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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import pt.ubi.di.pdm.monimed.R
import pt.ubi.di.pdm.monimed.ui.components.MedicationDoseToggleControls
import pt.ubi.di.pdm.monimed.ui.components.SosEmergencyBottomBar
import pt.ubi.di.pdm.monimed.ui.components.moniMedSafeContentInsets
import pt.ubi.di.pdm.monimed.ui.components.moniMedTopBarInsets
import pt.ubi.di.pdm.monimed.ui.model.PreviewFixtures
import pt.ubi.di.pdm.monimed.ui.state.MedicationUi
import pt.ubi.di.pdm.monimed.ui.theme.LocalMoniMedStatusColors
import pt.ubi.di.pdm.monimed.ui.theme.MoniMedTheme

/**
 * Medication list and daily dose confirmation screen for Dependent and Autonomous Patients.
 */
@Composable
fun PatientMedicationsScreen(
    medications: List<MedicationUi>,
    onToggleTaken: (MedicationUi, slot: String?) -> Unit,
    onOpenSos: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    onAddMedication: (() -> Unit)? = null,
    onEditMedication: ((MedicationUi) -> Unit)? = null,
    onDeleteMedication: ((String) -> Unit)? = null
) {
    val statusColors = LocalMoniMedStatusColors.current
    val activeMedications = remember(medications) { medications.filter { it.isActive } }
    var pendingDeleteMedication by remember { mutableStateOf<MedicationUi?>(null) }

    pendingDeleteMedication?.let { medToDelete ->
        AlertDialog(
            onDismissRequest = { pendingDeleteMedication = null },
            title = { Text(text = stringResource(R.string.medication_delete_dialog_title)) },
            text = {
                Text(
                    text = stringResource(R.string.medication_delete_dialog_body, medToDelete.name),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDeleteMedication = null
                        onDeleteMedication?.invoke(medToDelete.id)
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
                TextButton(onClick = { pendingDeleteMedication = null }) {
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
        topBar = {
            TopAppBar(
                windowInsets = moniMedTopBarInsets,
                title = {
                    Text(
                        stringResource(R.string.patient_my_meds_title),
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
        floatingActionButton = {
            if (onAddMedication != null) {
                FloatingActionButton(
                    onClick = onAddMedication,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Icon(Icons.Default.Add, contentDescription = stringResource(R.string.medications_add_cd))
                }
            }
        },
        bottomBar = {
            SosEmergencyBottomBar(onSosClick = onOpenSos)
        }
    ) { innerPadding ->
        if (activeMedications.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Default.Medication,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(56.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.medications_empty),
                    style = MaterialTheme.typography.titleMedium
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item(contentType = "spacer_top") { Spacer(modifier = Modifier.height(4.dp)) }

                items(
                    items = activeMedications,
                    key = { it.id },
                    contentType = { "medication" }
                ) { med ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = if (med.takenToday) {
                                        statusColors.success.copy(alpha = 0.14f)
                                    } else {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = if (med.takenToday) {
                                            Icons.Default.CheckCircle
                                        } else {
                                            Icons.Default.Medication
                                        },
                                        contentDescription = null,
                                        tint = if (med.takenToday) {
                                            statusColors.success
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        },
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = med.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = stringResource(
                                            R.string.patient_meds_dosage_stock,
                                            med.dosage,
                                            med.currentStock
                                        ),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (med.isLowStock) {
                                            statusColors.warning
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }

                                if (onEditMedication != null) {
                                    IconButton(onClick = { onEditMedication(med) }) {
                                        Icon(
                                            imageVector = Icons.Default.Edit,
                                            contentDescription = stringResource(R.string.action_edit)
                                        )
                                    }
                                }
                                if (onDeleteMedication != null) {
                                    IconButton(onClick = { pendingDeleteMedication = med }) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = stringResource(R.string.action_delete),
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Schedule,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(
                                        R.string.patient_meds_schedules,
                                        med.formattedSchedules.ifBlank {
                                            stringResource(R.string.medications_no_schedule)
                                        }
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            MedicationDoseToggleControls(
                                medication = med,
                                onToggleTaken = onToggleTaken
                            )
                        }
                    }
                }

                item(contentType = "spacer_bottom") { Spacer(modifier = Modifier.height(80.dp)) }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun PatientMedicationsScreenPreview() {
    MoniMedTheme {
        PatientMedicationsScreen(
            medications = PreviewFixtures.medications.take(3),
            onToggleTaken = { _, _ -> },
            onOpenSos = {},
            onNavigateBack = {}
        )
    }
}
