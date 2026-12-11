package pt.ubi.di.pdm.monimed.data.local

import androidx.room3.ColumnTypeConverters
import androidx.room3.Database
import androidx.room3.RoomDatabase

@Database(
    entities = [
        UserProfileEntity::class,
        PatientEntity::class,
        MedicationEntity::class,
        DoseEntity::class,
        AppointmentEntity::class,
        BloodPressureEntity::class,
        AlertEntity::class,
    ],
    version = 1,
    exportSchema = true
)
@ColumnTypeConverters(MoniMedConverters::class)
abstract class MoniMedDatabase : RoomDatabase() {
    abstract fun userProfileDao(): UserProfileDao
    abstract fun patientDao(): PatientDao
    abstract fun medicationDao(): MedicationDao
    abstract fun doseDao(): DoseDao
    abstract fun appointmentDao(): AppointmentDao
    abstract fun bloodPressureDao(): BloodPressureDao
    abstract fun alertDao(): AlertDao
}
