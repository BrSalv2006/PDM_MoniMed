package pt.ubi.di.pdm.monimed

import io.github.jan.supabase.auth.status.RefreshFailureCause
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.auth.user.UserSession
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.ubi.di.pdm.monimed.notifications.MedicationReminderScheduler
import pt.ubi.di.pdm.monimed.ui.state.MedicationReminderStage
import pt.ubi.di.pdm.monimed.ui.state.MedicationUi
import pt.ubi.di.pdm.monimed.ui.state.findCurrentDueMedicationSlot
import pt.ubi.di.pdm.monimed.ui.state.isSlotWithinDueWindow
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import pt.ubi.di.pdm.monimed.data.local.AlertEntity
import pt.ubi.di.pdm.monimed.data.local.AppointmentEntity
import pt.ubi.di.pdm.monimed.data.local.BloodPressureEntity
import pt.ubi.di.pdm.monimed.data.local.DoseEntity
import pt.ubi.di.pdm.monimed.data.local.MedicationEntity
import pt.ubi.di.pdm.monimed.data.local.MoniMedConverters
import pt.ubi.di.pdm.monimed.data.local.PatientEntity
import pt.ubi.di.pdm.monimed.data.repository.AccountRoleMismatchException
import pt.ubi.di.pdm.monimed.data.repository.parseAppointmentDate
import pt.ubi.di.pdm.monimed.data.repository.parseDateSortKey
import pt.ubi.di.pdm.monimed.data.repository.toUi
import pt.ubi.di.pdm.monimed.data.sync.EncryptedSessionManager
import pt.ubi.di.pdm.monimed.data.sync.StoredAuthSession
import pt.ubi.di.pdm.monimed.data.sync.StoredAuthSessionSerializer
import pt.ubi.di.pdm.monimed.ui.state.ActiveSessionRole
import pt.ubi.di.pdm.monimed.ui.state.AlertType
import pt.ubi.di.pdm.monimed.ui.state.BloodPressureStatus
import pt.ubi.di.pdm.monimed.ui.state.UiText
import pt.ubi.di.pdm.monimed.ui.state.classifyBloodPressure
import pt.ubi.di.pdm.monimed.ui.viewmodel.resolveActiveSessionRole
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.util.UUID

class MoniMedMappingTest {

    @Test
    fun `converters serialize and deserialize schedules list`() {
        val converters = MoniMedConverters()
        val input = listOf("08:00", "20:00")
        val json = converters.fromStringList(input)
        assertEquals(input, converters.toStringList(json))
        assertTrue(converters.toStringList("").isEmpty())
    }

    @Test
    fun `deterministicId is valid UUID and varies by date or schedule`() {
        val medId = "550e8400-e29b-41d4-a716-446655440003"
        val d1 = DoseEntity.deterministicId(medId, "2026-12-05", "08:00")
        val d1Again = DoseEntity.deterministicId(medId, "2026-12-05", "08:00")
        val d2 = DoseEntity.deterministicId(medId, "2026-12-05", "20:00")
        val dNextDay = DoseEntity.deterministicId(medId, "2026-12-06", "08:00")

        assertEquals(d1, d1Again)
        assertNotEquals(d1, d2)
        assertNotEquals(d1, dNextDay)
        UUID.fromString(d1)
    }

    @Test
    fun `entities preserve String UUIDs and derive multi-dose takenToday`() {
        val patientId = "550e8400-e29b-41d4-a716-446655440001"
        val caregiverId = "550e8400-e29b-41d4-a716-446655440002"
        val medId = "550e8400-e29b-41d4-a716-446655440003"

        val patient = PatientEntity(
            id = patientId,
            caregiverId = caregiverId,
            patientCode = "123456",
            name = "Sr. António",
            age = 78,
            address = "Covilhã",
            phone = "+351 961 234 567"
        ).toUi()
        assertEquals(patientId, patient.id)
        assertEquals("123456", patient.patientCode)
        assertEquals("Sr. António", patient.name)
        assertEquals(78, patient.age)

        val medEntity = MedicationEntity(
            id = medId,
            patientId = patientId,
            name = "Enalapril",
            dosage = "10mg",
            schedules = listOf("08:00", "20:00"),
            currentStock = 3,
            minimumStock = 5,
            isActive = true
        )

        val morningDose = DoseEntity(
            id = DoseEntity.deterministicId(medId, "2026-12-05", "08:00"),
            patientId = patientId,
            medicationId = medId,
            doseDate = "2026-12-05",
            scheduledTime = "08:00",
            taken = true
        )
        val eveningDose = DoseEntity(
            id = DoseEntity.deterministicId(medId, "2026-12-05", "20:00"),
            patientId = patientId,
            medicationId = medId,
            doseDate = "2026-12-05",
            scheduledTime = "20:00",
            taken = true
        )

        val partialMed = medEntity.toUi(listOf(morningDose))
        assertEquals(medId, partialMed.id)
        assertTrue(partialMed.isLowStock)
        assertTrue(partialMed.isActive)
        assertFalse(partialMed.takenToday)
        assertEquals(setOf("08:00"), partialMed.takenSlotsToday)

        val completedMed = medEntity.toUi(listOf(morningDose, eveningDose))
        assertTrue(completedMed.takenToday)
        assertEquals(setOf("08:00", "20:00"), completedMed.takenSlotsToday)

        val appointment = AppointmentEntity(
            id = "550e8400-e29b-41d4-a716-446655440004",
            patientId = patientId,
            specialty = "Cardiologia",
            date = "24/11/2026",
            shortDate = "24 Nov",
            time = "10:30",
            location = "CHUCB",
            notes = "Levar análises"
        ).toUi(LocalDate.of(2026, 11, 20).atStartOfDay())
        assertEquals("24 Nov", appointment.shortDate)
        assertEquals("Levar análises", appointment.notes)
        assertEquals("2026-11-24", parseDateSortKey(appointment.date))
        assertTrue(appointment.isUpcoming)
        assertEquals(LocalDate.of(2026, 11, 24), parseAppointmentDate(appointment.date))

        val expiredAppointment = AppointmentEntity(
            id = "550e8400-e29b-41d4-a716-446655440009",
            patientId = patientId,
            specialty = "Oftalmologia",
            date = "10/11/2026",
            shortDate = "10 Nov",
            time = "09:00",
            location = "Hospital"
        ).toUi(LocalDate.of(2026, 11, 20).atStartOfDay())
        assertFalse(expiredAppointment.isUpcoming)

        // Strict date validation tests
        assertNull(parseAppointmentDate("31/04/2026"))
        assertNull(parseAppointmentDate("29/02/2025"))
        assertEquals(LocalDate.of(2024, 2, 29), parseAppointmentDate("29/02/2024"))

        // Appointment date & time upcoming tests (reference: today 2026-11-20 at 18:00)
        val refTime = LocalDateTime.of(2026, 11, 20, 18, 0)
        val pastToday = AppointmentEntity(
            id = "appt-1",
            patientId = patientId,
            specialty = "Cardiology",
            date = "20/11/2026",
            shortDate = "20 Nov",
            time = "09:00",
            location = "Hospital"
        ).toUi(refTime)
        assertFalse(pastToday.isUpcoming)

        val futureToday = AppointmentEntity(
            id = "appt-2",
            patientId = patientId,
            specialty = "Cardiology",
            date = "20/11/2026",
            shortDate = "20 Nov",
            time = "19:00",
            location = "Hospital"
        ).toUi(refTime)
        assertTrue(futureToday.isUpcoming)

        val tomorrowAppt = AppointmentEntity(
            id = "appt-3",
            patientId = patientId,
            specialty = "Cardiology",
            date = "21/11/2026",
            shortDate = "21 Nov",
            time = "09:00",
            location = "Hospital"
        ).toUi(refTime)
        assertTrue(tomorrowAppt.isUpcoming)

        val bp = BloodPressureEntity(
            id = "550e8400-e29b-41d4-a716-446655440005",
            patientId = patientId,
            recordedLabel = "05 Dez 2026, 09:00",
            systolic = 145,
            diastolic = 92,
            recordedAt = "2026-12-05T09:00:00Z"
        ).toUi()
        assertEquals(BloodPressureStatus.GRADE_1, bp.status)

        val alert = AlertEntity(
            id = "550e8400-e29b-41d4-a716-446655440006",
            patientId = patientId,
            type = "LOW_STOCK",
            title = "Stock baixo",
            description = "Restam 3",
            timeLabel = "Agora",
            resolved = false,
            createdAt = "2026-12-05T09:00:00Z"
        ).toUi()
        assertEquals(AlertType.LOW_STOCK, alert.type)
        assertFalse(alert.resolved)
    }

    @Test
    fun `encrypted session codec preserves UserSession defaults across roundtrip`() = runTest {
        val original = UserSession(
            accessToken = "header.payload.signature",
            refreshToken = "refresh-123",
            expiresIn = 3600L,
            tokenType = "bearer",
            user = null
        )
        val encoded = EncryptedSessionManager.encodeUserSession(original)
        val decoded = EncryptedSessionManager.decodeUserSession(encoded)
        assertEquals(original.accessToken, decoded.accessToken)
        assertEquals(original.refreshToken, decoded.refreshToken)
        assertEquals(original.expiresIn, decoded.expiresIn)
        assertEquals(original.tokenType, decoded.tokenType)

        val out = ByteArrayOutputStream()
        StoredAuthSessionSerializer.writeTo(StoredAuthSession(sessionJson = encoded), out)
        val restored = StoredAuthSessionSerializer.readFrom(ByteArrayInputStream(out.toByteArray()))
        assertEquals(encoded, restored.sessionJson)
    }

    @Test
    fun `resolveActiveSessionRole never drops elderly user unless explicitly signed out`() {
        val offlineFailure = SessionStatus.RefreshFailure(
            RefreshFailureCause.NetworkError(IllegalStateException("offline"))
        )
        val remoteCleared = SessionStatus.NotAuthenticated(isSignOut = false)

        // Dependent patient stays active offline and even if remote session drops unexpectedly
        assertEquals(
            ActiveSessionRole.DEPENDENT_PATIENT,
            resolveActiveSessionRole(
                isExplicitSignOut = false,
                sessionStatus = offlineFailure,
                profileType = null,
                hasPatients = true
            )
        )
        assertEquals(
            ActiveSessionRole.DEPENDENT_PATIENT,
            resolveActiveSessionRole(
                isExplicitSignOut = false,
                sessionStatus = remoteCleared,
                profileType = null,
                hasPatients = true
            )
        )

        // Explicit sign out disconnects cleanly
        assertEquals(
            ActiveSessionRole.DISCONNECTED,
            resolveActiveSessionRole(
                isExplicitSignOut = true,
                sessionStatus = remoteCleared,
                profileType = "CAREGIVER",
                hasPatients = true
            )
        )

        // Cold launch with zero local data stays disconnected
        assertEquals(
            ActiveSessionRole.DISCONNECTED,
            resolveActiveSessionRole(
                isExplicitSignOut = false,
                sessionStatus = remoteCleared,
                profileType = null,
                hasPatients = false
            )
        )
    }

    @Test
    fun `BloodPressureStatus and UiText preserve resource ids without hardcoded ViewModel copy`() {
        assertEquals(R.string.bp_status_low, BloodPressureStatus.LOW.labelRes)
        assertEquals(R.string.bp_status_optimal, BloodPressureStatus.OPTIMAL.labelRes)
        assertEquals(R.string.bp_status_normal, BloodPressureStatus.NORMAL.labelRes)
        assertEquals(R.string.bp_status_high_normal, BloodPressureStatus.HIGH_NORMAL.labelRes)
        assertEquals(R.string.bp_status_grade_1, BloodPressureStatus.GRADE_1.labelRes)
        assertEquals(R.string.bp_status_grade_2, BloodPressureStatus.GRADE_2.labelRes)
        assertEquals(R.string.bp_status_crisis, BloodPressureStatus.GRADE_3_CRISIS.labelRes)

        assertEquals(R.string.bp_status_low, BloodPressureStatus.LOW.patientLabelRes)
        assertEquals(R.string.bp_status_normal, BloodPressureStatus.OPTIMAL.patientLabelRes)
        assertEquals(R.string.bp_status_normal, BloodPressureStatus.NORMAL.patientLabelRes)
        assertEquals(R.string.bp_status_normal, BloodPressureStatus.HIGH_NORMAL.patientLabelRes)
        assertEquals(R.string.bp_status_high, BloodPressureStatus.GRADE_1.patientLabelRes)
        assertEquals(R.string.bp_status_high, BloodPressureStatus.GRADE_2.patientLabelRes)
        assertEquals(R.string.bp_status_high, BloodPressureStatus.GRADE_3_CRISIS.patientLabelRes)

        val resText = UiText.StringResource(R.string.auth_error_invalid_pin_format)
        assertEquals(R.string.auth_error_invalid_pin_format, resText.resId)
        val mismatch = AccountRoleMismatchException(isAccountAutonomous = true)
        assertTrue(mismatch.isAccountAutonomous)
    }

    @Test
    fun `classifyBloodPressure follows ESC ESH 2018 severity order for systolic and diastolic`() {
        assertEquals(BloodPressureStatus.GRADE_3_CRISIS, classifyBloodPressure(185, 95))
        assertEquals(BloodPressureStatus.GRADE_3_CRISIS, classifyBloodPressure(140, 112))
        assertEquals(BloodPressureStatus.GRADE_3_CRISIS, classifyBloodPressure(185, 55))
        assertEquals(BloodPressureStatus.GRADE_2, classifyBloodPressure(165, 95))
        assertEquals(BloodPressureStatus.GRADE_2, classifyBloodPressure(130, 102))
        assertEquals(BloodPressureStatus.GRADE_1, classifyBloodPressure(120, 95))
        assertEquals(BloodPressureStatus.GRADE_1, classifyBloodPressure(150, 80))
        assertEquals(BloodPressureStatus.HIGH_NORMAL, classifyBloodPressure(135, 80))
        assertEquals(BloodPressureStatus.HIGH_NORMAL, classifyBloodPressure(120, 87))
        assertEquals(BloodPressureStatus.LOW, classifyBloodPressure(85, 55))
        assertEquals(BloodPressureStatus.LOW, classifyBloodPressure(115, 55))
        assertEquals(BloodPressureStatus.LOW, classifyBloodPressure(88, 75))
        assertEquals(BloodPressureStatus.OPTIMAL, classifyBloodPressure(115, 75))
        assertEquals(BloodPressureStatus.NORMAL, classifyBloodPressure(125, 78))
        assertEquals(BloodPressureStatus.NORMAL, classifyBloodPressure(118, 82))
    }

    @Test
    fun `due medication window restricts visibility to 30m before until 2h after`() {
        val med = MedicationUi(
            id = "med-window-1",
            patientId = "pat-1",
            name = "Metformina",
            dosage = "500mg",
            schedules = listOf("08:00", "20:00"),
            currentStock = 10,
            minimumStock = 2,
            takenSlotsToday = setOf("08:00")
        )

        // Too early for 20:00 -> 19:29 is 31m early
        assertFalse(isSlotWithinDueWindow("20:00", LocalTime.of(19, 29)))
        assertNull(findCurrentDueMedicationSlot(listOf(med), LocalTime.of(19, 29)))

        // Enters window at 19:30 (30m before) and remains until 22:00 (+2h)
        assertTrue(isSlotWithinDueWindow("20:00", LocalTime.of(19, 30)))
        assertEquals("20:00", findCurrentDueMedicationSlot(listOf(med), LocalTime.of(19, 30))?.slot)
        assertEquals("20:00", findCurrentDueMedicationSlot(listOf(med), LocalTime.of(22, 0))?.slot)

        // Exits window after 2h01m
        assertFalse(isSlotWithinDueWindow("20:00", LocalTime.of(22, 1)))
        assertNull(findCurrentDueMedicationSlot(listOf(med), LocalTime.of(22, 1)))
    }

    @Test
    fun `medication reminder scheduler builds 6 escalation milestones for untaken slots`() {
        val med = MedicationUi(
            id = "med-esc-1",
            patientId = "pat-1",
            name = "Enalapril",
            dosage = "10mg",
            schedules = listOf("14:00", "20:00"),
            currentStock = 12,
            minimumStock = 2,
            takenSlotsToday = setOf("14:00")
        )
        val now = ZonedDateTime.of(LocalDate.of(2026, 12, 11), LocalTime.of(10, 0), ZoneId.of("UTC"))
        val targets = MedicationReminderScheduler.buildUpcomingTargets(listOf(med), now)

        val todayEveningStages = targets
            .filter { it.doseDate == "2026-12-11" && it.slot == "20:00" }
            .map { it.stage }
        assertEquals(MedicationReminderStage.entries.toList(), todayEveningStages)
        assertTrue(targets.none { it.doseDate == "2026-12-11" && it.slot == "14:00" })
    }

    @Test
    fun `AlertEntity toUi preserves nullable GPS coordinates`() {
        val withCoords = AlertEntity(
            id = "alert-gps",
            patientId = "pat-1",
            type = "SOS",
            title = "SOS",
            description = "Help",
            timeLabel = "12:00",
            latitude = 40.2788,
            longitude = -7.5042,
            resolved = false,
            createdAt = "2026-12-11T12:00:00Z"
        ).toUi()
        assertEquals(40.2788, withCoords.latitude ?: 0.0, 0.0001)
        assertEquals(-7.5042, withCoords.longitude ?: 0.0, 0.0001)
    }

    @Test
    fun `due medication window crosses midnight cleanly in both directions`() {
        val lateMed = MedicationUi(
            id = "med-midnight-1",
            patientId = "pat-1",
            name = "Melatonina",
            dosage = "2mg",
            schedules = listOf("23:30"),
            currentStock = 10,
            minimumStock = 2
        )
        val earlySlot = findCurrentDueMedicationSlot(
            listOf(lateMed),
            java.time.LocalDateTime.of(2026, 12, 12, 0, 30)
        )
        assertEquals("23:30", earlySlot?.slot)
        assertEquals(LocalDate.of(2026, 12, 11), earlySlot?.scheduledAt?.toLocalDate())

        val midnightMed = lateMed.copy(schedules = listOf("00:15"))
        val preMidnightSlot = findCurrentDueMedicationSlot(
            listOf(midnightMed),
            java.time.LocalDateTime.of(2026, 12, 11, 23, 50)
        )
        assertEquals("00:15", preMidnightSlot?.slot)
        assertEquals(LocalDate.of(2026, 12, 12), preMidnightSlot?.scheduledAt?.toLocalDate())
    }

    @Test
    fun `reminder scheduler filters MISSED_120M only, renews tomorrow+1, and records dueKeys`() {
        val med = MedicationUi(
            id = "med-ren-1",
            patientId = "pat-1",
            name = "Aspirina",
            dosage = "100mg",
            schedules = listOf("08:00"),
            currentStock = 10,
            minimumStock = 2,
            takenSlotsByDate = mapOf(
                LocalDate.of(2026, 12, 11) to setOf("08:00"),
                LocalDate.of(2026, 12, 12) to setOf("08:00")
            )
        )
        val now = ZonedDateTime.of(LocalDate.of(2026, 12, 11), LocalTime.of(10, 0), ZoneId.of("Europe/Lisbon"))
        val dueKeys = mutableSetOf<String>()
        val targets = MedicationReminderScheduler.buildUpcomingTargets(
            medications = listOf(med),
            now = now,
            dueKeys = dueKeys,
            stages = listOf(MedicationReminderStage.MISSED_120M)
        )

        // Today & tomorrow taken -> schedules tomorrow+1 (2026-12-13) renewal
        assertTrue(targets.any { it.doseDate == "2026-12-13" && it.stage == MedicationReminderStage.MISSED_120M })
        assertTrue(targets.all { it.stage == MedicationReminderStage.MISSED_120M })
        // Yesterday 08:00 + 120m was in the past -> captured in dueKeys
        assertTrue(dueKeys.contains("2026-12-10|08:00|120"))
    }

    @Test
    fun `MoniMedConverters toStringList handles malformed JSON safely`() {
        val converters = pt.ubi.di.pdm.monimed.data.local.MoniMedConverters()
        assertEquals(emptyList<String>(), converters.toStringList("{invalid-json"))
        assertEquals(listOf("08:00", "20:00"), converters.toStringList("[\"08:00\",\"20:00\"]"))
    }
}
