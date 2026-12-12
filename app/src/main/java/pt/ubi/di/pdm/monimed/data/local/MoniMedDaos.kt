package pt.ubi.di.pdm.monimed.data.local

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface UserProfileDao {
    @Query("SELECT * FROM user_profiles ORDER BY id ASC LIMIT 1")
    fun observeCurrentProfile(): Flow<UserProfileEntity?>

    @Query("SELECT * FROM user_profiles WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): UserProfileEntity?

    @Upsert
    suspend fun upsert(profile: UserProfileEntity)
}

@Dao
interface PatientDao {
    @Query("SELECT * FROM patients ORDER BY created_at ASC, name ASC")
    fun observeAll(): Flow<List<PatientEntity>>

    @Query("SELECT * FROM patients WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): PatientEntity?

    @Upsert
    suspend fun upsert(patient: PatientEntity)

    @Query("DELETE FROM patients WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface MedicationDao {
    @Query("SELECT * FROM medications ORDER BY name ASC")
    fun observeAll(): Flow<List<MedicationEntity>>

    @Query("SELECT * FROM medications WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): MedicationEntity?

    @Upsert
    suspend fun upsert(medication: MedicationEntity)

    @Query("DELETE FROM medications WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM medications WHERE patient_id = :patientId")
    suspend fun deleteByPatientId(patientId: String)
}

@Dao
interface DoseDao {
    @Query("SELECT * FROM doses WHERE dose_date = :doseDate ORDER BY scheduled_time ASC")
    fun observeByDate(doseDate: String): Flow<List<DoseEntity>>

    @Query("SELECT * FROM doses WHERE dose_date IN (:dates) ORDER BY dose_date ASC, scheduled_time ASC")
    fun observeByDates(dates: List<String>): Flow<List<DoseEntity>>

    @Query("SELECT * FROM doses WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): DoseEntity?

    @Upsert
    suspend fun upsert(dose: DoseEntity)

    @Upsert
    suspend fun upsertAll(doses: List<DoseEntity>)

    @Query("DELETE FROM doses WHERE patient_id = :patientId")
    suspend fun deleteByPatientId(patientId: String)
}

@Dao
interface AppointmentDao {
    @Query("SELECT * FROM appointments")
    fun observeAll(): Flow<List<AppointmentEntity>>

    @Query("SELECT * FROM appointments WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): AppointmentEntity?

    @Upsert
    suspend fun upsert(appointment: AppointmentEntity)

    @Query("DELETE FROM appointments WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM appointments WHERE patient_id = :patientId")
    suspend fun deleteByPatientId(patientId: String)
}

@Dao
interface BloodPressureDao {
    @Query("SELECT * FROM blood_pressure_records ORDER BY recorded_at DESC LIMIT 200")
    fun observeAll(): Flow<List<BloodPressureEntity>>

    @Query("SELECT * FROM blood_pressure_records WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): BloodPressureEntity?

    @Upsert
    suspend fun upsert(record: BloodPressureEntity)

    @Query("DELETE FROM blood_pressure_records WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM blood_pressure_records WHERE patient_id = :patientId")
    suspend fun deleteByPatientId(patientId: String)
}

@Dao
interface AlertDao {
    @Query("SELECT * FROM alerts ORDER BY created_at DESC LIMIT 200")
    fun observeAll(): Flow<List<AlertEntity>>

    @Query("SELECT * FROM alerts WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): AlertEntity?

    @Query("SELECT * FROM alerts WHERE resolved = 0")
    suspend fun getUnresolved(): List<AlertEntity>

    @Upsert
    suspend fun upsert(alert: AlertEntity)

    @Query("UPDATE alerts SET resolved = 1 WHERE id = :id")
    suspend fun markResolved(id: String)

    @Query("DELETE FROM alerts WHERE patient_id = :patientId")
    suspend fun deleteByPatientId(patientId: String)
}
