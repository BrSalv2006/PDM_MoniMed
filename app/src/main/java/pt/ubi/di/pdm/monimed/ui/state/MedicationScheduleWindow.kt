package pt.ubi.di.pdm.monimed.ui.state

import java.time.Duration
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val TIME_SLOT_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)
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
    val slot: String,
    val medications: List<MedicationUi>
)

/** Parses a `"HH:mm"` schedule token into a [LocalTime], returning `null` if malformed. */
fun parseScheduleSlot(slot: String): LocalTime? =
    runCatching { LocalTime.parse(slot.trim(), TIME_SLOT_FORMATTER) }.getOrNull()

/** Returns `true` when [now] falls within 30 minutes before to 2 hours after [slot]. */
fun isSlotWithinDueWindow(slot: String, now: LocalTime): Boolean {
    val scheduled = parseScheduleSlot(slot) ?: return false
    val deltaMinutes = Duration.between(scheduled, now).toMinutes()
    return deltaMinutes in -DUE_BEFORE_MINUTES..DUE_AFTER_MINUTES
}

/**
 * Picks the earliest pending dose slot currently within the [-30 min, +2h] window,
 * grouping all active medications scheduled and still untaken for that slot.
 */
fun findCurrentDueMedicationSlot(
    medications: List<MedicationUi>,
    now: LocalTime = LocalTime.now()
): DueMedicationSlot? {
    val active = medications.filter { it.isActive }
    val dueSlot = active
        .asSequence()
        .flatMap { med ->
            med.schedules
                .asSequence()
                .filter { slot -> slot !in med.takenSlotsToday && isSlotWithinDueWindow(slot, now) }
        }
        .minWithOrNull(compareBy { parseScheduleSlot(it) ?: LocalTime.MAX })
        ?: return null

    val medsForSlot = active.filter { dueSlot in it.schedules && dueSlot !in it.takenSlotsToday }
    if (medsForSlot.isEmpty()) return null
    return DueMedicationSlot(slot = dueSlot, medications = medsForSlot)
}
