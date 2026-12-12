package pt.ubi.di.pdm.monimed.ui.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import co.touchlab.kermit.Logger
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.exceptions.RestException
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import pt.ubi.di.pdm.monimed.MoniMedApplication
import pt.ubi.di.pdm.monimed.R
import pt.ubi.di.pdm.monimed.data.repository.AccountRoleMismatchException
import pt.ubi.di.pdm.monimed.data.repository.CaregiverPinRateLimitedException
import pt.ubi.di.pdm.monimed.data.repository.MoniMedRepositoryContract
import pt.ubi.di.pdm.monimed.data.repository.parseAppointmentDate
import pt.ubi.di.pdm.monimed.data.repository.parseAppointmentTime
import pt.ubi.di.pdm.monimed.data.repository.suspendRunCatching
import pt.ubi.di.pdm.monimed.data.sync.normalizePortuguesePhone
import pt.ubi.di.pdm.monimed.ui.state.ActiveSessionRole
import pt.ubi.di.pdm.monimed.ui.state.AlertUi
import pt.ubi.di.pdm.monimed.ui.state.AppointmentUi
import pt.ubi.di.pdm.monimed.ui.state.AuthUiState
import pt.ubi.di.pdm.monimed.ui.state.AutonomousProfileUi
import pt.ubi.di.pdm.monimed.ui.state.BloodPressureUi
import pt.ubi.di.pdm.monimed.ui.state.CaregiverSettingsUi
import pt.ubi.di.pdm.monimed.ui.state.MedicationUi
import pt.ubi.di.pdm.monimed.ui.state.PatientUi
import pt.ubi.di.pdm.monimed.ui.state.PendingOtpChallenge
import pt.ubi.di.pdm.monimed.ui.state.TIME_SLOT_FORMATTER
import pt.ubi.di.pdm.monimed.ui.state.UiText
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import kotlin.time.Duration.Companion.milliseconds
import pt.ubi.di.pdm.monimed.ui.state.observeScheduledMedications
import pt.ubi.di.pdm.monimed.notifications.ReminderAccount

class MoniMedViewModel(
    private val repository: MoniMedRepositoryContract,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val currentDateFlow: StateFlow<String> =
        savedStateHandle.getStateFlow(KEY_CURRENT_DATE, LocalDate.now().toString())
    private val explicitSignOut: StateFlow<Boolean> =
        savedStateHandle.getStateFlow(KEY_EXPLICIT_SIGN_OUT, false)
    private val hasLoadedLocalRole = MutableStateFlow(false)
    private val _hasLoadedPatients = MutableStateFlow(false)
    val hasLoadedPatients: StateFlow<Boolean> = _hasLoadedPatients.asStateFlow()
    private val _hasLoadedMedications = MutableStateFlow(false)
    val hasLoadedMedications: StateFlow<Boolean> = _hasLoadedMedications.asStateFlow()
    private val _hasLoadedAppointments = MutableStateFlow(false)
    val hasLoadedAppointments: StateFlow<Boolean> = _hasLoadedAppointments.asStateFlow()
    private val isAuthTransitionInProgress = MutableStateFlow(false)
    private val isAwaitingPostLinkSync = MutableStateFlow(false)
    private var activeSignOutJob: Job? = null
    private var activeAuthJob: Job? = null

    private val _authState = MutableStateFlow(AuthUiState())
    val authState: StateFlow<AuthUiState> = _authState.asStateFlow()

    val isSessionInitializing: StateFlow<Boolean> = combine(
        repository.sessionStatus,
        hasLoadedLocalRole
    ) { status, localLoaded ->
        status is SessionStatus.Initializing || !localLoaded
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = true
    )

    val activeSessionRole: StateFlow<ActiveSessionRole> = combine(
        explicitSignOut,
        repository.sessionStatus,
        repository.observeCurrentProfile(),
        repository.observePatients(),
        isAwaitingPostLinkSync
    ) { signedOut, sessionStatus, profile, patientList, awaitingPostLink ->
        if (patientList.isNotEmpty() || signedOut) {
            isAwaitingPostLinkSync.value = false
        }
        resolveActiveSessionRole(
            isExplicitSignOut = signedOut,
            sessionStatus = sessionStatus,
            profileType = profile?.profileType,
            hasPatients = patientList.isNotEmpty(),
            isAwaitingPostLinkSync = awaitingPostLink
        )
    }.onEach {
        hasLoadedLocalRole.value = true
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = ActiveSessionRole.DISCONNECTED
    )

    val needsRemoteReauthBanner: StateFlow<Boolean> = combine(
        explicitSignOut,
        repository.sessionStatus,
        repository.observeCurrentProfile(),
        repository.observePatients()
    ) { signedOut, sessionStatus, profile, patientList ->
        !signedOut &&
            sessionStatus is SessionStatus.NotAuthenticated &&
            (profile != null || patientList.isNotEmpty())
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = false
    )

    val caregiverSettings: StateFlow<CaregiverSettingsUi> =
        repository.observeCurrentProfile().map { profile ->
            CaregiverSettingsUi(
                caregiverName = profile?.name.orEmpty(),
                caregiverPhone = profile?.phone.orEmpty(),
                caregiverCode = profile?.caregiverCode.orEmpty(),
                fallDetectionEnabled = profile?.fallDetectionEnabled ?: true
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = CaregiverSettingsUi(
                caregiverName = "",
                caregiverPhone = "",
                caregiverCode = "",
                fallDetectionEnabled = true
            )
        )

    val autonomousProfile: StateFlow<AutonomousProfileUi> =
        repository.observeCurrentProfile().map { profile ->
            AutonomousProfileUi(
                name = profile?.name.orEmpty(),
                phone = profile?.phone.orEmpty(),
                sosPhone = profile?.sosPhone.orEmpty(),
                fallDetectionEnabled = profile?.fallDetectionEnabled ?: true
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = AutonomousProfileUi(
                name = "",
                phone = "",
                sosPhone = ""
            )
        )

    val patients: StateFlow<List<PatientUi>> = repository.observePatients()
        .onEach { rows ->
            if (!explicitSignOut.value && (rows.isNotEmpty() || !isAuthTransitionInProgress.value)) {
                _hasLoadedPatients.value = true
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    internal val reminderAccount = combine(
        repository.observeCurrentProfile(), patients
    ) { profile, rows -> ReminderAccount.resolve(profile, rows) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val minuteClockFlow = flow {
        while (true) {
            val now = LocalDateTime.now()
            emit(now)
            val today = now.toLocalDate().toString()
            if (currentDateFlow.value != today) {
                savedStateHandle[KEY_CURRENT_DATE] = today
            }
            delay((60_000L - Math.floorMod(System.currentTimeMillis(), 60_000L)).milliseconds)
        }
    }.flowOn(Dispatchers.Default)

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val medications: StateFlow<List<MedicationUi>> = combine(
        currentDateFlow.flatMapLatest { date ->
            repository.observeScheduledMedications(LocalDate.parse(date))
        },
        minuteClockFlow
    ) { rows, _ ->
        rows
    }.onEach { rows ->
        if (!explicitSignOut.value && (rows.isNotEmpty() || !isAuthTransitionInProgress.value)) {
            _hasLoadedMedications.value = true
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    private val appointmentRefresh = MutableStateFlow(0L)

    val appointments: StateFlow<List<AppointmentUi>> = combine(
        repository.observeAppointments(),
        appointmentRefresh,
        minuteClockFlow
    ) { rows, _, now ->
        val cutoff = now.truncatedTo(ChronoUnit.MINUTES)
        rows.map { row ->
            val parsedDate = parseAppointmentDate(row.date)
            val parsedTime = parseAppointmentTime(row.time)
            val upcoming = parsedDate != null && parsedTime != null &&
                parsedDate.atTime(parsedTime) >= cutoff
            if (row.isUpcoming == upcoming) row else row.copy(isUpcoming = upcoming)
        }
    }.onEach { rows ->
        if (!explicitSignOut.value && (rows.isNotEmpty() || !isAuthTransitionInProgress.value)) {
            _hasLoadedAppointments.value = true
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val bloodPressureRecords: StateFlow<List<BloodPressureUi>> =
        repository.observeBloodPressureRecords().stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val alerts: StateFlow<List<AlertUi>> = repository.observeAlerts().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    init {
        viewModelScope.launch {
            try {
                repository.ensureDatabaseReady()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
            combine(
                explicitSignOut,
                isAuthTransitionInProgress,
                repository.sessionStatus,
                repository.observeCurrentProfile().map { it != null },
                repository.observePatients().map { it.isNotEmpty() }
            ) { signedOut, transitioning, status, hasProfile, hasPatients ->
                SessionSyncTrigger(
                    signedOut = signedOut,
                    transitioning = transitioning,
                    authenticatedUserId = (status as? SessionStatus.Authenticated)?.session?.user?.id,
                    hasLocalData = hasProfile || hasPatients
                )
            }.distinctUntilChanged().collect { state ->
                when {
                    !state.signedOut && !state.transitioning && state.authenticatedUserId != null -> {
                        repository.startSyncIfConfigured()
                        if (state.hasLocalData) {
                            syncFcmTokenSafely()
                        }
                    }
                    state.hasLocalData && !state.signedOut -> {
                        try {
                            repository.ensureDatabaseReady()
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                        }
                    }
                }
            }
        }
    }

    private suspend fun syncFcmTokenSafely() {
        try {
            repository.syncFcmTokenIfCaregiver()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }

    fun refreshCurrentDate() {
        appointmentRefresh.value++
        val today = LocalDate.now().toString()
        if (currentDateFlow.value != today) {
            savedStateHandle[KEY_CURRENT_DATE] = today
        }
    }

    fun syncFcmToken() {
        launchSafely {
            repository.syncFcmTokenIfCaregiver()
        }
    }

    fun clearAuthMessages() {
        _authState.value = _authState.value.copy(errorMessage = null, infoMessage = null)
    }

    fun cancelOtpChallenge() {
        activeAuthJob?.cancel()
        activeAuthJob = null
        _authState.value = AuthUiState()
        activeSignOutJob = viewModelScope.launch {
            try {
                if (explicitSignOut.value && repository.sessionStatus.first() is SessionStatus.Authenticated) {
                    repository.signOut()
                }
            } finally {
                isAuthTransitionInProgress.value = false
            }
        }
    }

    fun requestLoginOtp(rawPhone: String, isAutonomous: Boolean) {
        val normalizedPhone = normalizePortuguesePhone(rawPhone)
        if (normalizedPhone == null) {
            _authState.value = AuthUiState(
                errorMessage = UiText.StringResource(R.string.auth_error_invalid_phone_format)
            )
            return
        }
        activeAuthJob?.cancel()
        activeAuthJob = viewModelScope.launch {
            isAuthTransitionInProgress.value = true
            try {
                activeSignOutJob?.join()
                _authState.value = AuthUiState(isLoading = true)
                suspendRunCatching {
                    repository.requestLoginOtp(normalizedPhone)
                }.onSuccess {
                    _authState.value = AuthUiState(
                        infoMessage = UiText.StringResource(R.string.auth_info_otp_sent),
                        pendingOtp = PendingOtpChallenge(
                            phoneE164 = normalizedPhone,
                            isAutonomous = isAutonomous
                        )
                    )
                }.onFailure { error ->
                    _authState.value = AuthUiState(
                        errorMessage = mapAuthFailureToUiText(error, R.string.auth_error_otp_send_generic)
                    )
                }
            } finally {
                if (activeAuthJob === currentCoroutineContext()[Job]) {
                    isAuthTransitionInProgress.value = false
                }
            }
        }
    }

    fun requestRegistrationOtp(
        name: String,
        rawPhone: String,
        rawSosPhone: String,
        isAutonomous: Boolean
    ) {
        val trimmedName = name.trim()
        val normalizedPhone = normalizePortuguesePhone(rawPhone)
        val normalizedSos = if (isAutonomous) normalizePortuguesePhone(rawSosPhone) else null

        if (trimmedName.isBlank() || normalizedPhone == null) {
            _authState.value = AuthUiState(
                errorMessage = UiText.StringResource(
                    if (trimmedName.isBlank()) {
                        R.string.auth_error_register_fields
                    } else {
                        R.string.auth_error_invalid_phone_format
                    }
                )
            )
            return
        }
        if (isAutonomous && normalizedSos == null) {
            _authState.value = AuthUiState(
                errorMessage = UiText.StringResource(R.string.auth_error_missing_sos_phone)
            )
            return
        }

        activeAuthJob?.cancel()
        activeAuthJob = viewModelScope.launch {
            isAuthTransitionInProgress.value = true
            try {
                activeSignOutJob?.join()
                _authState.value = AuthUiState(isLoading = true)
                suspendRunCatching {
                    repository.requestRegistrationOtp(
                        name = trimmedName,
                        e164Phone = normalizedPhone,
                        sosPhone = normalizedSos,
                        isAutonomous = isAutonomous
                    )
                }.onSuccess {
                    _authState.value = AuthUiState(
                        infoMessage = UiText.StringResource(R.string.auth_info_otp_sent),
                        pendingOtp = PendingOtpChallenge(
                            phoneE164 = normalizedPhone,
                            isAutonomous = isAutonomous,
                            name = trimmedName,
                            sosPhone = normalizedSos.orEmpty()
                        )
                    )
                }.onFailure { error ->
                    _authState.value = AuthUiState(
                        errorMessage = mapAuthFailureToUiText(error, R.string.auth_error_register_generic)
                    )
                }
            } finally {
                if (activeAuthJob === currentCoroutineContext()[Job]) {
                    isAuthTransitionInProgress.value = false
                }
            }
        }
    }

    fun verifyOtpCode(code: String) {
        val challenge = _authState.value.pendingOtp ?: return
        val cleanCode = code.trim()
        if (cleanCode.length != 6 || !cleanCode.all { it.isDigit() }) {
            _authState.value = _authState.value.copy(
                errorMessage = UiText.StringResource(R.string.auth_error_invalid_otp_format),
                infoMessage = null
            )
            return
        }
        activeAuthJob?.cancel()
        activeAuthJob = viewModelScope.launch {
            isAuthTransitionInProgress.value = true
            try {
                activeSignOutJob?.join()
                _authState.value = _authState.value.copy(
                    isVerifyingOtp = true,
                    isLoading = true,
                    errorMessage = null,
                    infoMessage = null
                )
                suspendRunCatching {
                    repository.verifyPhoneOtpAndCompleteAuth(
                        e164Phone = challenge.phoneE164,
                        otpCode = cleanCode,
                        isAutonomous = challenge.isAutonomous,
                        fallbackName = challenge.name.ifBlank { null },
                        fallbackSosPhone = challenge.sosPhone.ifBlank { null }
                    )
                }.onSuccess {
                    savedStateHandle[KEY_EXPLICIT_SIGN_OUT] = false
                    _authState.value = AuthUiState()
                }.onFailure { error ->
                    val errorText = mapAuthFailureToUiText(error, R.string.auth_error_invalid_otp_or_network)
                    _authState.value = _authState.value.copy(
                        isVerifyingOtp = false,
                        isLoading = false,
                        errorMessage = errorText,
                        pendingOtp = if (error is AccountRoleMismatchException) null else challenge
                    )
                }
            } finally {
                if (activeAuthJob === currentCoroutineContext()[Job]) {
                    isAuthTransitionInProgress.value = false
                }
            }
        }
    }

    fun resendOtpCode() {
        val challenge = _authState.value.pendingOtp ?: return
        activeAuthJob?.cancel()
        activeAuthJob = viewModelScope.launch {
            isAuthTransitionInProgress.value = true
            try {
                activeSignOutJob?.join()
                _authState.value = _authState.value.copy(isResendingOtp = true, errorMessage = null, infoMessage = null)
                suspendRunCatching {
                    repository.resendPhoneOtp(challenge.phoneE164)
                }.onSuccess {
                    _authState.value = _authState.value.copy(
                        isResendingOtp = false,
                        infoMessage = UiText.StringResource(R.string.auth_info_otp_resent)
                    )
                }.onFailure { error ->
                    _authState.value = _authState.value.copy(
                        isResendingOtp = false,
                        errorMessage = mapAuthFailureToUiText(error, R.string.auth_error_otp_send_generic)
                    )
                }
            } finally {
                if (activeAuthJob === currentCoroutineContext()[Job]) {
                    isAuthTransitionInProgress.value = false
                }
            }
        }
    }

    fun linkPatientWithCode(code: String) {
        val cleanCode = code.trim()
        if (cleanCode.length != 6 || !cleanCode.all { it.isDigit() }) {
            _authState.value = AuthUiState(
                errorMessage = UiText.StringResource(R.string.auth_error_invalid_pin_format)
            )
            return
        }
        activeAuthJob?.cancel()
        activeAuthJob = viewModelScope.launch {
            isAuthTransitionInProgress.value = true
            try {
                activeSignOutJob?.join()
                _authState.value = AuthUiState(isLoading = true)
                suspendRunCatching {
                    repository.linkDependentPatient(cleanCode)
                }.onSuccess {
                    isAwaitingPostLinkSync.value = true
                    savedStateHandle[KEY_EXPLICIT_SIGN_OUT] = false
                    _authState.value = AuthUiState()
                }.onFailure { error ->
                    _authState.value = AuthUiState(
                        errorMessage = mapAuthFailureToUiText(
                            error = error,
                            fallbackRes = R.string.auth_error_invalid_pin,
                            isLinkingFlow = true
                        )
                    )
                }
            } finally {
                if (activeAuthJob === currentCoroutineContext()[Job]) {
                    isAuthTransitionInProgress.value = false
                }
            }
        }
    }

    suspend fun hasPendingUploads(): Boolean =
        suspendRunCatching { repository.hasPendingUploads() }.getOrDefault(false)

    suspend fun verifyCaregiverPin(code: String): CaregiverUnlockResult {
        val cleanCode = code.trim()
        if (cleanCode.length != 6 || !cleanCode.all { it.isDigit() }) {
            return CaregiverUnlockResult.InvalidCode
        }
        return suspendRunCatching {
            repository.verifyCaregiverPin(cleanCode)
        }.fold(
            onSuccess = { valid ->
                if (valid) CaregiverUnlockResult.Valid else CaregiverUnlockResult.InvalidCode
            },
            onFailure = { error ->
                when {
                    error is CaregiverPinRateLimitedException ||
                        (error is RestException && (
                            error.error == "P0429" ||
                                error.description?.contains("Demasiadas tentativas", ignoreCase = true) == true
                            )) -> CaregiverUnlockResult.RateLimited
                    error is HttpRequestException || error is IOException ->
                        CaregiverUnlockResult.NetworkError
                    else -> CaregiverUnlockResult.InvalidCode
                }
            }
        )
    }

    fun updateAutonomousSosPhone(sosPhone: String) {
        launchSafely {
            repository.updateAutonomousSosPhone(sosPhone)
        }
    }

    fun updateAutonomousFallDetection(fallDetectionEnabled: Boolean) {
        launchSafely {
            repository.updatePatientFallDetection(fallDetectionEnabled)
        }
    }

    fun signOut() {
        savedStateHandle[KEY_EXPLICIT_SIGN_OUT] = true
        isAwaitingPostLinkSync.value = false
        _hasLoadedPatients.value = false
        _hasLoadedMedications.value = false
        _hasLoadedAppointments.value = false
        activeAuthJob?.cancel()
        activeAuthJob = null
        isAuthTransitionInProgress.value = false
        _authState.value = AuthUiState()
        activeSignOutJob = launchSafely {
            repository.signOut()
        }
    }

    fun saveSettings(fallDetectionEnabled: Boolean) {
        launchSafely {
            repository.saveSettings(fallDetectionEnabled)
        }
    }

    fun savePatient(id: String?, name: String, age: Int, address: String, phone: String) {
        launchSafely {
            repository.savePatient(id, name, age, address, phone)
        }
    }

    fun deletePatient(id: String) {
        launchSafely {
            repository.deletePatient(id)
        }
    }

    fun resetPatientPairingCode(patientId: String) {
        launchSafely {
            repository.resetPatientPairingCode(patientId)
        }
    }

    fun saveMedication(
        id: String?,
        patientId: String,
        name: String,
        dosage: String,
        schedules: List<String>,
        currentStock: Int,
        minimumStock: Int,
        isActive: Boolean = true
    ) {
        launchSafely {
            repository.saveMedication(
                id = id,
                patientId = patientId,
                name = name,
                dosage = dosage,
                schedules = schedules,
                currentStock = currentStock,
                minimumStock = minimumStock,
                isActive = isActive
            )
        }
    }

    fun deleteMedication(id: String) {
        launchSafely {
            repository.deleteMedication(id)
        }
    }

    fun markDosesForSlot(scheduledAt: LocalDateTime, medicationsToMark: List<MedicationUi>) {
        launchSafely {
            repository.markDosesForSlot(
                slot = scheduledAt.format(TIME_SLOT_FORMATTER),
                medications = medicationsToMark,
                doseDate = scheduledAt.toLocalDate().toString()
            )
        }
    }

    fun toggleMedicationTaken(medication: MedicationUi, slot: String? = null) {
        launchSafely {
            repository.toggleMedicationTaken(
                medication = medication,
                slot = slot,
                doseDate = currentDateFlow.value
            )
        }
    }

    fun saveAppointment(
        id: String?,
        patientId: String,
        specialty: String,
        date: String,
        time: String,
        location: String,
        notes: String? = null
    ) {
        launchSafely {
            repository.saveAppointment(id, patientId, specialty, date, time, location, notes)
        }
    }

    fun deleteAppointment(id: String) {
        launchSafely {
            repository.deleteAppointment(id)
        }
    }

    fun recordBloodPressure(patientId: String, systolic: Int, diastolic: Int) {
        launchSafely {
            repository.recordBloodPressure(patientId, systolic, diastolic)
        }
    }

    fun deleteBloodPressure(id: String) {
        launchSafely {
            repository.deleteBloodPressure(id)
        }
    }

    fun sendSosAlert(
        patientId: String,
        senderName: String,
        latitude: Double? = null,
        longitude: Double? = null
    ) {
        launchSafely {
            repository.sendSosAlert(patientId, senderName, latitude, longitude)
        }
    }

    fun resolveAlert(alertId: String) {
        launchSafely {
            repository.resolveAlert(alertId)
        }
    }

    private fun launchSafely(block: suspend () -> Unit): Job =
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                vmLogger.w(e) { "ViewModel background action failed" }
            }
        }

    companion object {
        private val vmLogger = Logger.withTag("MoniMedVM")
        private const val KEY_CURRENT_DATE = "current_date"
        private const val KEY_EXPLICIT_SIGN_OUT = "explicit_sign_out"

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = checkNotNull(this[APPLICATION_KEY]) as MoniMedApplication
                MoniMedViewModel(
                    repository = application.repository,
                    savedStateHandle = createSavedStateHandle()
                )
            }
        }
    }
}

sealed interface CaregiverUnlockResult {
    data object Valid : CaregiverUnlockResult
    data object InvalidCode : CaregiverUnlockResult
    data object RateLimited : CaregiverUnlockResult
    data object NetworkError : CaregiverUnlockResult
}

private data class SessionSyncTrigger(
    val signedOut: Boolean,
    val transitioning: Boolean,
    val authenticatedUserId: String?,
    val hasLocalData: Boolean
)

internal fun resolveActiveSessionRole(
    isExplicitSignOut: Boolean,
    sessionStatus: SessionStatus,
    profileType: String?,
    hasPatients: Boolean,
    isAwaitingPostLinkSync: Boolean = false
): ActiveSessionRole {
    if (isExplicitSignOut) return ActiveSessionRole.DISCONNECTED
    val hasLocalData = profileType != null || hasPatients
    if (sessionStatus !is SessionStatus.Authenticated && !hasLocalData) {
        return ActiveSessionRole.DISCONNECTED
    }
    return when {
        profileType == "AUTONOMOUS" -> ActiveSessionRole.AUTONOMOUS_PATIENT
        profileType == "CAREGIVER" -> ActiveSessionRole.CAREGIVER
        hasPatients -> ActiveSessionRole.DEPENDENT_PATIENT
        isAwaitingPostLinkSync && sessionStatus is SessionStatus.Authenticated -> ActiveSessionRole.DEPENDENT_PATIENT
        else -> ActiveSessionRole.DISCONNECTED
    }
}
