package pt.ubi.di.pdm.monimed.ui.state

import androidx.annotation.StringRes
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
    val photoUri: String? = null
)

data class MedicationUi(
    val id: String,
    val patientId: String,
    val name: String,
    val dosage: String,
    val schedules: List<String>,
    val currentStock: Int,
    val minimumStock: Int,
    val photoUri: String? = null,
    val isActive: Boolean = true,
    val takenToday: Boolean = false,
    val takenSlotsToday: Set<String> = emptySet()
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

enum class BloodPressureStatus(@param:StringRes val labelRes: Int) {
    LOW(R.string.bp_status_low),
    NORMAL(R.string.bp_status_normal),
    ELEVATED(R.string.bp_status_elevated),
    HIGH(R.string.bp_status_high)
}

data class BloodPressureUi(
    val id: String,
    val patientId: String,
    val recordedLabel: String, // e.g. "20 Nov 2026, 09:15"
    val systolic: Int,
    val diastolic: Int
) {
    val status: BloodPressureStatus
        get() = when {
            systolic < 90 || diastolic < 60 -> BloodPressureStatus.LOW
            systolic >= 140 || diastolic >= 90 -> BloodPressureStatus.HIGH
            systolic >= 130 || diastolic >= 85 -> BloodPressureStatus.ELEVATED
            else -> BloodPressureStatus.NORMAL
        }
}

enum class AlertType {
    LOW_STOCK,
    MISSED_DOSE,
    SOS
}

data class AlertUi(
    val id: String,
    val patientId: String,
    val type: AlertType,
    val title: String,
    val description: String,
    val timeLabel: String,
    val resolved: Boolean = false
)

data class CaregiverSettingsUi(
    val caregiverName: String,
    val caregiverPhone: String,
    val caregiverCode: String,
    val fallDetectionEnabled: Boolean,
    val photoUri: String? = null
) {
    val formattedCode: String
        get() = if (caregiverCode.length == 6) {
            "${caregiverCode.substring(0, 3)} ${caregiverCode.substring(3, 6)}"
        } else {
            caregiverCode
        }
}

data class AutonomousProfileUi(
    val name: String,
    val phone: String,
    val sosPhone: String,
    val fallDetectionEnabled: Boolean = true,
    val photoUri: String? = null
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
    val isRegistration: Boolean,
    val name: String = "",
    val sosPhone: String = ""
)

data class AuthUiState(
    val isLoading: Boolean = false,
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
    val alerts: List<AlertUi>
)
