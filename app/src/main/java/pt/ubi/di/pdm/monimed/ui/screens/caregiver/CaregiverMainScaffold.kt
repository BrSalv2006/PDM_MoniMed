package pt.ubi.di.pdm.monimed.ui.screens.caregiver

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.savedstate.serialization.SavedStateConfiguration
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import pt.ubi.di.pdm.monimed.R
import pt.ubi.di.pdm.monimed.ui.components.CaregiverBottomNavigationBar
import pt.ubi.di.pdm.monimed.ui.components.CaregiverTab
import pt.ubi.di.pdm.monimed.ui.components.moniMedSafeContentInsets
import pt.ubi.di.pdm.monimed.ui.navigation.MoniMedNavTransitions
import pt.ubi.di.pdm.monimed.ui.screens.common.AppointmentFormScreen
import pt.ubi.di.pdm.monimed.ui.state.AlertUi
import pt.ubi.di.pdm.monimed.ui.state.AppointmentUi
import pt.ubi.di.pdm.monimed.ui.state.BloodPressureUi
import pt.ubi.di.pdm.monimed.ui.state.CaregiverDashboardUiState
import pt.ubi.di.pdm.monimed.ui.state.CaregiverSettingsUi
import pt.ubi.di.pdm.monimed.ui.state.MedicationUi
import pt.ubi.di.pdm.monimed.ui.state.PatientSummaryUi
import pt.ubi.di.pdm.monimed.ui.state.PatientUi

private sealed interface CaregiverRoute : NavKey {
    @Serializable
    data object Tabs : CaregiverRoute

    @Serializable
    data object Settings : CaregiverRoute

    @Serializable
    data class EditPatient(val patientId: String? = null) : CaregiverRoute

    @Serializable
    data class ViewMedication(val medicationId: String) : CaregiverRoute

    @Serializable
    data class EditMedication(
        val medicationId: String? = null,
        val initialPatientId: String? = null
    ) : CaregiverRoute

    @Serializable
    data class EditAppointment(
        val appointmentId: String? = null,
        val initialPatientId: String? = null
    ) : CaregiverRoute
}

private val CaregiverNavSavedStateConfig = SavedStateConfiguration {
    serializersModule = SerializersModule {
        polymorphic(NavKey::class) {
            subclass(CaregiverRoute.Tabs::class, CaregiverRoute.Tabs.serializer())
            subclass(CaregiverRoute.Settings::class, CaregiverRoute.Settings.serializer())
            subclass(CaregiverRoute.EditPatient::class, CaregiverRoute.EditPatient.serializer())
            subclass(CaregiverRoute.ViewMedication::class, CaregiverRoute.ViewMedication.serializer())
            subclass(
                CaregiverRoute.EditMedication::class,
                CaregiverRoute.EditMedication.serializer()
            )
            subclass(
                CaregiverRoute.EditAppointment::class,
                CaregiverRoute.EditAppointment.serializer()
            )
        }
    }
}

/**
 * Main navigation scaffold for the Caregiver flow hosting the 5 bottom tabs and Navigation 3 detail/form routes.
 */
@Composable
fun CaregiverMainScaffold(
    settings: CaregiverSettingsUi,
    patients: List<PatientUi>,
    medications: List<MedicationUi>,
    appointments: List<AppointmentUi>,
    bloodPressureRecords: List<BloodPressureUi>,
    alerts: List<AlertUi>,
    onSaveSettings: (fallDetectionEnabled: Boolean) -> Unit,
    onSavePatient: (id: String?, name: String, age: Int, address: String, phone: String) -> Unit,
    onDeletePatient: (id: String) -> Unit,
    onResetPatientCode: (id: String) -> Unit,
    onSaveMedication: (
        id: String?,
        patientId: String,
        name: String,
        dosage: String,
        schedules: List<String>,
        currentStock: Int,
        minimumStock: Int
    ) -> Unit,
    onDeleteMedication: (id: String) -> Unit,
    onSaveAppointment: (
        id: String?,
        patientId: String,
        specialty: String,
        date: String,
        time: String,
        location: String,
        notes: String?
    ) -> Unit,
    onDeleteAppointment: (id: String) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
    needsRemoteReauth: Boolean = false,
    onCheckPendingUploads: suspend () -> Boolean = { false },
    onResolveAlert: (id: String) -> Unit = {},
    onToggleMedicationTaken: (MedicationUi, slot: String?) -> Unit = { _, _ -> },
    onRecordBloodPressure: (patientId: String, systolic: Int, diastolic: Int) -> Unit = { _, _, _ -> },
    onDeleteBloodPressure: (id: String) -> Unit = {},
    hasLoadedPatients: Boolean = true,
    hasLoadedMedications: Boolean = true,
    hasLoadedAppointments: Boolean = true,
    notificationSettings: @Composable () -> Unit = {}
) {
    var selectedTab by rememberSaveable { mutableStateOf(CaregiverTab.HOME) }
    val backStack = rememberNavBackStack(CaregiverNavSavedStateConfig, CaregiverRoute.Tabs)

    fun pushRoute(route: CaregiverRoute) {
        if (backStack.lastOrNull() != route) {
            backStack.add(route)
        }
    }

    fun popRoute() {
        if (backStack.size > 1) {
            backStack.removeAt(backStack.lastIndex)
        }
    }

    val resolvedCaregiverName = settings.caregiverName.ifBlank {
        stringResource(R.string.role_caregiver_default)
    }

    val activePatientIds = remember(patients) { patients.mapTo(HashSet()) { it.id } }
    val validMedications = remember(medications, activePatientIds) {
        medications.filter { it.patientId in activePatientIds }
    }
    val validAppointments = remember(appointments, activePatientIds) {
        appointments.filter { it.patientId in activePatientIds }
    }
    val validBloodPressures = remember(bloodPressureRecords, activePatientIds) {
        bloodPressureRecords.filter { it.patientId in activePatientIds }
    }
    val validAlerts = remember(alerts, activePatientIds) {
        alerts.filter { it.patientId in activePatientIds }
    }

    val patientsById = remember(patients) { patients.associateBy { it.id } }

    val dashboardUiState = remember(
        resolvedCaregiverName,
        patients,
        patientsById,
        validMedications,
        validAppointments,
        validBloodPressures,
        validAlerts
    ) {
        val activeMeds = validMedications.filter { it.isActive }
        val unresolvedAlerts = validAlerts.filter { !it.resolved }
        val nextDoseMed = activeMeds
            .filter { med -> med.schedules.any { it !in med.takenSlotsToday } || (!med.takenToday && med.schedules.isEmpty()) }
            .minByOrNull { med ->
                med.schedules.firstOrNull { it !in med.takenSlotsToday } ?: "99:99"
            }
        val nextDoseSlot = nextDoseMed?.schedules?.firstOrNull { it !in nextDoseMed.takenSlotsToday }
        val nextAppointment = validAppointments.firstOrNull { it.isUpcoming }
        val latestBp = validBloodPressures.firstOrNull()
        CaregiverDashboardUiState(
            caregiverName = resolvedCaregiverName,
            totalPatients = patients.size,
            dosesCompletedToday = activeMeds.count { it.takenToday },
            totalDosesToday = activeMeds.size,
            nextDoseMedication = nextDoseMed,
            lowStockMedicationCount = activeMeds.count { it.isLowStock },
            nextAppointment = nextAppointment,
            latestBloodPressure = latestBp,
            recentBloodPressures = validBloodPressures,
            alerts = unresolvedAlerts,
            nextDoseSlot = nextDoseSlot,
            nextDosePatientName = nextDoseMed?.let { patientsById[it.patientId]?.name },
            nextAppointmentPatientName = nextAppointment?.let { patientsById[it.patientId]?.name },
            latestBloodPressurePatientName = latestBp?.let { patientsById[it.patientId]?.name }
        )
    }

    val patientSummaries = remember(patients, validMedications, validAlerts) {
        val medCounts = validMedications.asSequence()
            .filter { it.isActive }
            .groupingBy { it.patientId }
            .eachCount()
        val alertCounts = validAlerts.asSequence()
            .filter { !it.resolved }
            .groupingBy { it.patientId }
            .eachCount()
        patients.map { patient ->
            PatientSummaryUi(
                patient = patient,
                totalMedications = medCounts[patient.id] ?: 0,
                totalAlerts = alertCounts[patient.id] ?: 0
            )
        }
    }

    NavDisplay(
        modifier = modifier,
        backStack = backStack,
        onBack = ::popRoute,
        entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator()),
        transitionSpec = { MoniMedNavTransitions.forward() },
        popTransitionSpec = { MoniMedNavTransitions.pop() },
        predictivePopTransitionSpec = { MoniMedNavTransitions.pop() },
        entryProvider = entryProvider {
            entry<CaregiverRoute.Tabs> {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    contentWindowInsets = moniMedSafeContentInsets,
                    bottomBar = {
                        CaregiverBottomNavigationBar(
                            selectedTab = selectedTab,
                            onTabSelected = { selectedTab = it }
                        )
                    }
                ) { innerPadding ->
                    val bottomPadding = innerPadding.calculateBottomPadding()
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = bottomPadding)
                            .consumeWindowInsets(PaddingValues(bottom = bottomPadding))
                    ) {
                        when (selectedTab) {
                            CaregiverTab.HOME -> CaregiverDashboardScreen(
                                uiState = dashboardUiState,
                                onOpenSettings = { pushRoute(CaregiverRoute.Settings) },
                                onOpenMedications = { selectedTab = CaregiverTab.MEDICATIONS },
                                onOpenAppointments = { selectedTab = CaregiverTab.APPOINTMENTS },
                                onOpenBloodPressure = { selectedTab = CaregiverTab.BLOOD_PRESSURE },
                                onResolveAlert = onResolveAlert
                            )

                            CaregiverTab.PATIENTS -> CaregiverPatientsScreen(
                                patientSummaries = patientSummaries,
                                onAddPatient = { pushRoute(CaregiverRoute.EditPatient(null)) },
                                onEditPatient = { patient ->
                                    pushRoute(CaregiverRoute.EditPatient(patient.id))
                                },
                                onDeletePatient = onDeletePatient,
                                onResetPatientCode = onResetPatientCode
                            )

                            CaregiverTab.MEDICATIONS -> CaregiverMedicationsScreen(
                                patients = patients,
                                medications = validMedications,
                                onAddMedication = { patientId ->
                                    pushRoute(CaregiverRoute.EditMedication(null, patientId))
                                },
                                onSelectMedication = { med ->
                                    pushRoute(CaregiverRoute.ViewMedication(med.id))
                                },
                                onToggleTaken = onToggleMedicationTaken
                            )

                            CaregiverTab.APPOINTMENTS -> CaregiverAppointmentsScreen(
                                patients = patients,
                                appointments = validAppointments,
                                onAddAppointment = { patientId ->
                                    pushRoute(CaregiverRoute.EditAppointment(null, patientId))
                                },
                                onEditAppointment = { appointment ->
                                    pushRoute(
                                        CaregiverRoute.EditAppointment(
                                            appointment.id,
                                            appointment.patientId
                                        )
                                    )
                                },
                                onDeleteAppointment = onDeleteAppointment
                            )

                            CaregiverTab.BLOOD_PRESSURE -> CaregiverBloodPressureScreen(
                                patients = patients,
                                records = validBloodPressures,
                                onRecordBloodPressure = onRecordBloodPressure,
                                onDeleteBloodPressure = onDeleteBloodPressure
                            )
                        }
                    }
                }
            }

            entry<CaregiverRoute.Settings> {
                CaregiverSettingsScreen(
                    notificationSettings = notificationSettings,
                    settings = settings.copy(caregiverName = resolvedCaregiverName),
                    needsRemoteReauth = needsRemoteReauth,
                    onSaveSettings = onSaveSettings,
                    onCheckPendingUploads = onCheckPendingUploads,
                    onSignOut = onSignOut,
                    onNavigateBack = ::popRoute
                )
            }

            entry<CaregiverRoute.EditPatient> { route ->
                val existing = route.patientId?.let { id -> patients.firstOrNull { it.id == id } }
                if (route.patientId != null && existing == null && hasLoadedPatients) {
                    LaunchedEffect(route) { popRoute() }
                } else if (route.patientId == null || existing != null) {
                    CaregiverEditPatientScreen(
                        existingPatient = existing,
                        onSave = { name, age, address, phone ->
                            onSavePatient(existing?.id, name, age, address, phone)
                            popRoute()
                        },
                        onNavigateBack = ::popRoute
                    )
                }
            }

            entry<CaregiverRoute.ViewMedication> { route ->
                val medication = medications.firstOrNull { it.id == route.medicationId }
                if (medication == null && hasLoadedMedications) {
                    LaunchedEffect(route) { popRoute() }
                } else if (medication != null) {
                    val patientName = patients.firstOrNull { it.id == medication.patientId }?.name
                        ?: stringResource(R.string.label_patient_default)
                    CaregiverMedicationDetailScreen(
                        medication = medication,
                        patientName = patientName,
                        onEdit = {
                            pushRoute(
                                CaregiverRoute.EditMedication(
                                    medicationId = medication.id,
                                    initialPatientId = medication.patientId
                                )
                            )
                        },
                        onDelete = {
                            onDeleteMedication(medication.id)
                            popRoute()
                        },
                        onToggleTaken = onToggleMedicationTaken,
                        onNavigateBack = ::popRoute
                    )
                }
            }

            entry<CaregiverRoute.EditMedication> { route ->
                val existing = route.medicationId?.let { id ->
                    medications.firstOrNull { it.id == id }
                }
                if (route.medicationId != null && existing == null && hasLoadedMedications) {
                    LaunchedEffect(route) { popRoute() }
                } else if (route.medicationId == null || existing != null) {
                    CaregiverEditMedicationScreen(
                        existingMedication = existing,
                        patients = patients,
                        initialPatientId = existing?.patientId ?: route.initialPatientId,
                        showPatientSelector = true,
                        onSave = { patientId, name, dosage, schedules, currentStock, minimumStock ->
                            onSaveMedication(
                                existing?.id,
                                patientId,
                                name,
                                dosage,
                                schedules,
                                currentStock,
                                minimumStock
                            )
                            popRoute()
                        },
                        onNavigateBack = ::popRoute
                    )
                }
            }

            entry<CaregiverRoute.EditAppointment> { route ->
                val existing = route.appointmentId?.let { id ->
                    appointments.firstOrNull { it.id == id }
                }
                if (route.appointmentId != null && existing == null && hasLoadedAppointments) {
                    LaunchedEffect(route) { popRoute() }
                } else if (route.appointmentId == null || existing != null) {
                    AppointmentFormScreen(
                        existingAppointment = existing,
                        patients = patients,
                        initialPatientId = existing?.patientId ?: route.initialPatientId,
                        showPatientSelector = true,
                        onSave = { patientId, specialty, date, time, location, notes ->
                            onSaveAppointment(
                                existing?.id,
                                patientId,
                                specialty,
                                date,
                                time,
                                location,
                                notes
                            )
                            popRoute()
                        },
                        onNavigateBack = ::popRoute
                    )
                }
            }
        }
    )
}

@androidx.compose.ui.tooling.preview.Preview(showBackground = true)
@Composable
private fun CaregiverMainScaffoldPreview() {
    pt.ubi.di.pdm.monimed.ui.theme.MoniMedTheme {
        CaregiverMainScaffold(
            settings = pt.ubi.di.pdm.monimed.ui.model.PreviewFixtures.caregiverSettings,
            patients = pt.ubi.di.pdm.monimed.ui.model.PreviewFixtures.patients,
            medications = pt.ubi.di.pdm.monimed.ui.model.PreviewFixtures.medications,
            appointments = pt.ubi.di.pdm.monimed.ui.model.PreviewFixtures.appointments,
            bloodPressureRecords = pt.ubi.di.pdm.monimed.ui.model.PreviewFixtures.bloodPressureRecords,
            alerts = pt.ubi.di.pdm.monimed.ui.model.PreviewFixtures.alerts,
            onSaveSettings = {},
            onSavePatient = { _, _, _, _, _ -> },
            onDeletePatient = {},
            onResetPatientCode = {},
            onSaveMedication = { _, _, _, _, _, _, _ -> },
            onDeleteMedication = {},
            onSaveAppointment = { _, _, _, _, _, _, _ -> },
            onDeleteAppointment = {},
            onSignOut = {}
        )
    }
}
