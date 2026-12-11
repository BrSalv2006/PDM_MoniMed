package pt.ubi.di.pdm.monimed.ui.screens.patient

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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import pt.ubi.di.pdm.monimed.ui.components.BloodPressureRecordCard
import pt.ubi.di.pdm.monimed.ui.components.SosEmergencyBottomBar
import pt.ubi.di.pdm.monimed.ui.components.moniMedSafeContentInsets
import pt.ubi.di.pdm.monimed.ui.components.moniMedTopBarInsets
import pt.ubi.di.pdm.monimed.ui.model.PreviewFixtures
import pt.ubi.di.pdm.monimed.ui.state.BloodPressureUi
import pt.ubi.di.pdm.monimed.ui.theme.MoniMedTheme

/**
 * Historical blood pressure records list for Autonomous Patients.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutonomousBloodPressureHistoryScreen(
    records: List<BloodPressureUi>,
    onOpenSos: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    onDeleteBloodPressure: ((String) -> Unit)? = null
) {
    var pendingDeleteRecord by remember { mutableStateOf<BloodPressureUi?>(null) }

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
        topBar = {
            TopAppBar(
                windowInsets = moniMedTopBarInsets,
                title = { Text(stringResource(R.string.bp_history_title), fontWeight = FontWeight.Bold) },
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
        if (records.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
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
                    .padding(innerPadding)
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(contentType = "spacer_top") { Spacer(modifier = Modifier.height(4.dp)) }

                items(
                    items = records,
                    key = { it.id },
                    contentType = { "bp_record" }
                ) { record ->
                    BloodPressureRecordCard(
                        record = record,
                        simplifiedForPatient = true,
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

@Preview(showBackground = true)
@Composable
private fun AutonomousBloodPressureHistoryScreenPreview() {
    MoniMedTheme {
        AutonomousBloodPressureHistoryScreen(
            records = PreviewFixtures.bloodPressureRecords,
            onOpenSos = {},
            onNavigateBack = {}
        )
    }
}
