package pt.ubi.di.pdm.monimed.ui.screens.caregiver

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import pt.ubi.di.pdm.monimed.R
import pt.ubi.di.pdm.monimed.ui.components.MedicationDoseToggleControls
import pt.ubi.di.pdm.monimed.ui.components.moniMedSafeContentInsets
import pt.ubi.di.pdm.monimed.ui.components.moniMedTopBarInsets
import pt.ubi.di.pdm.monimed.ui.model.PreviewFixtures
import pt.ubi.di.pdm.monimed.ui.state.MedicationUi
import pt.ubi.di.pdm.monimed.ui.theme.LocalMoniMedStatusColors
import pt.ubi.di.pdm.monimed.ui.theme.MoniMedTheme

/**
 * Medication detail screen for caregivers showing stock, schedules, and edit/delete actions.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CaregiverMedicationDetailScreen(
    medication: MedicationUi,
    patientName: String,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    onToggleTaken: (MedicationUi, slot: String?) -> Unit = { _, _ -> }
) {
    val statusColors = LocalMoniMedStatusColors.current
    var showDeleteDialog by remember(medication.id) { mutableStateOf(false) }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(text = stringResource(R.string.medication_delete_dialog_title)) },
            text = {
                Text(
                    text = stringResource(R.string.medication_delete_dialog_body, medication.name),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        onDelete()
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
                TextButton(onClick = { showDeleteDialog = false }) {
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
                title = { Text(stringResource(R.string.med_detail_title)) },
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
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Spacer(modifier = Modifier.height(6.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = medication.name,
                        style = MaterialTheme.typography.headlineMedium,
                        modifier = Modifier.semantics { heading() }
                    )
                    DetailRow(stringResource(R.string.label_patient_default), patientName)
                    DetailRow(stringResource(R.string.med_detail_dosage), medication.dosage)
                    DetailRow(
                        stringResource(R.string.med_detail_schedules),
                        medication.formattedSchedules.ifBlank { stringResource(R.string.med_detail_no_schedules) }
                    )
                    DetailRow(
                        label = stringResource(R.string.med_detail_current_stock),
                        value = pluralStringResource(
                            R.plurals.med_detail_stock_units,
                            medication.currentStock,
                            medication.currentStock
                        ),
                        valueColor = if (medication.isLowStock) {
                            statusColors.warning
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                    DetailRow(
                        stringResource(R.string.med_detail_min_stock),
                        pluralStringResource(
                            R.plurals.med_detail_stock_units,
                            medication.minimumStock,
                            medication.minimumStock
                        )
                    )
                    DetailRow(
                        label = stringResource(R.string.med_detail_status_today),
                        value = stringResource(
                            if (medication.takenToday) R.string.med_detail_taken else R.string.med_detail_pending
                        ),
                        valueColor = if (medication.takenToday) {
                            statusColors.success
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                    )
                }
            }

            MedicationDoseToggleControls(
                medication = medication,
                onToggleTaken = onToggleTaken
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = onEdit,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_edit),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = { showDeleteDialog = true },
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                ) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_delete),
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun DetailRow(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            color = valueColor
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun CaregiverMedicationDetailScreenPreview() {
    MoniMedTheme {
        CaregiverMedicationDetailScreen(
            medication = PreviewFixtures.medications.first(),
            patientName = PreviewFixtures.patients.first().name,
            onEdit = {},
            onDelete = {},
            onNavigateBack = {}
        )
    }
}
