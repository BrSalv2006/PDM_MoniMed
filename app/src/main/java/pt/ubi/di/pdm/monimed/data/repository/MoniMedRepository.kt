package pt.ubi.di.pdm.monimed.data.repository

import co.touchlab.kermit.Logger
import io.github.jan.supabase.auth.status.SessionStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import pt.ubi.di.pdm.monimed.data.local.AlertDao
import pt.ubi.di.pdm.monimed.data.local.AlertEntity
import pt.ubi.di.pdm.monimed.data.local.AppointmentDao
import pt.ubi.di.pdm.monimed.data.local.AppointmentEntity
import pt.ubi.di.pdm.monimed.data.local.BloodPressureDao
import pt.ubi.di.pdm.monimed.data.local.BloodPressureEntity
import pt.ubi.di.pdm.monimed.data.local.DoseDao
import pt.ubi.di.pdm.monimed.data.local.DoseEntity
import pt.ubi.di.pdm.monimed.data.local.MedicationDao
import pt.ubi.di.pdm.monimed.data.local.MedicationEntity
import pt.ubi.di.pdm.monimed.data.local.MoniMedDatabase
import pt.ubi.di.pdm.monimed.data.local.PatientDao
import pt.ubi.di.pdm.monimed.data.local.PatientEntity
import pt.ubi.di.pdm.monimed.data.local.UserProfileDao
import pt.ubi.di.pdm.monimed.data.local.UserProfileEntity
import pt.ubi.di.pdm.monimed.data.sync.MoniMedBackend
import pt.ubi.di.pdm.monimed.data.sync.MoniMedSyncManager
import pt.ubi.di.pdm.monimed.ui.state.AlertType
import pt.ubi.di.pdm.monimed.ui.state.AlertUi
import pt.ubi.di.pdm.monimed.ui.state.AppointmentUi
import pt.ubi.di.pdm.monimed.ui.state.BloodPressureStatus
import pt.ubi.di.pdm.monimed.ui.state.BloodPressureUi
import pt.ubi.di.pdm.monimed.ui.state.MedicationUi
import pt.ubi.di.pdm.monimed.ui.state.PatientUi
import pt.ubi.di.pdm.monimed.ui.state.classifyBloodPressure
import java.security.SecureRandom
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.UUID

internal class SessionMissingAfterSignInException : IllegalStateException()

internal class AccountRoleMismatchException(val isAccountAutonomous: Boolean) : IllegalStateException()

internal class CaregiverPinRateLimitedException : IllegalStateException()

/**
 * Localized SOS text fields injected from Android string resources so [MoniMedRepository] remains JVM-testable.
 */
data class SosAlertText(
    val title: String,
    val description: String,
    val timeLabel: String
)

/**
 * Local DAO bundle decoupling [MoniMedRepository] from concrete Room database creation during unit tests.
 */
data class MoniMedLocalStore(
    val userProfile: UserProfileDao,
    val patient: PatientDao,
    val medication: MedicationDao,
    val dose: DoseDao,
    val appointment: AppointmentDao,
    val bloodPressure: BloodPressureDao,
    val alert: AlertDao
) {
    constructor(db: MoniMedDatabase) : this(
        userProfile = db.userProfileDao(),
        patient = db.patientDao(),
        medication = db.medicationDao(),
        dose = db.doseDao(),
        appointment = db.appointmentDao(),
        bloodPressure = db.bloodPressureDao(),
        alert = db.alertDao()
    )

    suspend fun clearAll() {
        dose.deleteAll()
        medication.deleteAll()
        appointment.deleteAll()
        bloodPressure.deleteAll()
        alert.deleteAll()
        patient.deleteAll()
        userProfile.deleteAll()
    }
}

/**
 * Structured-concurrency safe replacement for `kotlin.runCatching`: always rethrows [CancellationException].
 */
suspend inline fun <T> suspendRunCatching(crossinline block: suspend () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

/**
 * Repository contract observed and mutated by [pt.ubi.di.pdm.monimed.ui.viewmodel.MoniMedViewModel].
 */
interface MoniMedRepositoryContract {
    val sessionStatus: Flow<SessionStatus>
    fun observeCurrentProfile(): Flow<UserProfileEntity?>
    fun observePatients(): Flow<List<PatientUi>>
    fun observeMedications(): Flow<List<MedicationEntity>>
    fun observeDosesByDate(doseDate: String): Flow<List<DoseEntity>>
    fun observeDosesByDates(dates: List<String>): Flow<List<DoseEntity>>
    fun observeAppointments(): Flow<List<AppointmentUi>>
    fun observeBloodPressureRecords(): Flow<List<BloodPressureUi>>
    fun observeAlerts(): Flow<List<AlertUi>>
    suspend fun ensureDatabaseReady()
    suspend fun hasPendingUploads(): Boolean
    suspend fun startSyncIfConfigured(forceReconnect: Boolean = false)
    suspend fun requestLoginOtp(e164Phone: String)
    suspend fun requestRegistrationOtp(
        name: String,
        e164Phone: String,
        sosPhone: String?,
        isAutonomous: Boolean
    )
    suspend fun resendPhoneOtp(e164Phone: String)
    suspend fun verifyPhoneOtpAndCompleteAuth(
        e164Phone: String,
        otpCode: String,
        isAutonomous: Boolean,
        fallbackName: String? = null,
        fallbackSosPhone: String? = null
    )
    suspend fun linkDependentPatient(code: String): String
    suspend fun verifyCaregiverPin(code: String): Boolean
    suspend fun syncFcmTokenIfCaregiver(explicitToken: String? = null)
    suspend fun signOut()
    suspend fun saveSettings(fallDetectionEnabled: Boolean)
    suspend fun updateAutonomousSosPhone(sosPhone: String)
    suspend fun updatePatientFallDetection(fallDetectionEnabled: Boolean)
    suspend fun savePatient(id: String?, name: String, age: Int, address: String, phone: String)
    suspend fun resetPatientPairingCode(patientId: String)
    suspend fun deletePatient(id: String)
    suspend fun saveMedication(
        id: String?,
        patientId: String,
        name: String,
        dosage: String,
        schedules: List<String>,
        currentStock: Int,
        minimumStock: Int,
        isActive: Boolean = true
    )
    suspend fun deleteMedication(id: String)
    suspend fun markDosesForSlot(
        slot: String,
        medications: List<MedicationUi>,
        doseDate: String = LocalDate.now().toString()
    )
    suspend fun toggleMedicationTaken(
        medication: MedicationUi,
        slot: String? = null,
        doseDate: String = LocalDate.now().toString()
    )
    suspend fun saveAppointment(
        id: String?,
        patientId: String,
        specialty: String,
        date: String,
        time: String,
        location: String,
        notes: String? = null
    )
    suspend fun deleteAppointment(id: String)
    suspend fun recordBloodPressure(patientId: String, systolic: Int, diastolic: Int)
    suspend fun deleteBloodPressure(id: String)
    suspend fun sendSosAlert(
        patientId: String,
        senderName: String,
        latitude: Double? = null,
        longitude: Double? = null
    )
    suspend fun sendMissedDoseAlert(
        alertId: String,
        patientId: String,
        title: String,
        description: String,
        timeLabel: String
    )
    suspend fun flushPendingAlertsAndSync(): Boolean
    suspend fun resolveAlert(alertId: String)
}

class MoniMedRepository(
    private val localStore: MoniMedLocalStore,
    private val backend: MoniMedBackend,
    private val formatSosAlert: (senderName: String, timeNow: String) -> SosAlertText = { senderName, timeNow ->
        SosAlertText(
            title = "SOS",
            description = senderName,
            timeLabel = timeNow
        )
    },
    private val formatBpCrisisAlert: (patientName: String, systolic: Int, diastolic: Int, timeNow: String) -> SosAlertText =
        { patientName, systolic, diastolic, timeNow ->
            SosAlertText(
                title = "Crise hipertensiva ($systolic/$diastolic mmHg)",
                description = "$patientName registou $systolic/$diastolic mmHg",
                timeLabel = timeNow
            )
        }
) : MoniMedRepositoryContract {

    constructor(
        syncManager: MoniMedSyncManager,
        formatSosAlert: (senderName: String, timeNow: String) -> SosAlertText,
        formatBpCrisisAlert: (patientName: String, systolic: Int, diastolic: Int, timeNow: String) -> SosAlertText =
            { patientName, systolic, diastolic, timeNow ->
                SosAlertText(
                    title = "Crise hipertensiva ($systolic/$diastolic mmHg)",
                    description = "$patientName registou $systolic/$diastolic mmHg",
                    timeLabel = timeNow
                )
            }
    ) : this(
        localStore = MoniMedLocalStore(syncManager.roomDb),
        backend = syncManager,
        formatSosAlert = formatSosAlert,
        formatBpCrisisAlert = formatBpCrisisAlert
    )

    override val sessionStatus: Flow<SessionStatus> = backend.sessionStatus

    override fun observeCurrentProfile(): Flow<UserProfileEntity?> =
        localStore.userProfile.observeCurrentProfile()

    override fun observePatients(): Flow<List<PatientUi>> =
        localStore.patient.observeAll().map { list -> list.map { it.toUi() } }

    override fun observeMedications(): Flow<List<MedicationEntity>> =
        localStore.medication.observeAll()

    override fun observeDosesByDate(doseDate: String): Flow<List<DoseEntity>> =
        localStore.dose.observeByDate(doseDate)

    override fun observeDosesByDates(dates: List<String>): Flow<List<DoseEntity>> =
        localStore.dose.observeByDates(dates)

    override fun observeAppointments(): Flow<List<AppointmentUi>> =
        localStore.appointment.observeAll().map { rows ->
            val now = LocalDateTime.now()
            rows.sortedWith(compareBy({ parseDateSortKey(it.date) }, { parseAppointmentTime(it.time) }))
                .map { it.toUi(now) }
        }

    override fun observeBloodPressureRecords(): Flow<List<BloodPressureUi>> =
        localStore.bloodPressure.observeAll().map { list -> list.map { it.toUi() } }

    override fun observeAlerts(): Flow<List<AlertUi>> =
        localStore.alert.observeAll().map { list -> list.map { it.toUi() } }

    override suspend fun ensureDatabaseReady() {
        backend.ensureDatabaseReady()
    }

    override suspend fun hasPendingUploads(): Boolean =
        backend.hasPendingUploads()

    override suspend fun startSyncIfConfigured(forceReconnect: Boolean) {
        if (backend.isConfigured) {
            try {
                backend.startSync(forceReconnect = forceReconnect)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                repoLogger.w(e) { "Failed to start PowerSync synchronization" }
            }
        }
    }

    override suspend fun requestLoginOtp(e164Phone: String) {
        backend.requestPhoneOtp(
            e164Phone = e164Phone,
            createUser = false
        )
    }

    override suspend fun requestRegistrationOtp(
        name: String,
        e164Phone: String,
        sosPhone: String?,
        isAutonomous: Boolean
    ) {
        val cleanedSos = sosPhone?.trim().orEmpty()
        val metadata = buildJsonObject {
            put("name", name)
            put("phone", e164Phone)
            put("sos_phone", cleanedSos)
            put("profile_type", if (isAutonomous) "AUTONOMOUS" else "CAREGIVER")
        }
        backend.requestPhoneOtp(
            e164Phone = e164Phone,
            createUser = true,
            userMetadata = metadata
        )
    }

    override suspend fun resendPhoneOtp(e164Phone: String) {
        backend.resendPhoneOtp(e164Phone)
    }

    override suspend fun verifyPhoneOtpAndCompleteAuth(
        e164Phone: String,
        otpCode: String,
        isAutonomous: Boolean,
        fallbackName: String?,
        fallbackSosPhone: String?
    ) {
        backend.verifyPhoneOtp(e164Phone, otpCode)
        val user = backend.currentUserOrNull()
            ?: throw SessionMissingAfterSignInException()

        val remoteProfile = backend.fetchRemoteProfile(user.id)

        backend.ensureDatabaseReady()
        val existingProfile = localStore.userProfile.observeCurrentProfile().first()
        val hasLeftoverPatients = localStore.patient.observeAll().first().isNotEmpty()
        if ((existingProfile != null && existingProfile.id != user.id) ||
            (existingProfile == null && hasLeftoverPatients)
        ) {
            backend.clearLocalDatabase()
            localStore.clearAll()
        }
        if (remoteProfile != null) {
            val isAccountAutonomous = remoteProfile.profileType == "AUTONOMOUS"
            if (isAccountAutonomous != isAutonomous) {
                backend.signOut()
                throw AccountRoleMismatchException(isAccountAutonomous = isAccountAutonomous)
            }
            localStore.userProfile.upsert(remoteProfile)
            if (isAutonomous && !backend.hasRemotePatient(user.id)) {
                ensureSelfPatient(user.id, remoteProfile.name, remoteProfile.phone, remoteProfile.fallDetectionEnabled)
            }
        } else {
            val resolvedName = user.metadataName
                ?.takeIf { it.isNotBlank() }
                ?: fallbackName?.takeIf { it.isNotBlank() }
                ?: e164Phone
            val resolvedPhone = user.metadataPhone
                ?.takeIf { it.isNotBlank() }
                ?: e164Phone
            val resolvedSos = user.metadataSosPhone
                ?.takeIf { it.isNotBlank() }
                ?: fallbackSosPhone?.takeIf { it.isNotBlank() }
            createInitialProfile(
                userId = user.id,
                name = resolvedName,
                phone = resolvedPhone,
                sosPhone = resolvedSos,
                isAutonomous = isAutonomous
            )
        }
        startSyncIfConfigured(forceReconnect = true)
    }

    override suspend fun linkDependentPatient(code: String): String {
        val hasLocalProfile = localStore.userProfile.observeCurrentProfile().first() != null
        val hasLocalPatients = localStore.patient.observeAll().first().isNotEmpty()
        if (hasLocalProfile || hasLocalPatients) {
            backend.clearLocalDatabase()
            localStore.clearAll()
        }
        return backend.linkPatientWithCode(code)
    }

    override suspend fun verifyCaregiverPin(code: String): Boolean {
        val cleanCode = code.trim()
        if (cleanCode.length != 6 || !cleanCode.all { it.isDigit() }) {
            return false
        }
        return backend.verifyCaregiverCode(cleanCode)
    }

    override suspend fun syncFcmTokenIfCaregiver(explicitToken: String?) {
        val user = backend.currentUserOrNull() ?: return
        if (user.isAnonymous) return
        val token = explicitToken ?: backend.fetchFcmTokenOrNull() ?: return
        if (token.isBlank()) return

        val profile = localStore.userProfile.observeCurrentProfile().first()
        if (profile != null) {
            if (profile.id != user.id || profile.profileType != "CAREGIVER") return
            if (profile.fcmToken != token) {
                localStore.userProfile.upsert(profile.copy(fcmToken = token))
            }
        } else {
            backend.updateRemoteFcmToken(user.id, token)
        }
    }

    override suspend fun signOut() {
        val currentUser = backend.currentUserOrNull()
        if (currentUser != null && !currentUser.isAnonymous) {
            withTimeoutOrNull(REMOTE_LOGOUT_CLEANUP_TIMEOUT_MS) {
                backend.clearRemoteFcmToken(currentUser.id)
            }
        }
        try {
            backend.signOut()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
        localStore.clearAll()
    }

    override suspend fun saveSettings(fallDetectionEnabled: Boolean) {
        val profile = localStore.userProfile.observeCurrentProfile().first() ?: return
        if (profile.fallDetectionEnabled != fallDetectionEnabled) {
            localStore.userProfile.upsert(profile.copy(fallDetectionEnabled = fallDetectionEnabled))
        }
        val currentPatients = localStore.patient.observeAll().first()
        for (patient in currentPatients) {
            if (patient.caregiverId == profile.id && patient.fallDetectionEnabled != fallDetectionEnabled) {
                localStore.patient.upsert(patient.copy(fallDetectionEnabled = fallDetectionEnabled))
            }
        }
    }

    override suspend fun updateAutonomousSosPhone(sosPhone: String) {
        val normalized = sosPhone.trim().ifBlank { null }
        val profile = localStore.userProfile.observeCurrentProfile().first() ?: return
        if (profile.profileType != "AUTONOMOUS") return
        if (profile.sosPhone != normalized) {
            localStore.userProfile.upsert(profile.copy(sosPhone = normalized))
        }
    }

    override suspend fun updatePatientFallDetection(fallDetectionEnabled: Boolean) {
        val profile = localStore.userProfile.observeCurrentProfile().first() ?: return
        if (profile.profileType != "AUTONOMOUS") return
        if (profile.fallDetectionEnabled != fallDetectionEnabled) {
            localStore.userProfile.upsert(profile.copy(fallDetectionEnabled = fallDetectionEnabled))
        }
        val currentPatients = localStore.patient.observeAll().first()
        for (patient in currentPatients) {
            if (patient.fallDetectionEnabled != fallDetectionEnabled) {
                localStore.patient.upsert(patient.copy(fallDetectionEnabled = fallDetectionEnabled))
            }
        }
    }

    override suspend fun savePatient(id: String?, name: String, age: Int, address: String, phone: String) {
        val existing = id?.let { localStore.patient.getById(it) }
        if (existing != null) {
            localStore.patient.upsert(
                existing.copy(name = name, age = age, address = address, phone = phone)
            )
            return
        }
        val profile = localStore.userProfile.observeCurrentProfile().first()
        val caregiverId = backend.currentUserOrNull()?.id
            ?: profile?.id
            ?: return
        localStore.patient.upsert(
            PatientEntity(
                id = UUID.randomUUID().toString(),
                caregiverId = caregiverId,
                patientCode = generateSixDigitCode(),
                name = name,
                age = age,
                address = address,
                phone = phone,
                fallDetectionEnabled = profile?.fallDetectionEnabled ?: true,
                createdAt = Instant.now().toString()
            )
        )
    }

    override suspend fun resetPatientPairingCode(patientId: String) {
        val existing = localStore.patient.getById(patientId) ?: return
        localStore.patient.upsert(
            existing.copy(
                patientAuthId = null,
                patientCode = generateSixDigitCode()
            )
        )
    }

    override suspend fun deletePatient(id: String) {
        localStore.patient.deleteById(id)
    }

    override suspend fun saveMedication(
        id: String?,
        patientId: String,
        name: String,
        dosage: String,
        schedules: List<String>,
        currentStock: Int,
        minimumStock: Int,
        isActive: Boolean
    ) {
        val existing = id?.let { localStore.medication.getById(it) }
        if (existing != null) {
            localStore.medication.upsert(
                existing.copy(
                    name = name,
                    dosage = dosage,
                    schedules = schedules,
                    currentStock = currentStock,
                    minimumStock = minimumStock,
                    isActive = isActive
                )
            )
            return
        }
        if (patientId.isBlank()) return
        localStore.medication.upsert(
            MedicationEntity(
                id = UUID.randomUUID().toString(),
                patientId = patientId,
                name = name,
                dosage = dosage,
                schedules = schedules,
                currentStock = currentStock,
                minimumStock = minimumStock,
                isActive = isActive
            )
        )
    }

    override suspend fun deleteMedication(id: String) {
        localStore.medication.deleteById(id)
    }

    override suspend fun markDosesForSlot(
        slot: String,
        medications: List<MedicationUi>,
        doseDate: String
    ) {
        val nowIso = Instant.now().toString()
        val localMedsById = localStore.medication.observeAll().first().associateBy { it.id }
        val dosesToUpsert = buildList {
            for (medUi in medications) {
                val medEntity = localMedsById[medUi.id] ?: continue
                val doseId = DoseEntity.deterministicId(medEntity.id, doseDate, slot)
                val existingDose = localStore.dose.getById(doseId)
                add(
                    DoseEntity(
                        id = doseId,
                        patientId = medEntity.patientId,
                        medicationId = medEntity.id,
                        doseDate = doseDate,
                        scheduledTime = slot,
                        taken = true,
                        takenAt = nowIso,
                        createdAt = existingDose?.createdAt?.takeIf { it.isNotBlank() } ?: nowIso
                    )
                )
            }
        }
        if (dosesToUpsert.isNotEmpty()) {
            localStore.dose.upsertAll(dosesToUpsert)
        }
    }

    override suspend fun toggleMedicationTaken(
        medication: MedicationUi,
        slot: String?,
        doseDate: String
    ) {
        val nowIso = Instant.now().toString()
        val medEntity = localStore.medication.getById(medication.id) ?: return
        val slots = medEntity.schedules.ifEmpty { listOf(DEFAULT_DOSE_SLOT) }
        val targetSlot = when {
            slot != null -> slot
            !medication.takenToday -> slots.firstOrNull { it !in medication.takenSlotsToday } ?: slots.first()
            else -> slots.lastOrNull { it in medication.takenSlotsToday } ?: slots.last()
        }
        val doseId = DoseEntity.deterministicId(medEntity.id, doseDate, targetSlot)
        val existingDose = localStore.dose.getById(doseId)
        val newState = !(existingDose?.taken ?: (targetSlot in medication.takenSlotsToday))

        localStore.dose.upsert(
            DoseEntity(
                id = doseId,
                patientId = medEntity.patientId,
                medicationId = medEntity.id,
                doseDate = doseDate,
                scheduledTime = targetSlot,
                taken = newState,
                takenAt = if (newState) nowIso else null,
                createdAt = existingDose?.createdAt?.takeIf { it.isNotBlank() } ?: nowIso
            )
        )
    }

    override suspend fun saveAppointment(
        id: String?,
        patientId: String,
        specialty: String,
        date: String,
        time: String,
        location: String,
        notes: String?
    ) {
        val shortDate = extractShortDate(date)
        val normalizedNotes = notes?.trim()?.ifBlank { null }
        val existing = id?.let { localStore.appointment.getById(it) }
        if (existing != null) {
            localStore.appointment.upsert(
                existing.copy(
                    specialty = specialty,
                    date = date,
                    shortDate = shortDate,
                    time = time,
                    location = location,
                    notes = normalizedNotes
                )
            )
            return
        }
        if (patientId.isBlank()) return
        localStore.appointment.upsert(
            AppointmentEntity(
                id = UUID.randomUUID().toString(),
                patientId = patientId,
                specialty = specialty,
                date = date,
                shortDate = shortDate,
                time = time,
                location = location,
                notes = normalizedNotes
            )
        )
    }

    override suspend fun deleteAppointment(id: String) {
        localStore.appointment.deleteById(id)
    }

    override suspend fun recordBloodPressure(patientId: String, systolic: Int, diastolic: Int) {
        if (patientId.isBlank()) return
        val label = LocalDateTime.now().format(BP_DATE_FORMATTER)
        localStore.bloodPressure.upsert(
            BloodPressureEntity(
                id = UUID.randomUUID().toString(),
                patientId = patientId,
                recordedLabel = label,
                systolic = systolic,
                diastolic = diastolic,
                recordedAt = Instant.now().toString()
            )
        )
        if (classifyBloodPressure(systolic, diastolic) == BloodPressureStatus.GRADE_3_CRISIS) {
            val isDependentRecorder = localStore.userProfile.observeCurrentProfile().first() == null
            if (isDependentRecorder) {
                val patientName = localStore.patient.getById(patientId)?.name?.ifBlank { null } ?: "Utente"
                val timeNow = LocalDateTime.now().format(SOS_TIME_FORMATTER)
                val formatted = formatBpCrisisAlert(patientName, systolic, diastolic, timeNow)
                val alert = AlertEntity(
                    id = UUID.randomUUID().toString(),
                    patientId = patientId,
                    type = AlertType.BP_CRISIS.name,
                    title = formatted.title,
                    description = formatted.description,
                    timeLabel = formatted.timeLabel,
                    resolved = false,
                    createdAt = Instant.now().toString()
                )
                localStore.alert.upsert(alert)
                dispatchAlertWithBackgroundFallback(alert)
            }
        }
    }

    override suspend fun deleteBloodPressure(id: String) {
        if (id.isBlank()) return
        localStore.bloodPressure.deleteById(id)
    }

    override suspend fun sendSosAlert(
        patientId: String,
        senderName: String,
        latitude: Double?,
        longitude: Double?
    ) {
        if (patientId.isBlank()) return
        val fallbackCoords = if (latitude == null || longitude == null) {
            backend.resolveCurrentCoordinatesOrNull()
        } else {
            null
        }
        val timeNow = LocalDateTime.now().format(SOS_TIME_FORMATTER)
        val formatted = formatSosAlert(senderName, timeNow)
        val alert = AlertEntity(
            id = UUID.randomUUID().toString(),
            patientId = patientId,
            type = AlertType.SOS.name,
            title = formatted.title,
            description = formatted.description,
            timeLabel = formatted.timeLabel,
            latitude = latitude ?: fallbackCoords?.latitude,
            longitude = longitude ?: fallbackCoords?.longitude,
            resolved = false,
            createdAt = Instant.now().toString()
        )
        localStore.alert.upsert(alert)
        dispatchAlertWithBackgroundFallback(alert)
    }

    override suspend fun sendMissedDoseAlert(
        alertId: String,
        patientId: String,
        title: String,
        description: String,
        timeLabel: String
    ) {
        if (patientId.isBlank() || alertId.isBlank()) return
        val alert = AlertEntity(
            id = alertId,
            patientId = patientId,
            type = AlertType.MISSED_DOSE.name,
            title = title,
            description = description,
            timeLabel = timeLabel,
            resolved = false,
            createdAt = Instant.now().toString()
        )
        localStore.alert.upsert(alert)
        dispatchAlertWithBackgroundFallback(alert)
    }

    override suspend fun flushPendingAlertsAndSync(): Boolean {
        startSyncIfConfigured(forceReconnect = true)
        val urgentAlerts = localStore.alert.getUnresolved().filter { alert ->
            alert.type == AlertType.SOS.name ||
                alert.type == AlertType.BP_CRISIS.name ||
                alert.type == AlertType.MISSED_DOSE.name
        }
        var allDispatched = true
        for (alert in urgentAlerts) {
            if (!backend.dispatchAlertImmediate(alert)) {
                allDispatched = false
            }
        }
        return allDispatched && !backend.hasPendingUploads()
    }

    private suspend fun dispatchAlertWithBackgroundFallback(alert: AlertEntity) {
        val delivered = backend.dispatchAlertImmediate(alert)
        if (!delivered || backend.hasPendingUploads()) {
            backend.enqueueBackgroundAlertFlush()
        }
    }

    override suspend fun resolveAlert(alertId: String) {
        if (alertId.isBlank()) return
        localStore.alert.markResolved(alertId)
    }

    fun close() {
        backend.close()
    }

    private suspend fun createInitialProfile(
        userId: String,
        name: String,
        phone: String,
        sosPhone: String?,
        isAutonomous: Boolean
    ) {
        val existing = localStore.userProfile.observeCurrentProfile().first()
        if (existing == null) {
            localStore.userProfile.upsert(
                UserProfileEntity(
                    id = userId,
                    profileType = if (isAutonomous) "AUTONOMOUS" else "CAREGIVER",
                    name = name,
                    phone = phone,
                    sosPhone = sosPhone?.ifBlank { null },
                    caregiverCode = if (isAutonomous) null else generateSixDigitCode(),
                    fallDetectionEnabled = true,
                    createdAt = Instant.now().toString()
                )
            )
        }
        if (isAutonomous) {
            ensureSelfPatient(userId, name, phone, fallDetectionEnabled = true)
        }
    }

    private suspend fun ensureSelfPatient(
        userId: String,
        name: String,
        phone: String,
        fallDetectionEnabled: Boolean = true
    ) {
        if (localStore.patient.observeAll().first().isEmpty()) {
            localStore.patient.upsert(
                PatientEntity(
                    id = UUID.randomUUID().toString(),
                    caregiverId = userId,
                    name = name,
                    phone = phone,
                    fallDetectionEnabled = fallDetectionEnabled,
                    createdAt = Instant.now().toString()
                )
            )
        }
    }

    private fun generateSixDigitCode(): String =
        (100_000 + SECURE_RANDOM.nextInt(900_000)).toString()

    private companion object {
        val repoLogger = Logger.withTag("MoniMedRepo")
        val SECURE_RANDOM = SecureRandom()
        val BP_DATE_FORMATTER: DateTimeFormatter =
            DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm", PT_LOCALE)
        val SOS_TIME_FORMATTER: DateTimeFormatter =
            DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)
        const val DEFAULT_DOSE_SLOT = "08:00"
        const val REMOTE_LOGOUT_CLEANUP_TIMEOUT_MS = 1_500L
    }
}

internal fun PatientEntity.toUi(): PatientUi = PatientUi(
    id = id,
    caregiverId = caregiverId,
    name = name,
    age = age,
    address = address,
    phone = phone,
    patientCode = patientCode,
    fallDetectionEnabled = fallDetectionEnabled
)

internal fun MedicationEntity.toUi(dosesToday: List<DoseEntity> = emptyList()): MedicationUi {
    val takenSlots = dosesToday
        .asSequence()
        .filter { it.medicationId == id && it.taken }
        .map { it.scheduledTime }
        .toSet()
    val taken = if (schedules.isEmpty()) {
        takenSlots.isNotEmpty()
    } else {
        schedules.all { it in takenSlots }
    }
    return MedicationUi(
        id = id,
        patientId = patientId,
        name = name,
        dosage = dosage,
        schedules = schedules,
        currentStock = currentStock,
        minimumStock = minimumStock,
        isActive = isActive,
        takenToday = taken,
        takenSlotsToday = takenSlots
    )
}

internal fun AppointmentEntity.toUi(now: LocalDateTime = LocalDateTime.now()): AppointmentUi {
    val parsedDate = parseAppointmentDate(date)
    val parsedTime = parseAppointmentTime(time)
    val isUpcoming = parsedDate != null && parsedTime != null &&
        parsedDate.atTime(parsedTime) >= now.truncatedTo(ChronoUnit.MINUTES)
    return AppointmentUi(
        id = id,
        patientId = patientId,
        specialty = specialty,
        date = date,
        shortDate = shortDate,
        time = time,
        location = location,
        notes = notes,
        isUpcoming = isUpcoming
    )
}

internal fun BloodPressureEntity.toUi(): BloodPressureUi = BloodPressureUi(
    id = id,
    patientId = patientId,
    recordedLabel = recordedLabel,
    systolic = systolic,
    diastolic = diastolic
)

internal fun AlertEntity.toUi(): AlertUi = AlertUi(
    id = id,
    patientId = patientId,
    type = AlertType.entries.firstOrNull { it.name == type } ?: AlertType.SOS,
    title = title,
    description = description,
    timeLabel = timeLabel,
    latitude = latitude,
    longitude = longitude,
    resolved = resolved
)
