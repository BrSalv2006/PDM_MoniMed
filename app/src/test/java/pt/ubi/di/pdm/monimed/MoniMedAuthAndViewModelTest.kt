package pt.ubi.di.pdm.monimed

import android.Manifest
import androidx.lifecycle.SavedStateHandle
import io.github.jan.supabase.auth.exception.AuthErrorCode
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.auth.user.UserInfo
import io.github.jan.supabase.auth.user.UserSession
import io.github.jan.supabase.postgrest.exception.PostgrestRestException
import io.ktor.client.HttpClient
import io.ktor.client.call.HttpClientCall
import io.ktor.client.engine.HttpClientEngineBase
import io.ktor.client.engine.HttpClientEngineConfig
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.client.statement.HttpResponse
import io.ktor.client.utils.EmptyContent
import io.ktor.http.Headers
import io.ktor.http.HttpMethod
import io.ktor.http.HttpProtocolVersion
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import io.ktor.util.Attributes
import io.ktor.util.date.GMTDate
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.InternalAPI
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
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
import pt.ubi.di.pdm.monimed.data.local.PatientDao
import pt.ubi.di.pdm.monimed.data.local.PatientEntity
import pt.ubi.di.pdm.monimed.data.local.UserProfileDao
import pt.ubi.di.pdm.monimed.data.local.UserProfileEntity
import pt.ubi.di.pdm.monimed.data.repository.AccountRoleMismatchException
import pt.ubi.di.pdm.monimed.data.repository.CaregiverPinRateLimitedException
import pt.ubi.di.pdm.monimed.data.repository.MoniMedLocalStore
import pt.ubi.di.pdm.monimed.data.repository.MoniMedRepository
import pt.ubi.di.pdm.monimed.data.repository.extractShortDate
import pt.ubi.di.pdm.monimed.data.repository.toUi
import pt.ubi.di.pdm.monimed.data.sync.AuthenticatedUserSummary
import pt.ubi.di.pdm.monimed.data.sync.MoniMedBackend
import pt.ubi.di.pdm.monimed.data.sync.formatPhoneForDisplay
import pt.ubi.di.pdm.monimed.data.sync.isFatalPostgresError
import pt.ubi.di.pdm.monimed.data.sync.needsSessionRefreshForEpoch
import pt.ubi.di.pdm.monimed.data.sync.normalizePortuguesePhone
import pt.ubi.di.pdm.monimed.data.sync.shouldDiscardCrudException
import pt.ubi.di.pdm.monimed.notifications.GeoCoordinates
import pt.ubi.di.pdm.monimed.notifications.ReminderAccount
import pt.ubi.di.pdm.monimed.notifications.defaultLocalRemindersEnabled
import pt.ubi.di.pdm.monimed.notifications.shouldAcceptMissedDoseAlert
import pt.ubi.di.pdm.monimed.ui.components.requiredRuntimePermissions
import pt.ubi.di.pdm.monimed.ui.state.ActiveSessionRole
import pt.ubi.di.pdm.monimed.ui.state.AlertType
import pt.ubi.di.pdm.monimed.ui.state.PatientUi
import pt.ubi.di.pdm.monimed.ui.state.UiText
import pt.ubi.di.pdm.monimed.ui.viewmodel.CaregiverUnlockResult
import pt.ubi.di.pdm.monimed.ui.viewmodel.MoniMedViewModel
import pt.ubi.di.pdm.monimed.ui.viewmodel.mapAuthErrorSlug
import pt.ubi.di.pdm.monimed.ui.viewmodel.mapAuthFailureToUiText
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class MoniMedAuthAndViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `normalizePortuguesePhone defaults 9-digit PT numbers to +351 and validates E164`() {
        assertEquals("+351912345678", normalizePortuguesePhone("912 345 678"))
        assertEquals("+351275123456", normalizePortuguesePhone("275-123-456"))
        assertEquals("+351912345678", normalizePortuguesePhone("00351 912 345 678"))
        assertEquals("+34612345678", normalizePortuguesePhone("+34 612 345 678"))
        assertNull(normalizePortuguesePhone("123"))
        assertNull(normalizePortuguesePhone(""))
        assertNull(normalizePortuguesePhone("abc912345"))
        assertEquals("+351 912 345 678", formatPhoneForDisplay("+351912345678"))
    }

    @Test
    fun `extractShortDate formats Portuguese short month labels cleanly`() {
        val nov = extractShortDate("24/11/2026")
        assertTrue(nov.startsWith("24 "))
        assertTrue(nov.contains("Nov", ignoreCase = true))

        val feb = extractShortDate("05-02-2026")
        assertTrue(feb.startsWith("05 "))
        assertTrue(feb.contains("Fev", ignoreCase = true))
    }

    @Test
    fun `repository markDosesForSlot and toggleMedicationTaken update doses accurately`() = runTest(testDispatcher) {
        val fakeDb = FakeLocalDatabase()
        val fakeBackend = FakeMoniMedBackend(fakeDb)
        val repo = MoniMedRepository(fakeDb.store, fakeBackend)

        val med = MedicationEntity(
            id = "med-1",
            patientId = "pat-1",
            name = "Metformina",
            dosage = "850 mg",
            schedules = listOf("08:00", "20:00"),
            currentStock = 10,
            minimumStock = 2
        )
        fakeDb.medications.upsert(med)

        val today = "2026-12-06"
        repo.markDosesForSlot("08:00", listOf(med.toUi()), doseDate = today)

        val afterMorning = repo.observeDosesByDate(today).first()
        assertEquals(1, afterMorning.size)
        assertEquals("08:00", afterMorning.first().scheduledTime)
        assertTrue(afterMorning.first().taken)
        assertFalse(med.toUi(afterMorning).takenToday)

        val fallbackMed = MedicationEntity(
            id = "med-2",
            patientId = "pat-1",
            name = "Vitamina D",
            dosage = "1000 UI",
            schedules = emptyList(),
            currentStock = 5,
            minimumStock = 1
        )
        fakeDb.medications.upsert(fallbackMed)

        repo.toggleMedicationTaken(fallbackMed.toUi(), doseDate = today)
        val takenFallback = repo.observeDosesByDate(today).first().first { it.medicationId == "med-2" }
        assertEquals("08:00", takenFallback.scheduledTime)
        assertTrue(takenFallback.taken)

        repo.toggleMedicationTaken(fallbackMed.toUi(listOf(takenFallback)), doseDate = today)
        val undoneFallback = repo.observeDosesByDate(today).first().first { it.medicationId == "med-2" }
        assertFalse(undoneFallback.taken)
        assertNull(undoneFallback.takenAt)
    }

    @Test
    fun `markDosesForSlot batches multiple meds and rapid toggle uses live database state`() = runTest(testDispatcher) {
        val fakeDb = FakeLocalDatabase()
        val fakeBackend = FakeMoniMedBackend(fakeDb)
        val repo = MoniMedRepository(fakeDb.store, fakeBackend)

        val med1 = MedicationEntity(
            id = "med-a",
            patientId = "pat-1",
            name = "Metformina",
            dosage = "850 mg",
            schedules = listOf("08:00")
        )
        val med2 = MedicationEntity(
            id = "med-b",
            patientId = "pat-1",
            name = "Atorvastatina",
            dosage = "20 mg",
            schedules = listOf("08:00")
        )
        fakeDb.medications.upsert(med1)
        fakeDb.medications.upsert(med2)

        val today = "2026-12-11"
        repo.markDosesForSlot("08:00", listOf(med1.toUi(), med2.toUi()), doseDate = today)
        assertEquals(1, fakeDb.doseUpsertAllCalls)
        val storedAfterBatch = repo.observeDosesByDate(today).first()
        assertEquals(2, storedAfterBatch.size)
        assertTrue(storedAfterBatch.all { it.taken && it.scheduledTime == "08:00" })

        val originalCreatedAt = storedAfterBatch.first { it.medicationId == "med-a" }.createdAt
        repo.toggleMedicationTaken(med1.toUi(), slot = "08:00", doseDate = today)
        val afterStaleToggle = repo.observeDosesByDate(today).first().first { it.medicationId == "med-a" }
        assertFalse(afterStaleToggle.taken)
        assertEquals(originalCreatedAt, afterStaleToggle.createdAt)
    }

    @Test
    fun `saveAppointment preserves patientId and clears notes when blank`() = runTest(testDispatcher) {
        val fakeDb = FakeLocalDatabase()
        val fakeBackend = FakeMoniMedBackend(fakeDb)
        val repo = MoniMedRepository(fakeDb.store, fakeBackend)

        repo.saveAppointment(
            id = null,
            patientId = "patient-a",
            specialty = "Cardiology",
            date = "10/12/2026",
            time = "10:00",
            location = "Hospital",
            notes = "Checkup"
        )

        val initialAppointments = fakeDb.appointments.observeAll().first()
        val appointmentId = initialAppointments.single().id
        assertEquals("patient-a", initialAppointments.single().patientId)
        assertEquals("Checkup", initialAppointments.single().notes)

        repo.saveAppointment(
            id = appointmentId,
            patientId = "patient-b",
            specialty = "Cardiology",
            date = "10/12/2026",
            time = "10:00",
            location = "Hospital",
            notes = "   "
        )

        val updatedAppointments = fakeDb.appointments.observeAll().first()
        val updatedAppointment = updatedAppointments.single()
        assertEquals(appointmentId, updatedAppointment.id)
        assertEquals("patient-a", updatedAppointment.patientId)
        assertNull(updatedAppointment.notes)
    }

    @Test
    fun `saveMedication preserves original patientId on edit`() = runTest(testDispatcher) {
        val fakeDb = FakeLocalDatabase()
        val repo = MoniMedRepository(fakeDb.store, FakeMoniMedBackend(fakeDb))

        repo.saveMedication(
            id = null,
            patientId = "patient-a",
            name = "Paracetamol",
            dosage = "1 comp.",
            schedules = listOf("08:00"),
            currentStock = 20,
            minimumStock = 5
        )
        val medId = fakeDb.medications.observeAll().first().single().id

        repo.saveMedication(
            id = medId,
            patientId = "patient-b",
            name = "Paracetamol",
            dosage = "1 comp.",
            schedules = listOf("08:00", "20:00"),
            currentStock = 18,
            minimumStock = 4
        )
        val updated = fakeDb.medications.getById(medId)
        assertNotNull(updated)
        assertEquals("patient-a", updated!!.patientId)
        assertEquals(listOf("08:00", "20:00"), updated.schedules)
    }

    @Test
    fun `updateAutonomousSosPhone clears sosPhone to null when blank`() = runTest(testDispatcher) {
        val fakeDb = FakeLocalDatabase()
        val repo = MoniMedRepository(fakeDb.store, FakeMoniMedBackend(fakeDb))
        fakeDb.userProfiles.upsert(
            UserProfileEntity(
                id = "auto-1",
                profileType = "AUTONOMOUS",
                name = "Sr. Manuel",
                phone = "+351911111111",
                sosPhone = "912345678"
            )
        )

        repo.updateAutonomousSosPhone("   ")

        val stored = fakeDb.userProfiles.getById("auto-1")
        assertNotNull(stored)
        assertNull(stored!!.sosPhone)
    }

    @Test
    fun `sendSosAlert resolves fallback coordinates, enqueues flush when offline, and flushes unresolved alerts`() = runTest(testDispatcher) {
        val fakeDb = FakeLocalDatabase()
        val fakeBackend = FakeMoniMedBackend(fakeDb).apply {
            dispatchAlertShouldSucceed = false
            fallbackCoordinatesToReturn = GeoCoordinates(40.277, -7.509)
        }
        val repo = MoniMedRepository(fakeDb.store, fakeBackend)

        repo.sendSosAlert(patientId = "patient-a", senderName = "Ana", latitude = null, longitude = null)

        val storedAlert = fakeDb.alerts.getUnresolved().single()
        assertEquals(40.277, storedAlert.latitude!!, 0.0001)
        assertEquals(-7.509, storedAlert.longitude!!, 0.0001)
        assertEquals(1, fakeBackend.enqueueBackgroundFlushCalls)

        fakeBackend.dispatchAlertShouldSucceed = true
        val allFlushed = repo.flushPendingAlertsAndSync()
        assertTrue(allFlushed)
        assertEquals(2, fakeBackend.dispatchedAlerts.size)
    }

    @Test
    fun `session refresh and caregiver notification helpers enforce reliability rules`() {
        assertTrue(needsSessionRefreshForEpoch(isRefreshFailure = true, expiresAtEpochSeconds = 9_999L, nowEpochSeconds = 100L))
        assertTrue(needsSessionRefreshForEpoch(isRefreshFailure = false, expiresAtEpochSeconds = null, nowEpochSeconds = 100L))
        assertTrue(needsSessionRefreshForEpoch(isRefreshFailure = false, expiresAtEpochSeconds = 159L, nowEpochSeconds = 100L))
        assertFalse(needsSessionRefreshForEpoch(isRefreshFailure = false, expiresAtEpochSeconds = 161L, nowEpochSeconds = 100L))

        assertFalse(defaultLocalRemindersEnabled(isCaregiver = true))
        assertTrue(defaultLocalRemindersEnabled(isCaregiver = false))

        val ownedPatient = PatientUi(id = "pat-1", name = "Maria", age = 78, address = "", phone = "", caregiverId = "cg-1")
        val caregiverAccount = ReminderAccount(key = "caregiver:cg-1", patients = listOf(ownedPatient), caregiver = true)
        val patientAccount = ReminderAccount(key = "patient:pat-1", patients = listOf(ownedPatient), caregiver = false, dependent = true)
        assertTrue(shouldAcceptMissedDoseAlert(caregiverAccount, "pat-1"))
        assertFalse(shouldAcceptMissedDoseAlert(caregiverAccount, "pat-other"))
        assertFalse(shouldAcceptMissedDoseAlert(patientAccount, "pat-1"))

        val caregiverMissing = requiredRuntimePermissions(
            notificationsPermission = Manifest.permission.POST_NOTIFICATIONS,
            notificationsGranted = false,
            isPatient = false,
            locationGranted = false
        )
        assertEquals(listOf(Manifest.permission.POST_NOTIFICATIONS), caregiverMissing)
        val patientMissing = requiredRuntimePermissions(
            notificationsPermission = Manifest.permission.POST_NOTIFICATIONS,
            notificationsGranted = false,
            isPatient = true,
            locationGranted = false
        )
        assertTrue(Manifest.permission.POST_NOTIFICATIONS in patientMissing)
        assertTrue(Manifest.permission.ACCESS_FINE_LOCATION in patientMissing)

        val preTiramisuMissing = requiredRuntimePermissions(
            notificationsPermission = null,
            notificationsGranted = true,
            isPatient = false,
            locationGranted = false
        )
        assertTrue(preTiramisuMissing.isEmpty())
    }

    @Test
    fun `crud error classifier never discards offline network exceptions and only flags fatal SQLSTATEs`() {
        val response = stubHttpResponse()
        fun restError(code: String?) = PostgrestRestException(
            message = "error",
            hint = null,
            details = null,
            code = code,
            response = response
        )

        assertTrue(isFatalPostgresError("42501"))
        assertTrue(isFatalPostgresError("23505"))
        assertTrue(isFatalPostgresError("22P02"))
        assertFalse(isFatalPostgresError("PGRST301"))
        assertFalse(isFatalPostgresError("500"))
        assertFalse(isFatalPostgresError(null))
        assertFalse(isFatalPostgresError(""))

        assertTrue(shouldDiscardCrudException(restError("42501")))
        assertTrue(shouldDiscardCrudException(restError("23505")))
        assertTrue(shouldDiscardCrudException(restError("22P02")))
        assertFalse(shouldDiscardCrudException(restError("PGRST301")))
        assertFalse(shouldDiscardCrudException(restError("500")))
        assertFalse(shouldDiscardCrudException(restError(null)))
        assertFalse(shouldDiscardCrudException(IOException("offline")))
        assertFalse(shouldDiscardCrudException(IllegalStateException("transient")))
    }

    @OptIn(InternalAPI::class)
    private fun stubHttpResponse(): HttpResponse {
        val engine = object : HttpClientEngineBase("TestEngine") {
            override val config = HttpClientEngineConfig()
            override suspend fun execute(data: HttpRequestData): HttpResponseData =
                throw UnsupportedOperationException("stub")
        }
        val client = HttpClient(engine)
        val requestData = HttpRequestData(
            url = Url("https://example.test"),
            method = HttpMethod.Get,
            headers = Headers.Empty,
            body = EmptyContent,
            executionContext = Job().apply { complete() },
            attributes = Attributes()
        )
        val responseData = HttpResponseData(
            statusCode = HttpStatusCode.Forbidden,
            requestTime = GMTDate(),
            headers = Headers.Empty,
            version = HttpProtocolVersion.HTTP_1_1,
            body = ByteReadChannel.Empty,
            callContext = EmptyCoroutineContext
        )
        return try {
            HttpClientCall(client, requestData, responseData).response
        } finally {
            client.close()
            engine.close()
        }
    }

    @Test
    fun `viewModel verifyCaregiverPin handles valid, invalid, rate-limited, and offline states`() = runTest(testDispatcher) {
        val fakeDb = FakeLocalDatabase()
        val fakeBackend = FakeMoniMedBackend(fakeDb)
        val viewModel = MoniMedViewModel(
            repository = MoniMedRepository(fakeDb.store, fakeBackend),
            savedStateHandle = SavedStateHandle()
        )

        assertEquals(CaregiverUnlockResult.InvalidCode, viewModel.verifyCaregiverPin("123"))

        fakeBackend.expectedCaregiverCode = "654321"
        assertEquals(CaregiverUnlockResult.Valid, viewModel.verifyCaregiverPin("654321"))
        assertEquals(CaregiverUnlockResult.InvalidCode, viewModel.verifyCaregiverPin("000000"))

        fakeBackend.verifyCodeError = IOException("offline")
        assertEquals(CaregiverUnlockResult.NetworkError, viewModel.verifyCaregiverPin("654321"))

        fakeBackend.verifyCodeError = CaregiverPinRateLimitedException()
        assertEquals(CaregiverUnlockResult.RateLimited, viewModel.verifyCaregiverPin("654321"))
    }

    @Test
    fun `repository recordBloodPressure dispatches BP_CRISIS for dependent patient and deleteBloodPressure removes row`() =
        runTest(testDispatcher) {
            val fakeDb = FakeLocalDatabase()
            val fakeBackend = FakeMoniMedBackend(fakeDb)
            val repo = MoniMedRepository(fakeDb.store, fakeBackend)
            fakeDb.patients.upsert(
                PatientEntity(
                    id = "pat-1",
                    caregiverId = "cg-1",
                    name = "Sr. Manuel"
                )
            )

            repo.recordBloodPressure("pat-1", 185, 115)
            val savedRecords = repo.observeBloodPressureRecords().first()
            assertEquals(1, savedRecords.size)
            val crisisAlerts = repo.observeAlerts().first()
            assertEquals(1, crisisAlerts.size)
            assertEquals(AlertType.BP_CRISIS, crisisAlerts.first().type)
            assertEquals(1, fakeBackend.dispatchedAlerts.size)

            repo.deleteBloodPressure(savedRecords.first().id)
            assertTrue(repo.observeBloodPressureRecords().first().isEmpty())
        }

    @Test
    fun `repository sendMissedDoseAlert schedules background flush when immediate dispatch is cancelled`() =
        runTest(testDispatcher) {
            val fakeDb = FakeLocalDatabase()
            val fakeBackend = FakeMoniMedBackend(fakeDb)
            fakeBackend.dispatchAlertError = CancellationException("alarm timeout")
            val repo = MoniMedRepository(fakeDb.store, fakeBackend)

            var threwCancellation = false
            try {
                repo.sendMissedDoseAlert(
                    alertId = "missed-1",
                    patientId = "pat-1",
                    title = "Dose em atraso",
                    description = "Sr. Manuel não confirmou",
                    timeLabel = "Hoje, 10:00"
                )
            } catch (_: CancellationException) {
                threwCancellation = true
            }

            assertTrue(threwCancellation)
            assertEquals(1, fakeBackend.enqueueBackgroundFlushCalls)
        }

    @Test
    fun `repository deletePatient removes child medications, doses, appointments, bp records, and alerts`() =
        runTest(testDispatcher) {
            val fakeDb = FakeLocalDatabase()
            val fakeBackend = FakeMoniMedBackend(fakeDb)
            val repo = MoniMedRepository(fakeDb.store, fakeBackend)
            fakeDb.patients.upsert(PatientEntity(id = "pat-1", caregiverId = "cg-1", name = "Utente 1"))
            fakeDb.patients.upsert(PatientEntity(id = "pat-2", caregiverId = "cg-1", name = "Utente 2"))
            fakeDb.medications.upsert(MedicationEntity(id = "med-1", patientId = "pat-1", name = "Med A", dosage = "10mg"))
            fakeDb.medications.upsert(MedicationEntity(id = "med-2", patientId = "pat-2", name = "Med B", dosage = "20mg"))
            fakeDb.doses.upsert(
                DoseEntity(id = "dose-1", patientId = "pat-1", medicationId = "med-1", doseDate = "2026-12-12", scheduledTime = "08:00")
            )
            fakeDb.appointments.upsert(
                AppointmentEntity(id = "app-1", patientId = "pat-1", specialty = "Cardio", date = "20/12/2026", shortDate = "20 Dez", time = "10:00", location = "UBI")
            )
            fakeDb.bloodPressure.upsert(
                BloodPressureEntity(id = "bp-1", patientId = "pat-1", recordedLabel = "Hoje", systolic = 120, diastolic = 80, recordedAt = "2026-12-12T10:00:00Z")
            )
            fakeDb.alerts.upsert(
                AlertEntity(id = "al-1", patientId = "pat-1", type = "SOS", title = "SOS", description = "SOS", timeLabel = "10:00", createdAt = "2026-12-12T10:00:00Z")
            )

            repo.deletePatient("pat-1")

            assertEquals(listOf("pat-2"), repo.observePatients().first().map { it.id })
            assertEquals(listOf("med-2"), fakeDb.medications.observeAll().first().map { it.id })
            assertTrue(fakeDb.doses.observeByDate("2026-12-12").first().isEmpty())
            assertTrue(repo.observeAppointments().first().isEmpty())
            assertTrue(repo.observeBloodPressureRecords().first().isEmpty())
            assertTrue(repo.observeAlerts().first().isEmpty())
        }

    @Test
    fun `repository verifyPhoneOtpAndCompleteAuth enforces role match and bootstraps autonomous profile`() = runTest(testDispatcher) {
        val fakeDb = FakeLocalDatabase()
        val fakeBackend = FakeMoniMedBackend(fakeDb)
        val repo = MoniMedRepository(fakeDb.store, fakeBackend)

        fakeBackend.remoteProfileToReturn = UserProfileEntity(
            id = "user-1",
            profileType = "CAREGIVER",
            name = "Ana",
            phone = "+351912345678",
            caregiverCode = "654321"
        )
        fakeBackend.nextAuthenticatedUser = AuthenticatedUserSummary(id = "user-1", isAnonymous = false)

        var roleMismatchCaught = false
        try {
            repo.verifyPhoneOtpAndCompleteAuth(
                e164Phone = "+351912345678",
                otpCode = "123456",
                isAutonomous = true
            )
        } catch (_: AccountRoleMismatchException) {
            roleMismatchCaught = true
        }
        assertTrue(roleMismatchCaught)
        assertTrue(fakeBackend.signOutCalled)

        fakeBackend.remoteProfileToReturn = null
        fakeBackend.signOutCalled = false
        fakeBackend.nextAuthenticatedUser = AuthenticatedUserSummary(
            id = "user-2",
            isAnonymous = false,
            metadataName = "Sr. António",
            metadataPhone = "+351961112233",
            metadataSosPhone = "+351919998877"
        )

        repo.verifyPhoneOtpAndCompleteAuth(
            e164Phone = "+351961112233",
            otpCode = "123456",
            isAutonomous = true
        )

        val savedProfile = repo.observeCurrentProfile().first()
        assertNotNull(savedProfile)
        assertEquals("AUTONOMOUS", savedProfile?.profileType)
        assertEquals("+351919998877", savedProfile?.sosPhone)
        val selfPatient = repo.observePatients().first()
        assertEquals(1, selfPatient.size)
        assertEquals("Sr. António", selfPatient.first().name)
    }

    @Test
    fun `viewModel phone OTP flow validates inputs, transitions pendingOtp, and resolves session role`() = runTest(testDispatcher) {
        val fakeDb = FakeLocalDatabase()
        val fakeBackend = FakeMoniMedBackend(fakeDb)
        val repo = MoniMedRepository(fakeDb.store, fakeBackend)
        val viewModel = MoniMedViewModel(repo, SavedStateHandle())
        val collectJob = launchCollecting(viewModel.activeSessionRole)

        viewModel.requestLoginOtp("12", isAutonomous = false)
        assertEquals(
            UiText.StringResource(R.string.auth_error_invalid_phone_format),
            viewModel.authState.value.errorMessage
        )
        assertNull(fakeBackend.lastRequestedPhone)

        viewModel.requestLoginOtp("912 345 678", isAutonomous = false)
        advanceUntilIdle()

        assertEquals("+351912345678", fakeBackend.lastRequestedPhone)
        assertFalse(fakeBackend.lastCreateUserFlag ?: true)
        assertEquals("+351912345678", viewModel.authState.value.pendingOtp?.phoneE164)

        viewModel.verifyOtpCode("12ab")
        assertEquals(
            UiText.StringResource(R.string.auth_error_invalid_otp_format),
            viewModel.authState.value.errorMessage
        )
        assertNotNull(viewModel.authState.value.pendingOtp)

        fakeBackend.nextAuthenticatedUser = AuthenticatedUserSummary(
            id = "caregiver-1",
            isAnonymous = false,
            metadataName = "Maria",
            metadataPhone = "+351912345678"
        )
        viewModel.verifyOtpCode("123456")
        advanceUntilIdle()

        assertNull(viewModel.authState.value.pendingOtp)
        assertEquals(ActiveSessionRole.CAREGIVER, viewModel.activeSessionRole.value)

        viewModel.signOut()
        advanceUntilIdle()
        assertEquals(ActiveSessionRole.DISCONNECTED, viewModel.activeSessionRole.value)

        collectJob.cancel()
    }

    @Test
    fun `caregiver signOut clears local tables and linking dependent patient resolves to DEPENDENT_PATIENT`() = runTest(testDispatcher) {
        val fakeDb = FakeLocalDatabase()
        val fakeBackend = FakeMoniMedBackend(fakeDb)
        fakeBackend.onLinkPatient = {
            fakeDb.patientsFlow.value = listOf(
                PatientEntity(
                    id = "pat-dep-1",
                    caregiverId = "caregiver-2",
                    patientAuthId = "anon-user-1",
                    patientCode = "654321",
                    name = "Sr. Manuel",
                    age = 78,
                    address = "Covilhã",
                    phone = "+351912000111"
                )
            )
        }
        val repo = MoniMedRepository(fakeDb.store, fakeBackend)
        val viewModel = MoniMedViewModel(repo, SavedStateHandle())
        val collectJob = launchCollecting(viewModel.activeSessionRole)

        fakeBackend.nextAuthenticatedUser = AuthenticatedUserSummary(
            id = "caregiver-1",
            isAnonymous = false,
            metadataName = "Maria",
            metadataPhone = "+351912345678"
        )
        viewModel.requestLoginOtp("912 345 678", isAutonomous = false)
        advanceUntilIdle()
        viewModel.verifyOtpCode("123456")
        advanceUntilIdle()
        repo.savePatient(id = null, name = "Utente Cuidador", age = 80, address = "Rua A", phone = "911222333")
        advanceUntilIdle()

        assertEquals(ActiveSessionRole.CAREGIVER, viewModel.activeSessionRole.value)
        assertEquals(1, repo.observePatients().first().size)

        viewModel.signOut()
        advanceUntilIdle()

        assertEquals(ActiveSessionRole.DISCONNECTED, viewModel.activeSessionRole.value)
        assertNull(repo.observeCurrentProfile().first())
        assertTrue(repo.observePatients().first().isEmpty())

        viewModel.linkPatientWithCode("12")
        advanceUntilIdle()
        assertEquals(ActiveSessionRole.DISCONNECTED, viewModel.activeSessionRole.value)

        viewModel.linkPatientWithCode("654321")
        advanceUntilIdle()

        assertEquals(ActiveSessionRole.DEPENDENT_PATIENT, viewModel.activeSessionRole.value)
        assertNull(repo.observeCurrentProfile().first())
        assertEquals("Sr. Manuel", repo.observePatients().first().single().name)

        collectJob.cancel()
    }

    @Test
    fun `mapAuthFailureToUiText never leaks raw backend strings and maps structured errors to PT-PT`() = runTest(testDispatcher) {
        val fakeDb = FakeLocalDatabase()
        val fakeBackend = FakeMoniMedBackend(fakeDb)
        fakeBackend.requestOtpError = IllegalStateException(
            "Error sending confirmation OTP to provider: Twilio account SID AC9999 not found"
        )
        val repo = MoniMedRepository(fakeDb.store, fakeBackend)
        val viewModel = MoniMedViewModel(repo, SavedStateHandle())

        viewModel.requestLoginOtp("912 345 678", isAutonomous = false)
        advanceUntilIdle()

        val displayed = viewModel.authState.value.errorMessage
        assertTrue(displayed is UiText.StringResource)
        assertEquals(UiText.StringResource(R.string.auth_error_otp_send_generic), displayed)

        assertEquals(
            UiText.StringResource(R.string.auth_error_sms_service_unavailable),
            mapAuthErrorSlug(AuthErrorCode.SmsSendFailed, null, R.string.auth_error_otp_send_generic)
        )
        assertEquals(
            UiText.StringResource(R.string.auth_error_phone_not_registered),
            mapAuthErrorSlug(null, "otp_disabled", R.string.auth_error_otp_send_generic)
        )
        assertEquals(
            UiText.StringResource(R.string.auth_error_phone_already_registered),
            mapAuthErrorSlug(AuthErrorCode.PhoneExists, null, R.string.auth_error_register_generic)
        )
        assertEquals(
            UiText.StringResource(R.string.auth_error_rate_limited),
            mapAuthErrorSlug(AuthErrorCode.OverSmsSendRateLimit, null, R.string.auth_error_otp_send_generic)
        )
        assertEquals(
            UiText.StringResource(R.string.auth_error_network_unavailable),
            mapAuthFailureToUiText(IOException("https://secret.supabase.co failed"), R.string.auth_error_otp_send_generic)
        )
        assertEquals(
            UiText.StringResource(R.string.auth_error_network_unavailable),
            mapAuthFailureToUiText(IOException("offline"), R.string.auth_error_invalid_pin, isLinkingFlow = true)
        )
        assertEquals(
            UiText.StringResource(R.string.auth_error_invalid_pin),
            mapAuthFailureToUiText(IllegalStateException("bad code"), R.string.auth_error_invalid_pin, isLinkingFlow = true)
        )
    }

    @Test
    fun `resolveAlert and fallDetection settings update repository state cleanly`() = runTest(testDispatcher) {
        val fakeDb = FakeLocalDatabase()
        val fakeBackend = FakeMoniMedBackend(fakeDb)
        val repo = MoniMedRepository(fakeDb.store, fakeBackend)

        fakeBackend.nextAuthenticatedUser = AuthenticatedUserSummary(
            id = "caregiver-1",
            isAnonymous = false,
            metadataName = "Maria",
            metadataPhone = "+351912345678"
        )
        repo.verifyPhoneOtpAndCompleteAuth("+351912345678", "123456", isAutonomous = false)
        repo.savePatient(null, "Utente 1", 75, "Covilhã", "912000111")
        val patientId = repo.observePatients().first().single().id

        repo.sendSosAlert(patientId, "Utente 1")
        val alertId = repo.observeAlerts().first().single().id
        assertFalse(repo.observeAlerts().first().single().resolved)

        repo.resolveAlert(alertId)
        assertTrue(repo.observeAlerts().first().single().resolved)

        repo.saveSettings(fallDetectionEnabled = false)
        assertFalse(repo.observeCurrentProfile().first()?.fallDetectionEnabled ?: true)
        assertFalse(repo.observePatients().first().single().fallDetectionEnabled)
    }

    @Test
    fun `failed remote cleanup on signOut never blocks relink or triggers premature sync`() = runTest(testDispatcher) {
        val fakeDb = FakeLocalDatabase()
        val fakeBackend = FakeMoniMedBackend(fakeDb).apply {
            failOnSignOut = true
            onLinkPatient = {
                fakeDb.patientsFlow.value = listOf(
                    PatientEntity(
                        id = "pat-dep-2",
                        caregiverId = "caregiver-1",
                        patientAuthId = "anon-user-2",
                        patientCode = "654321",
                        name = "D. Rosa",
                        age = 82
                    )
                )
            }
        }
        val repo = MoniMedRepository(fakeDb.store, fakeBackend)
        val viewModel = MoniMedViewModel(repo, SavedStateHandle())
        val collectJob = launchCollecting(viewModel.activeSessionRole)

        fakeBackend.nextAuthenticatedUser = AuthenticatedUserSummary(
            id = "caregiver-1",
            isAnonymous = false,
            metadataName = "Maria",
            metadataPhone = "+351912345678"
        )
        viewModel.requestLoginOtp("912 345 678", isAutonomous = false)
        advanceUntilIdle()
        viewModel.verifyOtpCode("123456")
        advanceUntilIdle()
        assertEquals(ActiveSessionRole.CAREGIVER, viewModel.activeSessionRole.value)

        val syncCallsBeforeSignOut = fakeBackend.startSyncCount
        viewModel.signOut()
        advanceUntilIdle()
        assertEquals(ActiveSessionRole.DISCONNECTED, viewModel.activeSessionRole.value)
        assertEquals(syncCallsBeforeSignOut, fakeBackend.startSyncCount)

        viewModel.linkPatientWithCode("654321")
        advanceUntilIdle()
        assertEquals(ActiveSessionRole.DEPENDENT_PATIENT, viewModel.activeSessionRole.value)
        assertEquals("D. Rosa", repo.observePatients().first().single().name)

        collectJob.cancel()
    }

    @Test
    fun `toggleMedicationTaken marks and undoes strictly one scheduled slot at a time`() = runTest(testDispatcher) {
        val fakeDb = FakeLocalDatabase()
        val fakeBackend = FakeMoniMedBackend(fakeDb)
        val repo = MoniMedRepository(fakeDb.store, fakeBackend)
        val viewModel = MoniMedViewModel(repo, SavedStateHandle())
        val collectJob = launchCollecting(viewModel.medications)

        val today = java.time.LocalDate.now().toString()
        val multiMed = MedicationEntity(
            id = "med-multi-1",
            patientId = "pat-1",
            name = "Metformina",
            dosage = "500mg",
            schedules = listOf("08:00", "20:00"),
            currentStock = 10,
            minimumStock = 2
        )
        fakeDb.medicationsFlow.value = listOf(multiMed)
        advanceUntilIdle()

        val initialUi = viewModel.medications.value.single()
        assertFalse(initialUi.takenToday)
        assertTrue(initialUi.takenSlotsToday.isEmpty())

        viewModel.toggleMedicationTaken(initialUi, slot = "08:00")
        advanceUntilIdle()
        val afterFirstSlot = viewModel.medications.value.single()
        assertEquals(setOf("08:00"), afterFirstSlot.takenSlotsToday)
        assertFalse(afterFirstSlot.takenToday)

        viewModel.toggleMedicationTaken(afterFirstSlot, slot = "20:00")
        advanceUntilIdle()
        val afterSecondSlot = viewModel.medications.value.single()
        assertEquals(setOf("08:00", "20:00"), afterSecondSlot.takenSlotsToday)
        assertTrue(afterSecondSlot.takenToday)

        viewModel.toggleMedicationTaken(afterSecondSlot, slot = "08:00")
        advanceUntilIdle()
        val afterUndoFirst = viewModel.medications.value.single()
        assertEquals(setOf("20:00"), afterUndoFirst.takenSlotsToday)
        assertFalse(afterUndoFirst.takenToday)
        assertEquals(2, fakeDb.dosesFlow.value.count { it.doseDate == today })

        collectJob.cancel()
    }

    @Test
    fun `resendOtpCode shows info banner without leaving loading stuck`() = runTest(testDispatcher) {
        val fakeDb = FakeLocalDatabase()
        val fakeBackend = FakeMoniMedBackend(fakeDb)
        val repo = MoniMedRepository(fakeDb.store, fakeBackend)
        val viewModel = MoniMedViewModel(repo, SavedStateHandle())

        viewModel.requestLoginOtp("912 345 678", isAutonomous = false)
        advanceUntilIdle()
        viewModel.resendOtpCode()
        advanceUntilIdle()

        assertFalse(viewModel.authState.value.isLoading)
        assertEquals(
            UiText.StringResource(R.string.auth_info_otp_resent),
            viewModel.authState.value.infoMessage
        )
    }

    @Test
    fun `sendSosAlert and sendMissedDoseAlert persist GPS and trigger immediate cloud dispatch`() = runTest(testDispatcher) {
        val fakeDb = FakeLocalDatabase()
        val fakeBackend = FakeMoniMedBackend(fakeDb)
        val repo = MoniMedRepository(fakeDb.store, fakeBackend)
        val viewModel = MoniMedViewModel(repo, SavedStateHandle())

        viewModel.sendSosAlert(
            patientId = "pat-1",
            senderName = "D. Rosa",
            latitude = 40.2779,
            longitude = -7.5091
        )
        advanceUntilIdle()

        val savedSos = fakeDb.alertsFlow.value.single()
        assertEquals("SOS", savedSos.type)
        assertEquals(40.2779, savedSos.latitude ?: 0.0, 0.0001)
        assertEquals(-7.5091, savedSos.longitude ?: 0.0, 0.0001)
        assertEquals(savedSos.id, fakeBackend.dispatchedAlerts.single().id)

        repo.sendMissedDoseAlert(
            alertId = "missed-1",
            patientId = "pat-1",
            title = "Toma não registada (08:00)",
            description = "D. Rosa não registou a toma",
            timeLabel = "10:00"
        )
        assertEquals(2, fakeBackend.dispatchedAlerts.size)
        assertEquals("MISSED_DOSE", fakeBackend.dispatchedAlerts.last().type)
    }

    @Test
    fun `requestRegistrationOtp validates required fields and autonomous SOS phone`() = runTest(testDispatcher) {
        val fakeDb = FakeLocalDatabase()
        val fakeBackend = FakeMoniMedBackend(fakeDb)
        val repo = MoniMedRepository(fakeDb.store, fakeBackend)
        val viewModel = MoniMedViewModel(repo, SavedStateHandle())

        viewModel.requestRegistrationOtp("", "912345678", "", isAutonomous = false)
        assertEquals(
            UiText.StringResource(R.string.auth_error_register_fields),
            viewModel.authState.value.errorMessage
        )

        viewModel.requestRegistrationOtp("Sr. António", "912345678", "", isAutonomous = true)
        assertEquals(
            UiText.StringResource(R.string.auth_error_missing_sos_phone),
            viewModel.authState.value.errorMessage
        )
    }

    @Test
    fun `hasPendingUploads returns false safely if backend throws`() = runTest(testDispatcher) {
        val fakeDb = FakeLocalDatabase()
        val fakeBackend = FakeMoniMedBackend(fakeDb).apply { pendingUploadsError = IOException("db closed") }
        val repo = MoniMedRepository(fakeDb.store, fakeBackend)
        val viewModel = MoniMedViewModel(repo, SavedStateHandle())

        assertFalse(viewModel.hasPendingUploads())
    }

    @Test
    fun `resetPatientPairingCode clears patientAuthId and generates a 6-digit code`() = runTest(testDispatcher) {
        val fakeDb = FakeLocalDatabase()
        val fakeBackend = FakeMoniMedBackend(fakeDb)
        val repo = MoniMedRepository(fakeDb.store, fakeBackend)
        fakeDb.patientsFlow.value = listOf(
            PatientEntity(
                id = "pat-1",
                caregiverId = "cg-1",
                patientAuthId = "anon-1",
                patientCode = "111111",
                name = "D. Rosa"
            )
        )

        repo.resetPatientPairingCode("pat-1")
        val updated = fakeDb.patientsFlow.value.single()
        assertNull(updated.patientAuthId)
        assertTrue(updated.patientCode?.length == 6 && updated.patientCode != "111111")
    }

    @Test
    fun `needsSessionRefreshForEpoch triggers refresh on RefreshFailure even without session`() {
        assertTrue(
            needsSessionRefreshForEpoch(
                isRefreshFailure = true,
                expiresAtEpochSeconds = null,
                nowEpochSeconds = 1_000L
            )
        )
    }

    @Test
    fun `uploadCrudEntriesWithRetry skips fatal entry while preserving sibling entries and completedClientIds`() =
        runTest(testDispatcher) {
            val response = stubHttpResponse()
            val completed = HashSet<Int>()
            val uploaded = mutableListOf<Int>()
            val logger = co.touchlab.kermit.Logger.withTag("TestUploader")

            var shouldFailTransient = true
            var threwTransient = false
            try {
                pt.ubi.di.pdm.monimed.data.sync.uploadCrudEntriesWithRetry(
                    entries = listOf(1, 2, 3),
                    clientIdOf = { it },
                    isCodePutOf = { false },
                    completedClientIds = completed,
                    syncLogger = logger,
                    uploadEntry = { id ->
                        uploaded += when (id) {
                            1 -> throw PostgrestRestException("fk", null, null, "23503", response)
                            3 -> if (shouldFailTransient) throw IOException("offline") else id
                            else -> id
                        }
                    },
                    onUniqueCodeCollision = { false }
                )
            } catch (_: IOException) {
                threwTransient = true
            }

            assertTrue(threwTransient)
            assertEquals(listOf(2), uploaded)
            assertEquals(setOf(1, 2), completed)

            shouldFailTransient = false
            pt.ubi.di.pdm.monimed.data.sync.uploadCrudEntriesWithRetry(
                entries = listOf(1, 2, 3),
                clientIdOf = { it },
                isCodePutOf = { false },
                completedClientIds = completed,
                syncLogger = logger,
                uploadEntry = { id -> uploaded += id },
                onUniqueCodeCollision = { false }
            )
            assertEquals(listOf(2, 3), uploaded)
            assertEquals(setOf(1, 2, 3), completed)
        }

    @Test
    fun syncHelpersClassifyPhonePostgresSessionAndAlertCorrectly() {
        assertEquals(
            "+351912345678",
            normalizePortuguesePhone(" 912 345-678 ")
        )
        assertEquals(
            "+351912345678",
            normalizePortuguesePhone("00351912345678")
        )
        assertNull(normalizePortuguesePhone("12345"))

        assertTrue(isFatalPostgresError("23505"))
        assertTrue(isFatalPostgresError("42501"))
        assertFalse(isFatalPostgresError("08006"))
        assertFalse(isFatalPostgresError(null))

        assertTrue(needsSessionRefreshForEpoch(true, 10_000L, 100L))
        assertTrue(needsSessionRefreshForEpoch(false, null, 100L))
        assertTrue(needsSessionRefreshForEpoch(false, 150L, 100L))
        assertFalse(needsSessionRefreshForEpoch(false, 200L, 100L))

        val response = stubHttpResponse()
        val fkEx = PostgrestRestException("fk", null, null, "23503", response)
        assertTrue(shouldDiscardCrudException(fkEx))
        assertFalse(shouldDiscardCrudException(IOException("offline")))

        val caregiverAccount = ReminderAccount(
            key = "cg",
            patients = listOf(
                PatientUi(
                    id = "p1",
                    caregiverId = "cg",
                    name = "Paciente",
                    age = 75,
                    address = "",
                    phone = "",
                    patientCode = "123456"
                )
            ),
            caregiver = true
        )
        assertTrue(shouldAcceptMissedDoseAlert(caregiverAccount, "p1"))
        assertFalse(shouldAcceptMissedDoseAlert(caregiverAccount, "p2"))
        assertFalse(shouldAcceptMissedDoseAlert(caregiverAccount, null))
        assertEquals(
            ActiveSessionRole.DEPENDENT_PATIENT,
            pt.ubi.di.pdm.monimed.ui.viewmodel.resolveActiveSessionRole(
                isExplicitSignOut = false,
                sessionStatus = SessionStatus.Authenticated(
                    UserSession(
                        accessToken = "tok",
                        refreshToken = "ref",
                        expiresIn = 3600,
                        tokenType = "bearer",
                        user = null
                    )
                ),
                profileType = null,
                hasPatients = false,
                isAwaitingPostLinkSync = true
            )
        )
    }

    private fun TestScope.launchCollecting(flow: Flow<*>) = backgroundScope.launch {
        flow.collect()
    }
}

private class FakeLocalDatabase {
    val profiles = MutableStateFlow<UserProfileEntity?>(null)
    val patientsFlow = MutableStateFlow<List<PatientEntity>>(emptyList())
    val medicationsFlow = MutableStateFlow<List<MedicationEntity>>(emptyList())
    val dosesFlow = MutableStateFlow<List<DoseEntity>>(emptyList())
    val appointmentsFlow = MutableStateFlow<List<AppointmentEntity>>(emptyList())
    val bpFlow = MutableStateFlow<List<BloodPressureEntity>>(emptyList())
    val alertsFlow = MutableStateFlow<List<AlertEntity>>(emptyList())

    val userProfiles = object : UserProfileDao {
        override fun observeCurrentProfile(): Flow<UserProfileEntity?> = profiles
        override suspend fun getById(id: String): UserProfileEntity? = profiles.value?.takeIf { it.id == id }
        override suspend fun upsert(profile: UserProfileEntity) {
            profiles.value = profile
        }
    }

    val patients = object : PatientDao {
        override fun observeAll(): Flow<List<PatientEntity>> = patientsFlow
        override suspend fun getById(id: String): PatientEntity? = patientsFlow.value.firstOrNull { it.id == id }
        override suspend fun upsert(patient: PatientEntity) {
            patientsFlow.value = patientsFlow.value.filterNot { it.id == patient.id } + patient
        }
        override suspend fun deleteById(id: String) {
            patientsFlow.value = patientsFlow.value.filterNot { it.id == id }
        }
    }

    val medications = object : MedicationDao {
        override fun observeAll(): Flow<List<MedicationEntity>> = medicationsFlow
        override suspend fun getById(id: String): MedicationEntity? = medicationsFlow.value.firstOrNull { it.id == id }
        override suspend fun upsert(medication: MedicationEntity) {
            medicationsFlow.value = medicationsFlow.value.filterNot { it.id == medication.id } + medication
        }
        override suspend fun deleteById(id: String) {
            medicationsFlow.value = medicationsFlow.value.filterNot { it.id == id }
        }
        override suspend fun deleteByPatientId(patientId: String) {
            medicationsFlow.value = medicationsFlow.value.filterNot { it.patientId == patientId }
        }
    }

    var doseUpsertAllCalls: Int = 0

    val doses = object : DoseDao {
        override fun observeByDate(doseDate: String): Flow<List<DoseEntity>> =
            dosesFlow.map { list -> list.filter { it.doseDate == doseDate } }
        override fun observeByDates(dates: List<String>): Flow<List<DoseEntity>> =
            dosesFlow.map { list -> list.filter { it.doseDate in dates } }
        override suspend fun getById(id: String): DoseEntity? = dosesFlow.value.firstOrNull { it.id == id }
        override suspend fun upsert(dose: DoseEntity) {
            dosesFlow.value = dosesFlow.value.filterNot { it.id == dose.id } + dose
        }
        override suspend fun upsertAll(doses: List<DoseEntity>) {
            doseUpsertAllCalls++
            val updatedIds = doses.mapTo(HashSet()) { it.id }
            dosesFlow.value = dosesFlow.value.filterNot { it.id in updatedIds } + doses
        }
        override suspend fun deleteByPatientId(patientId: String) {
            dosesFlow.value = dosesFlow.value.filterNot { it.patientId == patientId }
        }
    }

    val appointments = object : AppointmentDao {
        override fun observeAll(): Flow<List<AppointmentEntity>> = appointmentsFlow
        override suspend fun getById(id: String): AppointmentEntity? = appointmentsFlow.value.firstOrNull { it.id == id }
        override suspend fun upsert(appointment: AppointmentEntity) {
            appointmentsFlow.value = appointmentsFlow.value.filterNot { it.id == appointment.id } + appointment
        }
        override suspend fun deleteById(id: String) {
            appointmentsFlow.value = appointmentsFlow.value.filterNot { it.id == id }
        }
        override suspend fun deleteByPatientId(patientId: String) {
            appointmentsFlow.value = appointmentsFlow.value.filterNot { it.patientId == patientId }
        }
    }

    val bloodPressure = object : BloodPressureDao {
        override fun observeAll(): Flow<List<BloodPressureEntity>> = bpFlow
        override suspend fun getById(id: String): BloodPressureEntity? = bpFlow.value.firstOrNull { it.id == id }
        override suspend fun upsert(record: BloodPressureEntity) {
            bpFlow.value = bpFlow.value.filterNot { it.id == record.id } + record
        }
        override suspend fun deleteById(id: String) {
            bpFlow.value = bpFlow.value.filterNot { it.id == id }
        }
        override suspend fun deleteByPatientId(patientId: String) {
            bpFlow.value = bpFlow.value.filterNot { it.patientId == patientId }
        }
    }

    val alerts = object : AlertDao {
        override fun observeAll(): Flow<List<AlertEntity>> = alertsFlow
        override suspend fun getById(id: String): AlertEntity? = alertsFlow.value.firstOrNull { it.id == id }
        override suspend fun getUnresolved(): List<AlertEntity> = alertsFlow.value.filter { !it.resolved }
        override suspend fun upsert(alert: AlertEntity) {
            alertsFlow.value = alertsFlow.value.filterNot { it.id == alert.id } + alert
        }
        override suspend fun markResolved(id: String) {
            alertsFlow.value = alertsFlow.value.map { if (it.id == id) it.copy(resolved = true) else it }
        }
        override suspend fun deleteByPatientId(patientId: String) {
            alertsFlow.value = alertsFlow.value.filterNot { it.patientId == patientId }
        }
    }

    fun clearAll() {
        profiles.value = null
        patientsFlow.value = emptyList()
        medicationsFlow.value = emptyList()
        dosesFlow.value = emptyList()
        appointmentsFlow.value = emptyList()
        bpFlow.value = emptyList()
        alertsFlow.value = emptyList()
    }

    val store = MoniMedLocalStore(
        userProfile = userProfiles,
        patient = patients,
        medication = medications,
        dose = doses,
        appointment = appointments,
        bloodPressure = bloodPressure,
        alert = alerts
    )
}

private class FakeMoniMedBackend(
    private val localDb: FakeLocalDatabase? = null
) : MoniMedBackend {
    private val _sessionStatus = MutableStateFlow<SessionStatus>(SessionStatus.NotAuthenticated(false))
    override val isConfigured: Boolean = false
    override val sessionStatus: Flow<SessionStatus> = _sessionStatus

    var lastRequestedPhone: String? = null
    var lastCreateUserFlag: Boolean? = null
    var lastMetadata: JsonObject? = null
    var remoteProfileToReturn: UserProfileEntity? = null
    var nextAuthenticatedUser: AuthenticatedUserSummary? = null
    var requestOtpError: Throwable? = null
    var failOnSignOut: Boolean = false
    var pendingUploadsError: Throwable? = null
    var startSyncCount: Int = 0
    var signOutCalled: Boolean = false
    var clearLocalCalled: Boolean = false
    var onLinkPatient: (() -> Unit)? = null
    var expectedCaregiverCode: String? = null
    var verifyCodeError: Throwable? = null
    var dispatchAlertShouldSucceed: Boolean = true
    var dispatchAlertError: Throwable? = null
    var enqueueBackgroundFlushCalls: Int = 0
    var fallbackCoordinatesToReturn: GeoCoordinates? = null
    val dispatchedAlerts = mutableListOf<AlertEntity>()

    override fun currentUserOrNull(): AuthenticatedUserSummary? = nextAuthenticatedUser

    override suspend fun ensureDatabaseReady() {}
    override suspend fun startSync(forceReconnect: Boolean) {
        startSyncCount++
    }

    override suspend fun requestPhoneOtp(
        e164Phone: String,
        createUser: Boolean,
        userMetadata: JsonObject?
    ) {
        requestOtpError?.let { throw it }
        lastRequestedPhone = e164Phone
        lastCreateUserFlag = createUser
        lastMetadata = userMetadata
        if (nextAuthenticatedUser == null && createUser) {
            nextAuthenticatedUser = AuthenticatedUserSummary(
                id = "generated-user",
                isAnonymous = false,
                metadataName = userMetadata?.get("name")?.jsonPrimitive?.contentOrNull,
                metadataPhone = e164Phone,
                metadataSosPhone = userMetadata?.get("sos_phone")?.jsonPrimitive?.contentOrNull
            )
        }
    }

    override suspend fun verifyPhoneOtp(e164Phone: String, otpCode: String) {
        _sessionStatus.value = SessionStatus.Authenticated(
            UserSession(
                accessToken = "token",
                refreshToken = "refresh",
                expiresIn = 3600,
                tokenType = "bearer",
                user = UserInfo(id = nextAuthenticatedUser?.id ?: "user", aud = "authenticated")
            )
        )
    }

    override suspend fun resendPhoneOtp(e164Phone: String) {}
    override suspend fun fetchRemoteProfile(userId: String): UserProfileEntity? = remoteProfileToReturn
    override suspend fun hasRemotePatient(caregiverId: String): Boolean = false
    override suspend fun updateRemoteFcmToken(userId: String, token: String) {}
    override suspend fun clearRemoteFcmToken(userId: String) {}
    override suspend fun linkPatientWithCode(code: String): String {
        onLinkPatient?.invoke()
        _sessionStatus.value = SessionStatus.Authenticated(
            UserSession(
                accessToken = "anon-token",
                refreshToken = "anon-refresh",
                expiresIn = 3600,
                tokenType = "bearer",
                user = UserInfo(id = "anon-user-1", aud = "authenticated")
            )
        )
        return "pat-linked"
    }
    override suspend fun verifyCaregiverCode(code: String): Boolean {
        verifyCodeError?.let { throw it }
        return expectedCaregiverCode != null && code == expectedCaregiverCode
    }
    override suspend fun fetchFcmTokenOrNull(): String? = null
    override suspend fun dispatchAlertImmediate(alert: AlertEntity): Boolean {
        dispatchedAlerts += alert
        dispatchAlertError?.let { throw it }
        return dispatchAlertShouldSucceed
    }
    override fun enqueueBackgroundAlertFlush() {
        enqueueBackgroundFlushCalls++
    }
    override suspend fun resolveCurrentCoordinatesOrNull(): GeoCoordinates? = fallbackCoordinatesToReturn
    override suspend fun hasPendingUploads(): Boolean {
        pendingUploadsError?.let { throw it }
        return false
    }

    override suspend fun seedProfileWithoutCrud(profile: UserProfileEntity) {
        localDb?.profiles?.value = profile
    }

    override suspend fun clearLocalDatabase() {
        clearLocalCalled = true
        localDb?.clearAll()
    }

    override suspend fun signOut() {
        signOutCalled = true
        _sessionStatus.value = SessionStatus.NotAuthenticated(true)
        localDb?.clearAll()
        if (failOnSignOut) throw IOException("simulated offline signOut")
    }

    override fun close() {}
}
