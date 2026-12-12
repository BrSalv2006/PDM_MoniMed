package pt.ubi.di.pdm.monimed

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import pt.ubi.di.pdm.monimed.data.local.AlertEntity
import pt.ubi.di.pdm.monimed.data.local.AppointmentEntity
import pt.ubi.di.pdm.monimed.data.local.BloodPressureEntity
import pt.ubi.di.pdm.monimed.data.local.DoseEntity
import pt.ubi.di.pdm.monimed.data.local.MedicationEntity
import pt.ubi.di.pdm.monimed.data.local.PatientEntity
import pt.ubi.di.pdm.monimed.data.local.UserProfileEntity
import pt.ubi.di.pdm.monimed.data.sync.MoniMedSyncManager

@RunWith(AndroidJUnit4::class)
class SyncSignOutInstrumentedTest {

    @Test
    fun signOut_clearsAllRoomTablesWithoutQueueingCrudDeletes() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val testDbName = "monimed_signout_test.db"
        val syncManager = MoniMedSyncManager(context, dbName = testDbName)
        try {
            syncManager.ensureDatabaseReady()
            val db = syncManager.roomDb
            db.userProfileDao().upsert(
                UserProfileEntity(
                    id = "caregiver-test",
                    profileType = "CAREGIVER",
                    name = "Maria",
                    phone = "+351912345678",
                    caregiverCode = "123456"
                )
            )
            db.patientDao().upsert(
                PatientEntity(
                    id = "pat-test",
                    caregiverId = "caregiver-test",
                    patientCode = "654321",
                    name = "Sr. Manuel"
                )
            )
            db.medicationDao().upsert(
                MedicationEntity(
                    id = "med-test",
                    patientId = "pat-test",
                    name = "Aspirina",
                    dosage = "100mg"
                )
            )
            db.doseDao().upsert(
                DoseEntity(
                    id = "dose-test",
                    patientId = "pat-test",
                    medicationId = "med-test",
                    doseDate = "2026-12-07",
                    scheduledTime = "08:00"
                )
            )
            db.appointmentDao().upsert(
                AppointmentEntity(
                    id = "appt-test",
                    patientId = "pat-test",
                    specialty = "Cardiologia",
                    date = "10/12/2026",
                    shortDate = "10 Dez",
                    time = "10:00",
                    location = "Hospital"
                )
            )
            db.bloodPressureDao().upsert(
                BloodPressureEntity(
                    id = "bp-test",
                    patientId = "pat-test",
                    recordedLabel = "Hoje",
                    systolic = 120,
                    diastolic = 80,
                    recordedAt = "2026-12-07T08:00:00Z"
                )
            )
            db.alertDao().upsert(
                AlertEntity(
                    id = "alert-test",
                    patientId = "pat-test",
                    type = "SOS",
                    title = "SOS",
                    description = "Teste",
                    timeLabel = "08:00",
                    createdAt = "2026-12-07T08:00:00Z"
                )
            )

            syncManager.signOut()

            assertNull(db.userProfileDao().observeCurrentProfile().first())
            assertTrue(db.patientDao().observeAll().first().isEmpty())
            assertTrue(db.medicationDao().observeAll().first().isEmpty())
            assertTrue(db.doseDao().observeByDate("2026-12-07").first().isEmpty())
            assertTrue(db.appointmentDao().observeAll().first().isEmpty())
            assertTrue(db.bloodPressureDao().observeAll().first().isEmpty())
            assertTrue(db.alertDao().observeAll().first().isEmpty())
            assertFalse(syncManager.hasPendingUploads())
        } finally {
            syncManager.close()
        }
    }
}
