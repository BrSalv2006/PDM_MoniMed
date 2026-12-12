package pt.ubi.di.pdm.monimed.ui.state

import androidx.annotation.StringRes
import java.time.LocalDate
import pt.ubi.di.pdm.monimed.R

/**
 * UI models decoupled from Room 3 persistence, aligned with the 3 MoniMed user flows.
 */

data class PatientUi(
    val id: String,
    val name: String,
    val age: Int,
    val address: String,
    val phone: String,
    val patientCode: String? = null,
    val fallDetectionEnabled: Boolean = true,
    val caregiverId: String = ""
)

data class MedicationUi(
    val id: String,
    val patientId: String,
    val name: String,
    val dosage: String,
    val schedules: List<String>,
    val currentStock: Int,
    val minimumStock: Int,
    val isActive: Boolean = true,
    val takenToday: Boolean = false,
    val takenSlotsToday: Set<String> = emptySet(),
    val takenSlotsByDate: Map<LocalDate, Set<String>> = emptyMap()
) {
    val isLowStock: Boolean
        get() = currentStock <= minimumStock

    val formattedSchedules: String
        get() = schedules.joinToString(", ")
}

data class AppointmentUi(
    val id: String,
    val patientId: String,
    val specialty: String,
    val date: String,       // e.g. "24/11/2026"
    val shortDate: String,  // e.g. "24 Nov"
    val time: String,       // e.g. "10:30"
    val location: String,
    val notes: String? = null,
    val isUpcoming: Boolean = true
)

enum class BloodPressureStatus(
    @param:StringRes val labelRes: Int,
    @param:StringRes val patientLabelRes: Int
) {
    LOW(R.string.bp_status_low, R.string.bp_status_low),
    OPTIMAL(R.string.bp_status_optimal, R.string.bp_status_normal),
    NORMAL(R.string.bp_status_normal, R.string.bp_status_normal),
    HIGH_NORMAL(R.string.bp_status_high_normal, R.string.bp_status_normal),
    GRADE_1(R.string.bp_status_grade_1, R.string.bp_status_high),
    GRADE_2(R.string.bp_status_grade_2, R.string.bp_status_high),
    GRADE_3_CRISIS(R.string.bp_status_crisis, R.string.bp_status_high)
}

/**
 * Classifies office blood pressure according to the ESC/ESH 2018 guidelines
 * (plus clinical hypotension), evaluating highest severity first across both values.
 */
fun classifyBloodPressure(systolic: Int, diastolic: Int): BloodPressureStatus = when {
    systolic >= 180 || diastolic >= 110 -> BloodPressureStatus.GRADE_3_CRISIS
    systolic >= 160 || diastolic >= 100 -> BloodPressureStatus.GRADE_2
    systolic >= 140 || diastolic >= 90 -> BloodPressureStatus.GRADE_1
    systolic >= 130 || diastolic >= 85 -> BloodPressureStatus.HIGH_NORMAL
    systolic < 90 || diastolic < 60 -> BloodPressureStatus.LOW
    systolic < 120 && diastolic < 80 -> BloodPressureStatus.OPTIMAL
    else -> BloodPressureStatus.NORMAL
}

data class BloodPressureReading(
    val systolic: Int,
    val diastolic: Int
)

fun isValidBloodPressureReading(systolic: Int?, diastolic: Int?): Boolean =
    systolic != null &&
        diastolic != null &&
        systolic in 40..280 &&
        diastolic in 30..200 &&
        systolic > diastolic

data class BloodPressureUi(
    val id: String,
    val patientId: String,
    val recordedLabel: String, // e.g. "20 Nov 2026, 09:15"
    val systolic: Int,
    val diastolic: Int
) {
    val status: BloodPressureStatus
        get() = classifyBloodPressure(systolic, diastolic)
}

enum class AlertType {
    LOW_STOCK,
    MISSED_DOSE,
    SOS,
    BP_CRISIS
}

data class AlertUi(
    val id: String,
    val patientId: String,
    val type: AlertType,
    val title: String,
    val description: String,
    val timeLabel: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val resolved: Boolean = false
)

data class CaregiverSettingsUi(
    val caregiverName: String,
    val caregiverPhone: String,
    val caregiverCode: String,
    val fallDetectionEnabled: Boolean
) {
    val formattedCode: String
        get() = if (caregiverCode.length == 6 && caregiverCode.all { it.isDigit() }) {
            "${caregiverCode.substring(0, 3)} ${caregiverCode.substring(3, 6)}"
        } else {
            ""
        }
}

data class AutonomousProfileUi(
    val name: String,
    val phone: String,
    val sosPhone: String,
    val fallDetectionEnabled: Boolean = true
)

enum class ActiveSessionRole {
    DISCONNECTED,
    DEPENDENT_PATIENT,
    AUTONOMOUS_PATIENT,
    CAREGIVER
}

data class PendingOtpChallenge(
    val phoneE164: String,
    val isAutonomous: Boolean,
    val name: String = "",
    val sosPhone: String = ""
)

data class AuthUiState(
    val isLoading: Boolean = false,
    val isVerifyingOtp: Boolean = false,
    val isResendingOtp: Boolean = false,
    val errorMessage: UiText? = null,
    val infoMessage: UiText? = null,
    val pendingOtp: PendingOtpChallenge? = null
)

data class PatientSummaryUi(
    val patient: PatientUi,
    val totalMedications: Int,
    val totalAlerts: Int
)

data class CaregiverDashboardUiState(
    val caregiverName: String,
    val totalPatients: Int,
    val dosesCompletedToday: Int,
    val totalDosesToday: Int,
    val nextDoseMedication: MedicationUi?,
    val lowStockMedicationCount: Int,
    val nextAppointment: AppointmentUi?,
    val latestBloodPressure: BloodPressureUi?,
    val recentBloodPressures: List<BloodPressureUi> = emptyList(),
    val alerts: List<AlertUi>,
    val nextDoseSlot: String? = null,
    val nextDosePatientName: String? = null,
    val nextAppointmentPatientName: String? = null,
    val latestBloodPressurePatientName: String? = null
)
