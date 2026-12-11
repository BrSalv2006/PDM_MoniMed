package pt.ubi.di.pdm.monimed.ui.screens.patient

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import pt.ubi.di.pdm.monimed.R
import pt.ubi.di.pdm.monimed.ui.components.SosEmergencyBottomBar
import pt.ubi.di.pdm.monimed.ui.components.digitsOnlyTransformation
import pt.ubi.di.pdm.monimed.ui.model.PreviewFixtures
import pt.ubi.di.pdm.monimed.ui.state.BloodPressureStatus
import pt.ubi.di.pdm.monimed.ui.state.BloodPressureUi
import pt.ubi.di.pdm.monimed.ui.theme.LocalMoniMedStatusColors
import pt.ubi.di.pdm.monimed.ui.theme.MoniMedTheme

/**
 * Blood pressure recording screen for Dependent and Autonomous Patients.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PatientBloodPressureScreen(
    latestRecord: BloodPressureUi?,
    onRecordBloodPressure: (systolic: Int, diastolic: Int) -> Unit,
    onOpenSos: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenHistory: (() -> Unit)? = null
) {
    val statusColors = LocalMoniMedStatusColors.current
    val systolicState = rememberTextFieldState()
    val diastolicState = rememberTextFieldState()
    var savedMessage by remember { mutableStateOf(false) }

    LaunchedEffect(systolicState.text, diastolicState.text) {
        if (systolicState.text.isNotEmpty() || diastolicState.text.isNotEmpty()) {
            savedMessage = false
        }
    }

    val systolic = systolicState.text.toString().toIntOrNull()
    val diastolic = diastolicState.text.toString().toIntOrNull()
    val canSave = systolic != null && diastolic != null && systolic in 40..280 && diastolic in 30..200

    fun submit() {
        if (systolic != null && diastolic != null && systolic in 40..280 && diastolic in 30..200) {
            onRecordBloodPressure(systolic, diastolic)
            systolicState.clearText()
            diastolicState.clearText()
            savedMessage = true
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(R.string.patient_bp_screen_title),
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
        bottomBar = {
            SosEmergencyBottomBar(onSosClick = onOpenSos)
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Spacer(modifier = Modifier.height(6.dp))

            if (latestRecord != null) {
                val statusColor = when (latestRecord.status) {
                    BloodPressureStatus.LOW -> statusColors.low
                    BloodPressureStatus.NORMAL -> statusColors.success
                    BloodPressureStatus.ELEVATED -> statusColors.warning
                    BloodPressureStatus.HIGH -> statusColors.sos
                }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics(mergeDescendants = true) {},
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Favorite,
                            contentDescription = null,
                            tint = statusColor,
                            modifier = Modifier.size(30.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.patient_bp_last_label),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = stringResource(
                                    R.string.bp_value_mmhg,
                                    latestRecord.systolic,
                                    latestRecord.diastolic
                                ),
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = latestRecord.recordedLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = statusColor.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = stringResource(latestRecord.status.labelRes),
                                color = statusColor,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    state = systolicState,
                    label = { Text(stringResource(R.string.patient_bp_systolic_label)) },
                    placeholder = { Text(stringResource(R.string.patient_bp_systolic_placeholder)) },
                    inputTransformation = digitsOnlyTransformation(maxLength = 3),
                    lineLimits = TextFieldLineLimits.SingleLine,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next
                    ),
                    textStyle = MaterialTheme.typography.headlineSmall.copy(
                        textAlign = TextAlign.Center,
                        fontWeight = FontWeight.Bold
                    ),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.weight(1f)
                )

                OutlinedTextField(
                    state = diastolicState,
                    label = { Text(stringResource(R.string.patient_bp_diastolic_label)) },
                    placeholder = { Text(stringResource(R.string.patient_bp_diastolic_placeholder)) },
                    inputTransformation = digitsOnlyTransformation(maxLength = 3),
                    lineLimits = TextFieldLineLimits.SingleLine,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done
                    ),
                    onKeyboardAction = { performDefaultAction ->
                        submit()
                        performDefaultAction()
                    },
                    textStyle = MaterialTheme.typography.headlineSmall.copy(
                        textAlign = TextAlign.Center,
                        fontWeight = FontWeight.Bold
                    ),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.weight(1f)
                )
            }

            if (savedMessage) {
                Text(
                    text = stringResource(R.string.patient_bp_saved_success),
                    color = statusColors.success,
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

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
                    .height(58.dp)
            ) {
                Icon(Icons.Default.Check, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.patient_bp_save_button),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }

            if (onOpenHistory != null) {
                OutlinedButton(
                    onClick = onOpenHistory,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Icon(Icons.Default.History, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.patient_bp_history_button),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun PatientBloodPressureScreenPreview() {
    MoniMedTheme {
        PatientBloodPressureScreen(
            latestRecord = PreviewFixtures.bloodPressureRecords.first(),
            onRecordBloodPressure = { _, _ -> },
            onOpenHistory = {},
            onOpenSos = {},
            onNavigateBack = {}
        )
    }
}
