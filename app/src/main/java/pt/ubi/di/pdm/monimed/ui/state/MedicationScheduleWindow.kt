package pt.ubi.di.pdm.monimed.ui.state

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import pt.ubi.di.pdm.monimed.data.repository.MoniMedRepositoryContract
import pt.ubi.di.pdm.monimed.data.repository.toUi
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

internal val TIME_SLOT_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)
private const val DUE_BEFORE_MINUTES = 30L
private const val DUE_AFTER_MINUTES = 120L

/** Ordered notification milestones relative to a medication's scheduled intake time. */
enum class MedicationReminderStage(val offsetMinutes: Long) {
    BEFORE_30M(-30L),
    AT_TIME(0L),
    AFTER_30M(30L),
    AFTER_60M(60L),
    AFTER_90M(90L),
    MISSED_120M(120L);

    companion object {
        fun fromOffset(offsetMinutes: Long): MedicationReminderStage? =
            entries.firstOrNull { it.offsetMinutes == offsetMinutes }
    }
}

/** Represents the earliest untaken medication slot currently inside the [-30 min, +2h] window. */
data class DueMedicationSlot(
    val scheduledAt: LocalDateTime,
    val medications: List<MedicationUi>
) {
    val slot: String get() = scheduledAt.format(TIME_SLOT_FORMATTER)
}

/** Parses a `"HH:mm"` schedule token into a [LocalTime], returning `null` if malformed. */
fun parseScheduleSlot(slot: String): LocalTime? =
    runCatching { LocalTime.parse(slot.trim(), TIME_SLOT_FORMATTER) }.getOrNull()

internal fun MoniMedRepositoryContract.observeScheduledMedications(today: LocalDate): Flow<List<MedicationUi>> =
    combine(
        observeMedications(),
        observeDosesByDates(
            listOf(
                today.minusDays(1).toString(),
                today.toString(),
                today.plusDays(1).toString()
            )
        )
    ) { medications, windowDoses ->
        val taken = windowDoses.filter { it.taken }.groupBy { it.medicationId }
        medications.map { med ->
            val doses = taken[med.id].orEmpty()
            med.toUi(doses.filter { it.doseDate == today.toString() }).copy(
                takenSlotsByDate = doses.mapNotNull { row ->
                    runCatching { LocalDate.parse(row.doseDate) }.getOrNull()?.let { it to row.scheduledTime }
                }.groupBy({ it.first }, { it.second })
                    .mapValues { entry -> entry.value.toSet() }
            )
        }
    }

internal fun MedicationUi.isTakenOn(date: LocalDate, slot: String, today: LocalDate): Boolean =
    if (takenSlotsByDate.isEmpty()) date == today && slot in takenSlotsToday
    else slot in takenSlotsByDate[date].orEmpty()

private fun dueTime(slot: String, now: LocalDateTime): LocalDateTime? {
    val time = parseScheduleSlot(slot) ?: return null
    val earliest = now.minusMinutes(DUE_AFTER_MINUTES)
    val latest = now.plusMinutes(DUE_BEFORE_MINUTES)
    val first = earliest.toLocalDate().atTime(time)
    val candidate = if (first < earliest) first.plusDays(1) else first
    return candidate.takeIf { it <= latest }
}

fun isSlotWithinDueWindow(slot: String, now: LocalTime): Boolean =
    dueTime(slot, LocalDate.now().atTime(now)) != null

fun findCurrentDueMedicationSlot(medications: List<MedicationUi>, now: LocalTime): DueMedicationSlot? =
    findCurrentDueMedicationSlot(medications, LocalDate.now().atTime(now))

fun findCurrentDueMedicationSlot(
    medications: List<MedicationUi>,
    now: LocalDateTime = LocalDateTime.now()
): DueMedicationSlot? {
    val active = medications.filter { it.isActive }
    val pending = active.flatMap { med ->
        med.schedules.distinct().mapNotNull { slot ->
            val scheduled = dueTime(slot, now) ?: return@mapNotNull null
            if (med.isTakenOn(scheduled.toLocalDate(), slot, now.toLocalDate())) null
            else scheduled to med
        }
    }
    val earliest = pending.minOfOrNull { it.first } ?: return null
    return DueMedicationSlot(earliest, pending.filter { it.first == earliest }.map { it.second })
}
