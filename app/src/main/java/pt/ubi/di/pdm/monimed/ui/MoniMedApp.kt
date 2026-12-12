package pt.ubi.di.pdm.monimed.ui

import android.Manifest
import android.content.Context
import android.content.pm.ActivityInfo
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.edit
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.savedstate.serialization.SavedStateConfiguration
import co.touchlab.kermit.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import pt.ubi.di.pdm.monimed.R
import pt.ubi.di.pdm.monimed.notifications.FallDetectionService
import pt.ubi.di.pdm.monimed.notifications.MedicationReminderScheduler
import pt.ubi.di.pdm.monimed.ui.components.MedicationNotificationSettings
import pt.ubi.di.pdm.monimed.ui.components.PermissionOnboardingDialog
import pt.ubi.di.pdm.monimed.ui.components.collectMissingRuntimePermissions
import pt.ubi.di.pdm.monimed.ui.components.readSpecialPermissionsState
import pt.ubi.di.pdm.monimed.ui.navigation.MoniMedNavTransitions
import pt.ubi.di.pdm.monimed.ui.screens.auth.CaregiverLoginScreen
import pt.ubi.di.pdm.monimed.ui.screens.auth.CaregiverRegisterScreen
import pt.ubi.di.pdm.monimed.ui.screens.auth.OtpVerificationScreen
import pt.ubi.di.pdm.monimed.ui.screens.auth.PatientPinScreen
import pt.ubi.di.pdm.monimed.ui.screens.auth.RoleSelectionScreen
import pt.ubi.di.pdm.monimed.ui.screens.caregiver.CaregiverEditMedicationScreen
import pt.ubi.di.pdm.monimed.ui.screens.caregiver.CaregiverMainScaffold
import pt.ubi.di.pdm.monimed.ui.screens.common.AppointmentFormScreen
import pt.ubi.di.pdm.monimed.ui.screens.patient.AutonomousAppointmentsScreen
import pt.ubi.di.pdm.monimed.ui.screens.patient.AutonomousBloodPressureHistoryScreen
import pt.ubi.di.pdm.monimed.ui.screens.patient.PatientBloodPressureScreen
import pt.ubi.di.pdm.monimed.ui.screens.patient.PatientHomeScreen
import pt.ubi.di.pdm.monimed.ui.screens.patient.PatientMedicationsScreen
import pt.ubi.di.pdm.monimed.ui.screens.patient.PatientSosScreen
import pt.ubi.di.pdm.monimed.ui.state.ActiveSessionRole
import pt.ubi.di.pdm.monimed.ui.viewmodel.MoniMedViewModel

private val appLogger = Logger.withTag("MoniMedApp")

private sealed interface AuthRoute : NavKey {
    @Serializable
    data object RoleSelection : AuthRoute

    @Serializable
    data object PatientPin : AuthRoute

    @Serializable
    data class Login(val isAutonomous: Boolean) : AuthRoute

    @Serializable
    data class Register(val isAutonomous: Boolean) : AuthRoute

    @Serializable
    data class VerifyOtp(val isAutonomous: Boolean) : AuthRoute
}

private sealed interface PatientRoute : NavKey {
    @Serializable
    data object Home : PatientRoute

    @Serializable
    data object Medications : PatientRoute

    @Serializable
    data object BloodPressure : PatientRoute

    @Serializable
    data object Sos : PatientRoute

    @Serializable
    data object AutonomousAppointments : PatientRoute

    @Serializable
    data object AutonomousBpHistory : PatientRoute

    @Serializable
    data class AutonomousEditMedication(val medicationId: String? = null) : PatientRoute

    @Serializable
    data class AutonomousEditAppointment(val appointmentId: String? = null) : PatientRoute
}

private val RootNavSavedStateConfig = SavedStateConfiguration {
    serializersModule = SerializersModule {
        polymorphic(NavKey::class) {
            subclass(AuthRoute.RoleSelection::class, AuthRoute.RoleSelection.serializer())
            subclass(AuthRoute.PatientPin::class, AuthRoute.PatientPin.serializer())
            subclass(AuthRoute.Login::class, AuthRoute.Login.serializer())
            subclass(AuthRoute.Register::class, AuthRoute.Register.serializer())
            subclass(AuthRoute.VerifyOtp::class, AuthRoute.VerifyOtp.serializer())
            subclass(PatientRoute.Home::class, PatientRoute.Home.serializer())
            subclass(PatientRoute.Medications::class, PatientRoute.Medications.serializer())
            subclass(PatientRoute.BloodPressure::class, PatientRoute.BloodPressure.serializer())
            subclass(PatientRoute.Sos::class, PatientRoute.Sos.serializer())
            subclass(
                PatientRoute.AutonomousAppointments::class,
                PatientRoute.AutonomousAppointments.serializer()
            )
            subclass(
                PatientRoute.AutonomousBpHistory::class,
                PatientRoute.AutonomousBpHistory.serializer()
            )
            subclass(
                PatientRoute.AutonomousEditMedication::class,
                PatientRoute.AutonomousEditMedication.serializer()
            )
            subclass(
                PatientRoute.AutonomousEditAppointment::class,
                PatientRoute.AutonomousEditAppointment.serializer()
            )
        }
    }
}

/**
 * Root Jetpack Compose application router powered by Navigation 3 ([NavDisplay] + [rememberNavBackStack]).
 * Switches cleanly between Auth, Caregiver, Dependent Patient, and Autonomous Patient flows.
 */
@Composable
fun MoniMedApp(
    modifier: Modifier = Modifier,
    viewModel: MoniMedViewModel = viewModel(factory = MoniMedViewModel.Factory)
) {
    val context = LocalContext.current
    val activity = LocalActivity.current

    val activeSessionRole by viewModel.activeSessionRole.collectAsStateWithLifecycle()

    DisposableEffect(activity, activeSessionRole) {
        if (activity != null) {
            activity.requestedOrientation = if (activeSessionRole == ActiveSessionRole.DEPENDENT_PATIENT) {
                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            } else {
                ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
        onDispose {}
    }
    val initializing by viewModel.isSessionInitializing.collectAsStateWithLifecycle()
    val needsRemoteReauth by viewModel.needsRemoteReauthBanner.collectAsStateWithLifecycle()
    val authState by viewModel.authState.collectAsStateWithLifecycle()
    val caregiverSettings by viewModel.caregiverSettings.collectAsStateWithLifecycle()
    val autonomousProfile by viewModel.autonomousProfile.collectAsStateWithLifecycle()
    val patients by viewModel.patients.collectAsStateWithLifecycle()
    val hasLoadedPatients by viewModel.hasLoadedPatients.collectAsStateWithLifecycle()
    val hasLoadedMedications by viewModel.hasLoadedMedications.collectAsStateWithLifecycle()
    val hasLoadedAppointments by viewModel.hasLoadedAppointments.collectAsStateWithLifecycle()
    val medications by viewModel.medications.collectAsStateWithLifecycle()
    val reminderAccount by viewModel.reminderAccount.collectAsStateWithLifecycle()
    val appointments by viewModel.appointments.collectAsStateWithLifecycle()
    val bloodPressureRecords by viewModel.bloodPressureRecords.collectAsStateWithLifecycle()
    val alerts by viewModel.alerts.collectAsStateWithLifecycle()

    val authBackStack = rememberNavBackStack(RootNavSavedStateConfig, AuthRoute.RoleSelection)
    val patientBackStack = rememberNavBackStack(RootNavSavedStateConfig, PatientRoute.Home)

    val activePatientForMonitor = patients.firstOrNull()
    val isPatientRole = activeSessionRole == ActiveSessionRole.DEPENDENT_PATIENT ||
        activeSessionRole == ActiveSessionRole.AUTONOMOUS_PATIENT
    val isAutonomousMonitor = activeSessionRole == ActiveSessionRole.AUTONOMOUS_PATIENT
    val monitorSosPhone = if (isAutonomousMonitor) autonomousProfile.sosPhone else ""
    val monitorTarget = if (isPatientRole && activePatientForMonitor != null) {
        val enabled = if (isAutonomousMonitor) {
            autonomousProfile.fallDetectionEnabled
        } else {
            activePatientForMonitor.fallDetectionEnabled
        }
        if (enabled) activePatientForMonitor else null
    } else {
        null
    }

    val onboardingPrefs = remember(context) {
        context.applicationContext.getSharedPreferences(ONBOARDING_PREFS_NAME, Context.MODE_PRIVATE)
    }
    var runtimePromptedForRole by rememberSaveable {
        mutableStateOf(onboardingPrefs.getString(KEY_RUNTIME_PROMPTED_ROLE, null))
    }
    var onboardingDismissedForRole by rememberSaveable {
        mutableStateOf(onboardingPrefs.getString(KEY_ONBOARDING_DISMISSED_ROLE, null))
    }
    var showPermissionOnboardingDialog by rememberSaveable { mutableStateOf(false) }
    var specialPermissionsState by remember {
        mutableStateOf(readSpecialPermissionsState(context, activeSessionRole))
    }

    fun refreshSpecialPermissionsAndMaybeShow(role: ActiveSessionRole) {
        val updated = readSpecialPermissionsState(context, role)
        specialPermissionsState = updated
        showPermissionOnboardingDialog = role != ActiveSessionRole.DISCONNECTED &&
            updated.hasPending &&
            onboardingDismissedForRole != role.name
    }

    val runtimePermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results[Manifest.permission.POST_NOTIFICATIONS] == true) {
            viewModel.syncFcmToken()
        }
        val grantedLocation = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (grantedLocation && monitorTarget != null) {
            try {
                FallDetectionService.start(
                    context = context,
                    patientId = monitorTarget.id,
                    patientName = monitorTarget.name,
                    isAutonomous = isAutonomousMonitor,
                    sosPhone = monitorSosPhone
                )
            } catch (e: Exception) {
                appLogger.w(e) { "Unable to refresh fall detection service after location grant" }
            }
        }
        refreshSpecialPermissionsAndMaybeShow(activeSessionRole)
    }

    fun popAuthRoute() {
        viewModel.cancelOtpChallenge()
        if (authBackStack.size > 1) {
            authBackStack.removeAt(authBackStack.lastIndex)
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshCurrentDate()
        if (activeSessionRole == ActiveSessionRole.CAREGIVER) {
            viewModel.syncFcmToken()
        }
        if (activeSessionRole != ActiveSessionRole.DISCONNECTED) {
            val updated = readSpecialPermissionsState(context, activeSessionRole)
            specialPermissionsState = updated
            if (showPermissionOnboardingDialog && !updated.hasPending) {
                showPermissionOnboardingDialog = false
            }
        }
    }

    LaunchedEffect(activeSessionRole, initializing) {
        when (activeSessionRole) {
            ActiveSessionRole.DISCONNECTED -> {
                if (!initializing) {
                    runtimePromptedForRole = null
                    onboardingDismissedForRole = null
                    onboardingPrefs.edit {
                        remove(KEY_RUNTIME_PROMPTED_ROLE)
                        remove(KEY_ONBOARDING_DISMISSED_ROLE)
                    }
                }
                showPermissionOnboardingDialog = false
                patientBackStack.clear()
                patientBackStack.add(PatientRoute.Home)
            }

            ActiveSessionRole.CAREGIVER,
            ActiveSessionRole.DEPENDENT_PATIENT,
            ActiveSessionRole.AUTONOMOUS_PATIENT -> {
                authBackStack.clear()
                authBackStack.add(AuthRoute.RoleSelection)
                val missingRuntime = collectMissingRuntimePermissions(context, activeSessionRole)
                if (missingRuntime.isNotEmpty() && runtimePromptedForRole != activeSessionRole.name) {
                    runtimePromptedForRole = activeSessionRole.name
                    onboardingPrefs.edit { putString(KEY_RUNTIME_PROMPTED_ROLE, activeSessionRole.name) }
                    runtimePermissionsLauncher.launch(missingRuntime.toTypedArray())
                } else {
                    refreshSpecialPermissionsAndMaybeShow(activeSessionRole)
                }
            }
        }
    }

    LaunchedEffect(
        monitorTarget?.id,
        monitorTarget?.name,
        isAutonomousMonitor,
        monitorSosPhone
    ) {
        if (monitorTarget != null) {
            try {
                FallDetectionService.start(
                    context = context,
                    patientId = monitorTarget.id,
                    patientName = monitorTarget.name,
                    isAutonomous = isAutonomousMonitor,
                    sosPhone = monitorSosPhone
                )
            } catch (e: Exception) {
                appLogger.w(e) { "Unable to start fall detection service" }
            }
        } else {
            try {
                FallDetectionService.stop(context)
            } catch (e: Exception) {
                appLogger.w(e) { "Unable to stop fall detection service" }
            }
        }
    }

    val account = reminderAccount?.takeIf {
        when (activeSessionRole) {
            ActiveSessionRole.CAREGIVER -> it.caregiver
            ActiveSessionRole.AUTONOMOUS_PATIENT -> !it.caregiver && !it.dependent
            ActiveSessionRole.DEPENDENT_PATIENT -> it.dependent
            ActiveSessionRole.DISCONNECTED -> false
        }
    }
    LaunchedEffect(initializing, activeSessionRole, account, medications) {
        if (initializing) return@LaunchedEffect
        if (activeSessionRole == ActiveSessionRole.DISCONNECTED) {
            withContext(Dispatchers.IO) {
                MedicationReminderScheduler.syncAlarms(context, emptyList(), null)
            }
        } else if (account != null && account.patients.isNotEmpty() && medications.isNotEmpty()) {
            withContext(Dispatchers.IO) {
                MedicationReminderScheduler.syncAlarms(context, medications, account)
            }
        } else {
            // Empty initial StateFlow values must not erase saved alarms while Room loads.
            try {
                withContext(Dispatchers.IO) {
                    MedicationReminderScheduler.rescheduleFromDatabase(context)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                appLogger.w(e) { "Unable to refresh medication alarms" }
            }
        }
    }

    val notificationSettings: @Composable () -> Unit = {
        if (account != null) {
            MedicationNotificationSettings(medications, account, onEnabled = {
                if (account.caregiver) viewModel.syncFcmToken()
            })
        }
    }

    if (showPermissionOnboardingDialog && activeSessionRole != ActiveSessionRole.DISCONNECTED) {
        PermissionOnboardingDialog(
            role = activeSessionRole,
            state = specialPermissionsState,
            onDismiss = {
                onboardingDismissedForRole = activeSessionRole.name
                onboardingPrefs.edit { putString(KEY_ONBOARDING_DISMISSED_ROLE, activeSessionRole.name) }
                showPermissionOnboardingDialog = false
            }
        )
    }

    LaunchedEffect(authState.pendingOtp, activeSessionRole) {
        if (activeSessionRole != ActiveSessionRole.DISCONNECTED) return@LaunchedEffect
        val pending = authState.pendingOtp
        val topRoute = authBackStack.lastOrNull()
        if (pending != null && topRoute !is AuthRoute.VerifyOtp) {
            authBackStack.pushUnique(AuthRoute.VerifyOtp(isAutonomous = pending.isAutonomous))
        } else if (pending == null && topRoute is AuthRoute.VerifyOtp) {
            authBackStack.removeAt(authBackStack.lastIndex)
        }
    }

    val errorMessageText = authState.errorMessage?.asString()
    val infoMessageText = authState.infoMessage?.asString()

    when (activeSessionRole) {
        ActiveSessionRole.DISCONNECTED -> {
            NavDisplay(
                modifier = modifier,
                backStack = authBackStack,
                onBack = {
                    viewModel.cancelOtpChallenge()
                    if (authBackStack.size > 1) {
                        authBackStack.removeAt(authBackStack.lastIndex)
                    }
                },
                entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator()),
                transitionSpec = { MoniMedNavTransitions.forward() },
                popTransitionSpec = { MoniMedNavTransitions.pop() },
                predictivePopTransitionSpec = { MoniMedNavTransitions.pop() },
                entryProvider = entryProvider {
                    entry<AuthRoute.RoleSelection> {
                        RoleSelectionScreen(
                            onSelectDependentPatient = {
                                viewModel.clearAuthMessages()
                                authBackStack.pushUnique(AuthRoute.PatientPin)
                            },
                            onSelectAutonomousPatient = {
                                viewModel.clearAuthMessages()
                                authBackStack.pushUnique(AuthRoute.Login(isAutonomous = true))
                            },
                            onSelectCaregiver = {
                                viewModel.clearAuthMessages()
                                authBackStack.pushUnique(AuthRoute.Login(isAutonomous = false))
                            }
                        )
                    }

                    entry<AuthRoute.PatientPin> {
                        PatientPinScreen(
                            isLoading = authState.isLoading,
                            errorMessage = errorMessageText,
                            onConfirmCode = viewModel::linkPatientWithCode,
                            onNavigateBack = ::popAuthRoute
                        )
                    }

                    entry<AuthRoute.Login> { route ->
                        CaregiverLoginScreen(
                            isAutonomous = route.isAutonomous,
                            isLoading = authState.isLoading,
                            errorMessage = errorMessageText,
                            infoMessage = infoMessageText,
                            onRequestOtp = { phone ->
                                viewModel.requestLoginOtp(phone, isAutonomous = route.isAutonomous)
                            },
                            onCreateAccount = {
                                viewModel.clearAuthMessages()
                                authBackStack.pushUnique(AuthRoute.Register(isAutonomous = route.isAutonomous))
                            },
                            onNavigateBack = ::popAuthRoute
                        )
                    }

                    entry<AuthRoute.Register> { route ->
                        CaregiverRegisterScreen(
                            isAutonomous = route.isAutonomous,
                            isLoading = authState.isLoading,
                            errorMessage = errorMessageText,
                            onRegister = { name, phone, sosPhone ->
                                viewModel.requestRegistrationOtp(
                                    name = name,
                                    rawPhone = phone,
                                    rawSosPhone = sosPhone,
                                    isAutonomous = route.isAutonomous
                                )
                            },
                            onNavigateBack = ::popAuthRoute
                        )
                    }

                    entry<AuthRoute.VerifyOtp> {
                        val phoneE164 = authState.pendingOtp?.phoneE164.orEmpty()
                        OtpVerificationScreen(
                            phoneE164 = phoneE164,
                            isLoading = authState.isLoading,
                            isVerifyingOtp = authState.isVerifyingOtp,
                            isResendingOtp = authState.isResendingOtp,
                            errorMessage = errorMessageText,
                            infoMessage = infoMessageText,
                            onVerifyOtp = viewModel::verifyOtpCode,
                            onResendOtp = viewModel::resendOtpCode,
                            onChangePhone = {
                                viewModel.cancelOtpChallenge()
                                if (authBackStack.size > 1 && authBackStack.lastOrNull() is AuthRoute.VerifyOtp) {
                                    authBackStack.removeAt(authBackStack.lastIndex)
                                }
                            }
                        )
                    }
                }
            )
        }

        ActiveSessionRole.CAREGIVER -> {
            CaregiverMainScaffold(
                notificationSettings = notificationSettings,
                modifier = modifier,
                settings = caregiverSettings,
                needsRemoteReauth = needsRemoteReauth,
                patients = patients,
                medications = medications,
                appointments = appointments,
                bloodPressureRecords = bloodPressureRecords,
                alerts = alerts,
                onSaveSettings = viewModel::saveSettings,
                onCheckPendingUploads = viewModel::hasPendingUploads,
                onSavePatient = viewModel::savePatient,
                onDeletePatient = viewModel::deletePatient,
                onResetPatientCode = viewModel::resetPatientPairingCode,
                onSaveMedication = { id, patientId, name, dosage, schedules, currentStock, minimumStock ->
                    viewModel.saveMedication(
                        id = id,
                        patientId = patientId,
                        name = name,
                        dosage = dosage,
                        schedules = schedules,
                        currentStock = currentStock,
                        minimumStock = minimumStock
                    )
                },
                onDeleteMedication = viewModel::deleteMedication,
                onSaveAppointment = viewModel::saveAppointment,
                onDeleteAppointment = viewModel::deleteAppointment,
                onResolveAlert = viewModel::resolveAlert,
                onToggleMedicationTaken = viewModel::toggleMedicationTaken,
                onRecordBloodPressure = viewModel::recordBloodPressure,
                onDeleteBloodPressure = viewModel::deleteBloodPressure,
                hasLoadedPatients = hasLoadedPatients,
                hasLoadedMedications = hasLoadedMedications,
                hasLoadedAppointments = hasLoadedAppointments,
                onSignOut = viewModel::signOut
            )
        }

        ActiveSessionRole.DEPENDENT_PATIENT,
        ActiveSessionRole.AUTONOMOUS_PATIENT -> {
            val currentPatient = patients.firstOrNull()
            val patientId = currentPatient?.id
            val isAutonomous = activeSessionRole == ActiveSessionRole.AUTONOMOUS_PATIENT
            val activePatientName = if (isAutonomous) {
                currentPatient?.name ?: autonomousProfile.name.ifBlank {
                    stringResource(R.string.label_patient_default)
                }
            } else {
                currentPatient?.name ?: stringResource(R.string.label_patient_default)
            }

            val patientMeds = remember(medications, patientId) {
                if (patientId != null) {
                    medications.filter { it.patientId == patientId }
                } else {
                    medications
                }
            }
            val patientAppointments = remember(appointments, patientId) {
                if (patientId != null) {
                    appointments.filter { it.patientId == patientId }
                } else {
                    appointments
                }
            }
            val patientBp = remember(bloodPressureRecords, patientId) {
                if (patientId != null) {
                    bloodPressureRecords.filter { it.patientId == patientId }
                } else {
                    bloodPressureRecords
                }
            }

            fun popPatientRoute() {
                if (patientBackStack.size > 1) {
                    patientBackStack.removeAt(patientBackStack.lastIndex)
                }
            }

            NavDisplay(
                modifier = modifier,
                backStack = patientBackStack,
                onBack = ::popPatientRoute,
                entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator()),
                transitionSpec = { MoniMedNavTransitions.forward() },
                popTransitionSpec = { MoniMedNavTransitions.pop() },
                predictivePopTransitionSpec = { MoniMedNavTransitions.pop() },
                entryProvider = entryProvider {
                    entry<PatientRoute.Home> {
                        PatientHomeScreen(
                            notificationSettings = notificationSettings,
                            patientName = activePatientName,
                            isAutonomous = isAutonomous,
                            autonomousSosPhone = autonomousProfile.sosPhone,
                            fallDetectionEnabled = if (isAutonomous) {
                                autonomousProfile.fallDetectionEnabled
                            } else {
                                currentPatient?.fallDetectionEnabled ?: true
                            },
                            needsRemoteReauth = needsRemoteReauth,
                            medications = patientMeds,
                            nextAppointment = patientAppointments.firstOrNull { it.isUpcoming },
                            latestBloodPressure = patientBp.firstOrNull(),
                            onOpenMedications = { patientBackStack.pushUnique(PatientRoute.Medications) },
                            onMarkNextDoseGroup = { slot, meds -> viewModel.markDosesForSlot(slot, meds) },
                            onOpenBloodPressure = { patientBackStack.pushUnique(PatientRoute.BloodPressure) },
                            onOpenAppointments = {
                                patientBackStack.pushUnique(PatientRoute.AutonomousAppointments)
                            },
                            onOpenSos = { patientBackStack.pushUnique(PatientRoute.Sos) },
                            onUpdateSosPhone = viewModel::updateAutonomousSosPhone,
                            onUpdateFallDetection = viewModel::updateAutonomousFallDetection,
                            onVerifyCaregiverPin = viewModel::verifyCaregiverPin,
                            onCheckPendingUploads = viewModel::hasPendingUploads,
                            onSignOut = viewModel::signOut
                        )
                    }

                    entry<PatientRoute.Medications> {
                        PatientMedicationsScreen(
                            medications = patientMeds,
                            onToggleTaken = { med, slot -> viewModel.toggleMedicationTaken(med, slot) },
                            onAddMedication = if (isAutonomous && patientId != null) {
                                { patientBackStack.pushUnique(PatientRoute.AutonomousEditMedication(null)) }
                            } else {
                                null
                            },
                            onEditMedication = if (isAutonomous) {
                                { med -> patientBackStack.pushUnique(PatientRoute.AutonomousEditMedication(med.id)) }
                            } else {
                                null
                            },
                            onDeleteMedication = if (isAutonomous) {
                                viewModel::deleteMedication
                            } else {
                                null
                            },
                            onOpenSos = { patientBackStack.pushUnique(PatientRoute.Sos) },
                            onNavigateBack = ::popPatientRoute
                        )
                    }

                    entry<PatientRoute.BloodPressure> {
                        PatientBloodPressureScreen(
                            latestRecord = patientBp.firstOrNull(),
                            canRecord = patientId != null,
                            onRecordBloodPressure = { sys, dia ->
                                if (patientId != null) {
                                    viewModel.recordBloodPressure(patientId, sys, dia)
                                }
                            },
                            onOpenHistory = if (isAutonomous) {
                                { patientBackStack.pushUnique(PatientRoute.AutonomousBpHistory) }
                            } else {
                                null
                            },
                            onOpenSos = { patientBackStack.pushUnique(PatientRoute.Sos) },
                            onNavigateBack = ::popPatientRoute
                        )
                    }

                    entry<PatientRoute.AutonomousBpHistory> {
                        AutonomousBloodPressureHistoryScreen(
                            records = patientBp,
                            onOpenSos = { patientBackStack.pushUnique(PatientRoute.Sos) },
                            onNavigateBack = ::popPatientRoute,
                            onDeleteBloodPressure = viewModel::deleteBloodPressure
                        )
                    }

                    entry<PatientRoute.AutonomousAppointments> {
                        AutonomousAppointmentsScreen(
                            appointments = patientAppointments,
                            onAddAppointment = if (isAutonomous && patientId != null) {
                                { patientBackStack.pushUnique(PatientRoute.AutonomousEditAppointment(null)) }
                            } else {
                                null
                            },
                            onEditAppointment = { appointment ->
                                patientBackStack.pushUnique(PatientRoute.AutonomousEditAppointment(appointment.id))
                            },
                            onDeleteAppointment = viewModel::deleteAppointment,
                            onOpenSos = { patientBackStack.pushUnique(PatientRoute.Sos) },
                            onNavigateBack = ::popPatientRoute
                        )
                    }

                    entry<PatientRoute.AutonomousEditMedication> { route ->
                        val existing = route.medicationId?.let { id ->
                            medications.firstOrNull { it.id == id }
                        }
                        val targetPatientId = existing?.patientId ?: patientId
                        val shouldWait = (route.medicationId != null && !hasLoadedMedications) ||
                            (!hasLoadedPatients && targetPatientId == null)
                        if (!shouldWait && ((route.medicationId != null && existing == null) || targetPatientId == null)) {
                            LaunchedEffect(route) { popPatientRoute() }
                        } else if (targetPatientId != null && (route.medicationId == null || existing != null)) {
                            CaregiverEditMedicationScreen(
                                existingMedication = existing,
                                patients = patients,
                                initialPatientId = targetPatientId,
                                showPatientSelector = false,
                                onSave = { pId, name, dosage, schedules, currentStock, minimumStock ->
                                    viewModel.saveMedication(
                                        id = existing?.id,
                                        patientId = pId,
                                        name = name,
                                        dosage = dosage,
                                        schedules = schedules,
                                        currentStock = currentStock,
                                        minimumStock = minimumStock
                                    )
                                    popPatientRoute()
                                },
                                onNavigateBack = ::popPatientRoute
                            )
                        }
                    }

                    entry<PatientRoute.AutonomousEditAppointment> { route ->
                        val existing = route.appointmentId?.let { id ->
                            appointments.firstOrNull { it.id == id }
                        }
                        val targetPatientId = existing?.patientId ?: patientId
                        val shouldWait = (route.appointmentId != null && !hasLoadedAppointments) ||
                            (!hasLoadedPatients && targetPatientId == null)
                        if (!shouldWait && ((route.appointmentId != null && existing == null) || targetPatientId == null)) {
                            LaunchedEffect(route) { popPatientRoute() }
                        } else if (targetPatientId != null && (route.appointmentId == null || existing != null)) {
                            AppointmentFormScreen(
                                existingAppointment = existing,
                                patients = patients,
                                initialPatientId = targetPatientId,
                                showPatientSelector = false,
                                onSave = { pId, specialty, date, time, location, notes ->
                                    viewModel.saveAppointment(
                                        existing?.id,
                                        pId,
                                        specialty,
                                        date,
                                        time,
                                        location,
                                        notes
                                    )
                                    popPatientRoute()
                                },
                                onNavigateBack = ::popPatientRoute
                            )
                        }
                    }

                    entry<PatientRoute.Sos> {
                        PatientSosScreen(
                            patientName = activePatientName,
                            isAutonomous = isAutonomous,
                            sosPhone = autonomousProfile.sosPhone,
                            onSendSosNow = { lat, lng ->
                                if (patientId != null) {
                                    viewModel.sendSosAlert(
                                        patientId = patientId,
                                        senderName = activePatientName,
                                        latitude = lat,
                                        longitude = lng
                                    )
                                }
                            },
                            onCancel = ::popPatientRoute
                        )
                    }
                }
            )
        }
    }
}

private const val ONBOARDING_PREFS_NAME = "monimed_onboarding"
private const val KEY_RUNTIME_PROMPTED_ROLE = "runtime_prompted_role"
private const val KEY_ONBOARDING_DISMISSED_ROLE = "onboarding_dismissed_role"

private fun <T : Any> MutableList<T>.pushUnique(route: T) {
    if (lastOrNull() != route) {
        add(route)
    }
}
