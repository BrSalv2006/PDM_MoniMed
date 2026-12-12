package pt.ubi.di.pdm.monimed.ui.screens.caregiver

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import pt.ubi.di.pdm.monimed.R
import pt.ubi.di.pdm.monimed.notifications.formatCoordinates
import pt.ubi.di.pdm.monimed.notifications.openMapLocation
import pt.ubi.di.pdm.monimed.ui.components.moniMedSafeContentInsets
import pt.ubi.di.pdm.monimed.ui.components.statusColor
import pt.ubi.di.pdm.monimed.ui.model.PreviewFixtures
import pt.ubi.di.pdm.monimed.ui.state.AlertType
import pt.ubi.di.pdm.monimed.ui.state.AlertUi
import pt.ubi.di.pdm.monimed.ui.state.AppointmentUi
import pt.ubi.di.pdm.monimed.ui.state.BloodPressureUi
import pt.ubi.di.pdm.monimed.ui.state.CaregiverDashboardUiState
import pt.ubi.di.pdm.monimed.ui.theme.LocalMoniMedStatusColors
import pt.ubi.di.pdm.monimed.ui.theme.MoniMedTheme

/**
 * Caregiver home dashboard summarizing medication adherence, alerts, blood pressure, and next appointment.
 */
@Composable
fun CaregiverDashboardScreen(
    uiState: CaregiverDashboardUiState,
    onOpenSettings: () -> Unit,
    onOpenMedications: () -> Unit,
    onOpenAppointments: () -> Unit,
    onOpenBloodPressure: () -> Unit,
    modifier: Modifier = Modifier,
    onResolveAlert: (String) -> Unit = {}
) {
    val heroStart = MaterialTheme.colorScheme.primary
    val heroContent = MaterialTheme.colorScheme.onPrimary
    val heroBrush = remember(heroStart) {
        Brush.verticalGradient(colors = listOf(heroStart, heroStart.copy(alpha = 0.85f)))
    }
    val pendingAlertsCount = remember(uiState.alerts) {
        uiState.alerts.count { !it.resolved }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
    ) {
        // Hero Header (background stretches edge-to-edge; inner content clears status bars and landscape cutouts)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    brush = heroBrush,
                    shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)
                )
        ) {
            Column(
                modifier = Modifier
                    .windowInsetsPadding(
                        moniMedSafeContentInsets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                    )
                    .padding(horizontal = 20.dp, vertical = 20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = heroContent
                        )
                        Text(
                            text = stringResource(R.string.label_greeting, uiState.caregiverName),
                            style = MaterialTheme.typography.bodyLarge,
                            color = heroContent.copy(alpha = 0.88f)
                        )
                    }

                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = stringResource(R.string.dashboard_settings_cd),
                            tint = heroContent
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = pluralStringResource(
                        R.plurals.dashboard_tracking_count,
                        uiState.totalPatients,
                        uiState.totalPatients
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = heroContent.copy(alpha = 0.92f)
                )
            }
        }

        Column(
            modifier = Modifier
                .windowInsetsPadding(
                    moniMedSafeContentInsets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
                )
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Medication Adherence Card
            MedicationAdherenceCard(
                dosesCompleted = uiState.dosesCompletedToday,
                totalDoses = uiState.totalDosesToday,
                nextDoseName = uiState.nextDoseMedication?.name,
                nextDoseSlot = uiState.nextDoseSlot,
                nextDosePatientName = uiState.nextDosePatientName,
                lowStockCount = uiState.lowStockMedicationCount,
                onManageMedications = onOpenMedications
            )

            // Alerts Section
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.dashboard_alerts_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.semantics { heading() }
                    )
                    Text(
                        text = pluralStringResource(
                            R.plurals.dashboard_alerts_pending,
                            pendingAlertsCount,
                            pendingAlertsCount
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (uiState.alerts.isEmpty()) {
                    EmptyAlertsCard()
                } else {
                    var showAllAlerts by remember { mutableStateOf(false) }
                    val visibleAlerts = if (showAllAlerts) uiState.alerts else uiState.alerts.take(4)
                    visibleAlerts.forEach { alert ->
                        DashboardAlertCard(
                            alert = alert,
                            onResolve = { onResolveAlert(alert.id) }
                        )
                    }
                    if (uiState.alerts.size > 4) {
                        TextButton(
                            onClick = { showAllAlerts = !showAllAlerts },
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Text(
                                text = if (showAllAlerts) {
                                    stringResource(R.string.dashboard_alerts_show_less)
                                } else {
                                    stringResource(R.string.dashboard_alerts_show_all, uiState.alerts.size)
                                }
                            )
                        }
                    }
                }
            }

            // Blood Pressure & Agenda
            Text(
                text = stringResource(R.string.dashboard_bp_agenda_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() }
            )

            BloodPressureMonitorCard(
                latestRecord = uiState.latestBloodPressure,
                latestPatientName = uiState.latestBloodPressurePatientName,
                recentRecords = uiState.recentBloodPressures,
                onClick = onOpenBloodPressure
            )

            NextAppointmentTicketCard(
                appointment = uiState.nextAppointment,
                patientName = uiState.nextAppointmentPatientName,
                onClick = onOpenAppointments
            )

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun MedicationAdherenceCard(
    dosesCompleted: Int,
    totalDoses: Int,
    nextDoseName: String?,
    nextDoseSlot: String?,
    nextDosePatientName: String?,
    lowStockCount: Int,
    onManageMedications: () -> Unit
) {
    val progress = if (totalDoses > 0) dosesCompleted.toFloat() / totalDoses.toFloat() else 1f
    val statusColors = LocalMoniMedStatusColors.current
    val primaryColor = MaterialTheme.colorScheme.primary

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(68.dp)
                        .semantics(mergeDescendants = true) {
                            progressBarRangeInfo = ProgressBarRangeInfo(progress.coerceIn(0f, 1f), 0f..1f)
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val stroke = 8.dp.toPx()
                        drawArc(
                            color = primaryColor.copy(alpha = 0.15f),
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = stroke, cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = primaryColor,
                            startAngle = -90f,
                            sweepAngle = 360f * progress.coerceIn(0f, 1f),
                            useCenter = false,
                            style = Stroke(width = stroke, cap = StrokeCap.Round)
                        )
                    }
                    Text(
                        text = "$dosesCompleted/$totalDoses",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.width(16.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.dashboard_med_plan_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.semantics { heading() }
                    )
                    Text(
                        text = when {
                            nextDoseName != null && !nextDoseSlot.isNullOrBlank() && !nextDosePatientName.isNullOrBlank() ->
                                stringResource(
                                    R.string.dashboard_next_med_with_patient,
                                    nextDoseName,
                                    nextDoseSlot,
                                    nextDosePatientName
                                )
                            nextDoseName != null && !nextDosePatientName.isNullOrBlank() ->
                                stringResource(
                                    R.string.dashboard_next_med_with_patient_no_slot,
                                    nextDoseName,
                                    nextDosePatientName
                                )
                            nextDoseName != null ->
                                stringResource(R.string.dashboard_next_med, nextDoseName)
                            else ->
                                stringResource(R.string.dashboard_doses_up_to_date)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (lowStockCount > 0) {
                        Text(
                            text = pluralStringResource(
                                R.plurals.dashboard_low_stock_count,
                                lowStockCount,
                                lowStockCount
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = statusColors.warning,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onManageMedications) {
                    Icon(
                        imageVector = Icons.Default.Medication,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.dashboard_manage_meds),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyAlertsCard() {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = null,
                tint = LocalMoniMedStatusColors.current.success,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = stringResource(R.string.dashboard_no_alerts),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DashboardAlertCard(
    alert: AlertUi,
    onResolve: () -> Unit
) {
    val context = LocalContext.current
    val statusColors = LocalMoniMedStatusColors.current
    val accentColor = when (alert.type) {
        AlertType.SOS,
        AlertType.BP_CRISIS -> statusColors.sos
        AlertType.LOW_STOCK -> statusColors.warning
        AlertType.MISSED_DOSE -> MaterialTheme.colorScheme.primary
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = accentColor.copy(alpha = 0.14f),
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = if (alert.type == AlertType.SOS || alert.type == AlertType.BP_CRISIS) {
                            Icons.Default.Warning
                        } else {
                            Icons.Default.NotificationsActive
                        },
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .semantics(mergeDescendants = true) {}
                ) {
                    Text(
                        text = alert.title,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = alert.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = alert.timeLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (alert.latitude != null && alert.longitude != null) {
                        Text(
                            text = stringResource(
                                R.string.sos_coordinates_label,
                                formatCoordinates(alert.latitude, alert.longitude)
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = accentColor,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                if (!alert.resolved) {
                    TextButton(onClick = onResolve) {
                        Text(
                            text = stringResource(R.string.dashboard_resolve_alert_button),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            if (alert.latitude != null && alert.longitude != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = {
                            openMapLocation(
                                context = context,
                                latitude = alert.latitude,
                                longitude = alert.longitude,
                                label = alert.title
                            )
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.dashboard_open_map_button),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BloodPressureMonitorCard(
    latestRecord: BloodPressureUi?,
    latestPatientName: String?,
    recentRecords: List<BloodPressureUi>,
    onClick: () -> Unit
) {
    val statusColors = LocalMoniMedStatusColors.current
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Favorite,
                    contentDescription = null,
                    tint = statusColors.sos,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (!latestPatientName.isNullOrBlank()) {
                            stringResource(
                                R.string.dashboard_last_bp_title_with_patient,
                                latestPatientName
                            )
                        } else {
                            stringResource(R.string.dashboard_last_bp_title)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (latestRecord != null) {
                            stringResource(
                                R.string.dashboard_last_bp_value,
                                latestRecord.systolic,
                                latestRecord.diastolic,
                                stringResource(latestRecord.status.labelRes)
                            )
                        } else {
                            stringResource(R.string.dashboard_no_bp_records)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (recentRecords.isNotEmpty()) {
                val displayRecords = remember(recentRecords) { recentRecords.take(6).reversed() }
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(36.dp)
                        .clearAndSetSemantics {},
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    displayRecords.forEach { rec ->
                        val barColor = rec.status.statusColor()
                        val heightFraction = ((rec.systolic - 70).coerceIn(20, 120) / 120f)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height((36 * heightFraction).dp.coerceAtLeast(8.dp))
                                .background(barColor.copy(alpha = 0.75f), RoundedCornerShape(6.dp))
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NextAppointmentTicketCard(
    appointment: AppointmentUi?,
    patientName: String?,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CalendarMonth,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(11.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.dashboard_next_appointment_title),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (appointment != null) {
                        stringResource(
                            R.string.dashboard_next_appointment_value,
                            appointment.specialty,
                            appointment.shortDate,
                            appointment.time
                        )
                    } else {
                        stringResource(R.string.dashboard_no_appointments)
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold
                )
                if (appointment != null) {
                    Text(
                        text = if (!patientName.isNullOrBlank()) {
                            stringResource(
                                R.string.dashboard_appointment_patient_location,
                                patientName,
                                appointment.location
                            )
                        } else {
                            appointment.location
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun CaregiverDashboardScreenPreview() {
    MoniMedTheme {
        CaregiverDashboardScreen(
            uiState = CaregiverDashboardUiState(
                caregiverName = PreviewFixtures.caregiverSettings.caregiverName,
                totalPatients = PreviewFixtures.patients.size,
                dosesCompletedToday = 2,
                totalDosesToday = 5,
                nextDoseMedication = PreviewFixtures.medications[1],
                lowStockMedicationCount = 2,
                nextAppointment = PreviewFixtures.appointments.first(),
                latestBloodPressure = PreviewFixtures.bloodPressureRecords.first(),
                recentBloodPressures = PreviewFixtures.bloodPressureRecords,
                alerts = PreviewFixtures.alerts
            ),
            onOpenSettings = {},
            onOpenMedications = {},
            onOpenAppointments = {},
            onOpenBloodPressure = {}
        )
    }
}
