package pt.ubi.di.pdm.monimed.data.local

import androidx.room3.ColumnInfo
import androidx.room3.ColumnTypeConverter
import androidx.room3.Entity
import androidx.room3.PrimaryKey
import kotlinx.serialization.json.Json
import java.util.UUID

class MoniMedConverters {
    @ColumnTypeConverter
    fun fromStringList(list: List<String>): String = Json.encodeToString(list)

    @ColumnTypeConverter
    fun toStringList(json: String): List<String> =
        if (json.isBlank()) emptyList() else Json.decodeFromString(json)
}

@Entity(tableName = "user_profiles")
data class UserProfileEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "profile_type") val profileType: String,
    val name: String,
    val phone: String,
    @ColumnInfo(name = "sos_phone") val sosPhone: String? = null,
    @ColumnInfo(name = "caregiver_code") val caregiverCode: String? = null,
    @ColumnInfo(name = "photo_uri") val photoUri: String? = null,
    @ColumnInfo(name = "fcm_token") val fcmToken: String? = null,
    @ColumnInfo(name = "fall_detection_enabled") val fallDetectionEnabled: Boolean = true,
    @ColumnInfo(name = "created_at") val createdAt: String = ""
)

@Entity(tableName = "patients")
data class PatientEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "caregiver_id") val caregiverId: String,
    @ColumnInfo(name = "patient_auth_id") val patientAuthId: String? = null,
    @ColumnInfo(name = "patient_code") val patientCode: String? = null,
    val name: String,
    val age: Int = 0,
    val address: String = "",
    val phone: String = "",
    @ColumnInfo(name = "fall_detection_enabled") val fallDetectionEnabled: Boolean = true,
    @ColumnInfo(name = "photo_uri") val photoUri: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: String = ""
)

@Entity(tableName = "medications")
data class MedicationEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "patient_id") val patientId: String,
    val name: String,
    val dosage: String,
    val schedules: List<String> = emptyList(),
    @ColumnInfo(name = "current_stock") val currentStock: Int = 0,
    @ColumnInfo(name = "minimum_stock") val minimumStock: Int = 0,
    @ColumnInfo(name = "photo_uri") val photoUri: String? = null,
    @ColumnInfo(name = "is_active") val isActive: Boolean = true
)

@Entity(tableName = "doses")
data class DoseEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "patient_id") val patientId: String,
    @ColumnInfo(name = "medication_id") val medicationId: String,
    @ColumnInfo(name = "dose_date") val doseDate: String,
    @ColumnInfo(name = "scheduled_time") val scheduledTime: String,
    val taken: Boolean = true,
    @ColumnInfo(name = "taken_at") val takenAt: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: String = ""
) {
    companion object {
        fun deterministicId(medicationId: String, doseDate: String, scheduledTime: String): String =
            UUID.nameUUIDFromBytes("$medicationId|$doseDate|$scheduledTime".toByteArray()).toString()
    }
}

@Entity(tableName = "appointments")
data class AppointmentEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "patient_id") val patientId: String,
    val specialty: String,
    val date: String,
    @ColumnInfo(name = "short_date") val shortDate: String,
    val time: String,
    val location: String,
    val notes: String? = null,
    @ColumnInfo(name = "is_upcoming") val isUpcoming: Boolean = true
)

@Entity(tableName = "blood_pressure_records")
data class BloodPressureEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "patient_id") val patientId: String,
    @ColumnInfo(name = "recorded_label") val recordedLabel: String,
    val systolic: Int,
    val diastolic: Int,
    @ColumnInfo(name = "recorded_at") val recordedAt: String
)

@Entity(tableName = "alerts")
data class AlertEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "patient_id") val patientId: String,
    val type: String,
    val title: String,
    val description: String,
    @ColumnInfo(name = "time_label") val timeLabel: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val resolved: Boolean = false,
    @ColumnInfo(name = "created_at") val createdAt: String
)
