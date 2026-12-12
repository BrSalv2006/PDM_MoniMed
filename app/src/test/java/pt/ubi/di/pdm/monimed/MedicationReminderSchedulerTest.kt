package pt.ubi.di.pdm.monimed

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.ubi.di.pdm.monimed.notifications.MedicationReminderScheduler
import pt.ubi.di.pdm.monimed.ui.state.MedicationReminderStage
import pt.ubi.di.pdm.monimed.ui.state.MedicationUi
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class MedicationReminderSchedulerTest {

    private val zone = ZoneId.of("Europe/Lisbon")

    @Test
    fun `buildUpcomingTargets schedules future stages and collects dueKeys for past stages`() {
        val now = ZonedDateTime.of(2026, 12, 12, 10, 0, 0, 0, zone)
        val med = MedicationUi(
            id = "med-1",
            patientId = "pat-1",
            name = "Metformina",
            dosage = "500mg",
            schedules = listOf("10:15"),
            currentStock = 10,
            minimumStock = 2,
            isActive = true,
            takenSlotsToday = emptySet()
        )
        val dueKeys = mutableSetOf<String>()

        val targets = MedicationReminderScheduler.buildUpcomingTargets(
            medications = listOf(med),
            now = now,
            dueKeys = dueKeys,
            stages = listOf(MedicationReminderStage.BEFORE_30M, MedicationReminderStage.AT_TIME)
        )

        assertTrue("2026-12-12|10:15|-30" in dueKeys)
        assertTrue(targets.any { it.key == "2026-12-12|10:15|0" })
        assertTrue(targets.any { it.key == "2026-12-13|10:15|0" })
    }

    @Test
    fun `buildUpcomingTargets rolls over to tomorrow and day after when today slots are all taken`() {
        val now = ZonedDateTime.of(2026, 12, 12, 7, 0, 0, 0, zone)
        val med = MedicationUi(
            id = "med-1",
            patientId = "pat-1",
            name = "Metformina",
            dosage = "500mg",
            schedules = listOf("08:00"),
            currentStock = 10,
            minimumStock = 2,
            isActive = true,
            takenSlotsToday = setOf("08:00"),
            takenSlotsByDate = mapOf(LocalDate.of(2026, 12, 12) to setOf("08:00"))
        )

        val targets = MedicationReminderScheduler.buildUpcomingTargets(
            medications = listOf(med),
            now = now,
            stages = listOf(MedicationReminderStage.AT_TIME)
        )

        assertEquals(
            listOf("2026-12-13|08:00|0"),
            targets.map { it.key }
        )
    }
}
