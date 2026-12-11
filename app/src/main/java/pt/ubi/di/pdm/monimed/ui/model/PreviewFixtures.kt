package pt.ubi.di.pdm.monimed.ui.model

import pt.ubi.di.pdm.monimed.ui.state.AlertType
import pt.ubi.di.pdm.monimed.ui.state.AlertUi
import pt.ubi.di.pdm.monimed.ui.state.AppointmentUi
import pt.ubi.di.pdm.monimed.ui.state.BloodPressureUi
import pt.ubi.di.pdm.monimed.ui.state.CaregiverSettingsUi
import pt.ubi.di.pdm.monimed.ui.state.MedicationUi
import pt.ubi.di.pdm.monimed.ui.state.PatientUi

/**
 * Sample fixtures exclusively for Jetpack Compose @Preview annotations.
 * Display strings stay in European Portuguese (PT-PT).
 */
object PreviewFixtures {

    private const val PATIENT_1_ID = "00000000-0000-4000-8000-000000000001"
    private const val PATIENT_2_ID = "00000000-0000-4000-8000-000000000002"

    val caregiverSettings = CaregiverSettingsUi(
        caregiverName = "Joana Silva",
        caregiverPhone = "912 345 678",
        caregiverCode = "482910",
        fallDetectionEnabled = true
    )

    val patients = listOf(
        PatientUi(
            id = PATIENT_1_ID,
            name = "Sr. Manuel Silva",
            age = 78,
            address = "Rua das Flores, 42, Covilhã",
            phone = "961 234 567",
            patientCode = "112233"
        ),
        PatientUi(
            id = PATIENT_2_ID,
            name = "D. Maria Costa",
            age = 82,
            address = "Av. da Liberdade, 15, Fundão",
            phone = "934 567 890",
            patientCode = "445566"
        )
    )

    val medications = listOf(
        MedicationUi(
            id = "00000000-0000-4000-8000-000000000101",
            patientId = PATIENT_1_ID,
            name = "Paracetamol 1g",
            dosage = "1 comp.",
            schedules = listOf("08:00", "20:00"),
            currentStock = 4,
            minimumStock = 5,
            takenToday = true
        ),
        MedicationUi(
            id = "00000000-0000-4000-8000-000000000102",
            patientId = PATIENT_1_ID,
            name = "Brufen 400mg",
            dosage = "1 comp.",
            schedules = listOf("12:00"),
            currentStock = 18,
            minimumStock = 4,
            takenToday = false
        ),
        MedicationUi(
            id = "00000000-0000-4000-8000-000000000103",
            patientId = PATIENT_2_ID,
            name = "Lisinopril 20mg",
            dosage = "1 comp.",
            schedules = listOf("08:00"),
            currentStock = 22,
            minimumStock = 6,
            takenToday = false
        ),
        MedicationUi(
            id = "00000000-0000-4000-8000-000000000104",
            patientId = PATIENT_2_ID,
            name = "Metformina 850mg",
            dosage = "1 comp.",
            schedules = listOf("13:00", "20:00"),
            currentStock = 10,
            minimumStock = 5,
            takenToday = true
        ),
        MedicationUi(
            id = "00000000-0000-4000-8000-000000000105",
            patientId = PATIENT_1_ID,
            name = "Sinvastatina 20mg",
            dosage = "1 comp.",
            schedules = listOf("22:00"),
            currentStock = 3,
            minimumStock = 5,
            takenToday = false
        )
    )

    val appointments = listOf(
        AppointmentUi(
            id = "00000000-0000-4000-8000-000000000201",
            patientId = PATIENT_1_ID,
            specialty = "Cardiologia",
            date = "24/11/2026",
            shortDate = "24 Nov",
            time = "10:30",
            location = "Centro Hospitalar Cova da Beira",
            isUpcoming = true
        ),
        AppointmentUi(
            id = "00000000-0000-4000-8000-000000000202",
            patientId = PATIENT_2_ID,
            specialty = "Medicina Geral",
            date = "02/12/2026",
            shortDate = "02 Dez",
            time = "15:00",
            location = "Centro de Saúde do Fundão",
            isUpcoming = true
        )
    )

    val bloodPressureRecords = listOf(
        BloodPressureUi(
            id = "00000000-0000-4000-8000-000000000301",
            patientId = PATIENT_1_ID,
            recordedLabel = "20 Nov 2026, 09:15",
            systolic = 128,
            diastolic = 82
        ),
        BloodPressureUi(
            id = "00000000-0000-4000-8000-000000000302",
            patientId = PATIENT_2_ID,
            recordedLabel = "20 Nov 2026, 08:30",
            systolic = 142,
            diastolic = 90
        ),
        BloodPressureUi(
            id = "00000000-0000-4000-8000-000000000303",
            patientId = PATIENT_1_ID,
            recordedLabel = "19 Nov 2026, 21:00",
            systolic = 124,
            diastolic = 78
        )
    )

    val alerts = listOf(
        AlertUi(
            id = "00000000-0000-4000-8000-000000000401",
            patientId = PATIENT_1_ID,
            type = AlertType.LOW_STOCK,
            title = "Stock baixo: Paracetamol 1g",
            description = "Sr. Manuel Silva · restam 4 comprimidos",
            timeLabel = "Há 15 min"
        ),
        AlertUi(
            id = "00000000-0000-4000-8000-000000000402",
            patientId = PATIENT_2_ID,
            type = AlertType.MISSED_DOSE,
            title = "Toma em atraso: Lisinopril 20mg",
            description = "D. Maria Costa · prevista para as 08:00",
            timeLabel = "Há 1 hora"
        )
    )
}
