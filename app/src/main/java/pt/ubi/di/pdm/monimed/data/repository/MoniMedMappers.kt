package pt.ubi.di.pdm.monimed.data.repository

import pt.ubi.di.pdm.monimed.data.local.AlertEntity
import pt.ubi.di.pdm.monimed.data.local.AppointmentEntity
import pt.ubi.di.pdm.monimed.data.local.BloodPressureEntity
import pt.ubi.di.pdm.monimed.data.local.DoseEntity
import pt.ubi.di.pdm.monimed.data.local.MedicationEntity
import pt.ubi.di.pdm.monimed.data.local.PatientEntity
import pt.ubi.di.pdm.monimed.ui.state.AlertType
import pt.ubi.di.pdm.monimed.ui.state.AlertUi
import pt.ubi.di.pdm.monimed.ui.state.AppointmentUi
import pt.ubi.di.pdm.monimed.ui.state.BloodPressureUi
import pt.ubi.di.pdm.monimed.ui.state.MedicationUi
import pt.ubi.di.pdm.monimed.ui.state.PatientUi
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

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

internal fun AppointmentEntity.toUi(now: LocalDateTime? = null): AppointmentUi {
    val isUpcoming = if (now == null) {
        false
    } else {
        val parsedDate = parseAppointmentDate(date)
        val parsedTime = parseAppointmentTime(time)
        parsedDate != null && parsedTime != null &&
            parsedDate.atTime(parsedTime) >= now.truncatedTo(ChronoUnit.MINUTES)
    }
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
