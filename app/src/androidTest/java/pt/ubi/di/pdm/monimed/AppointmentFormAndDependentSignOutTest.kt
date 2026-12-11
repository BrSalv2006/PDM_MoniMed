package pt.ubi.di.pdm.monimed

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import pt.ubi.di.pdm.monimed.ui.model.PreviewFixtures
import pt.ubi.di.pdm.monimed.ui.screens.caregiver.CaregiverPatientsScreen
import pt.ubi.di.pdm.monimed.ui.screens.common.AppointmentFormScreen
import pt.ubi.di.pdm.monimed.ui.screens.patient.PatientHomeScreen
import pt.ubi.di.pdm.monimed.ui.screens.patient.PatientMedicationsScreen
import pt.ubi.di.pdm.monimed.ui.state.MedicationUi
import pt.ubi.di.pdm.monimed.ui.state.PatientSummaryUi
import pt.ubi.di.pdm.monimed.ui.theme.MoniMedTheme

@RunWith(AndroidJUnit4::class)
class AppointmentFormAndDependentSignOutTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun appointmentForm_dateAndTimePickersOpenAndPopulateValues() {
        composeRule.setContent {
            MoniMedTheme {
                AppointmentFormScreen(
                    patients = PreviewFixtures.patients,
                    showPatientSelector = true,
                    onSave = { _, _, _, _, _, _ -> },
                    onNavigateBack = {}
                )
            }
        }

        val res = InstrumentationRegistry.getInstrumentation().targetContext.resources
        composeRule.onNodeWithContentDescription(
            res.getString(
                R.string.appointment_form_picker_value_cd,
                res.getString(R.string.appointment_form_date_label),
                res.getString(R.string.appointment_form_date_placeholder)
            )
        )
            .assertIsDisplayed()
            .performClick()
        composeRule.onNodeWithText(res.getString(R.string.action_confirm))
            .assertIsDisplayed()
            .performClick()

        composeRule.onNodeWithContentDescription(
            res.getString(
                R.string.appointment_form_picker_value_cd,
                res.getString(R.string.appointment_form_time_label),
                res.getString(R.string.appointment_form_time_placeholder)
            )
        )
            .assertIsDisplayed()
            .performClick()
        composeRule.onNodeWithText(res.getString(R.string.appointment_form_select_time)).assertIsDisplayed()
        composeRule.onNodeWithText(res.getString(R.string.action_confirm))
            .assertIsDisplayed()
            .performClick()

        composeRule.onNodeWithContentDescription(
            res.getString(
                R.string.appointment_form_picker_value_cd,
                res.getString(R.string.appointment_form_time_label),
                "10:00"
            )
        ).assertIsDisplayed()
    }

    @Test
    fun dependentPatientHome_signOutIsHiddenBehindCaregiverPinGate() {
        val res = InstrumentationRegistry.getInstrumentation().targetContext.resources
        val patientName = PreviewFixtures.patients.first().name
        val greeting = res.getString(R.string.label_greeting, patientName)
        var signedOut = false
        composeRule.setContent {
            MoniMedTheme {
                PatientHomeScreen(
                    patientName = patientName,
                    isAutonomous = false,
                    dependentPairingCode = "482910",
                    medications = emptyList(),
                    nextAppointment = null,
                    latestBloodPressure = null,
                    onOpenMedications = {},
                    onMarkNextDoseGroup = { _, _ -> },
                    onOpenBloodPressure = {},
                    onOpenAppointments = {},
                    onOpenSos = {},
                    onSignOut = { signedOut = true }
                )
            }
        }

        composeRule.onNodeWithContentDescription(res.getString(R.string.settings_sign_out_button))
            .assertDoesNotExist()

        composeRule.onNodeWithText(greeting)
            .performTouchInput { longClick() }
        composeRule.onNodeWithText(res.getString(R.string.dependent_caregiver_unlock_title))
            .assertIsDisplayed()

        composeRule.onNodeWithText(res.getString(R.string.pin_input_placeholder))
            .performTextInput("000000")
        composeRule.onNodeWithText(res.getString(R.string.dependent_caregiver_unlock_confirm))
            .performClick()
        composeRule.onNodeWithText(res.getString(R.string.dependent_caregiver_unlock_invalid_pin))
            .assertIsDisplayed()
        assertFalse(signedOut)

        composeRule.onNodeWithText(res.getString(R.string.action_cancel)).performClick()
        composeRule.onNodeWithText(greeting)
            .performTouchInput { longClick() }
        composeRule.onNodeWithText(res.getString(R.string.pin_input_placeholder))
            .performTextInput("482910")
        composeRule.onNodeWithText(res.getString(R.string.dependent_caregiver_unlock_confirm))
            .performClick()

        composeRule.onNodeWithText(res.getString(R.string.patient_switch_account_title))
            .assertIsDisplayed()
        composeRule.onNodeWithText(res.getString(R.string.patient_switch_account_confirm_button))
            .assertIsDisplayed()
            .performClick()

        assertTrue(signedOut)
    }

    @Test
    fun caregiverPatients_deleteButtonRequiresConfirmationDialog() {
        val res = InstrumentationRegistry.getInstrumentation().targetContext.resources
        var deletedPatientId: String? = null
        val patient = PreviewFixtures.patients.first()
        composeRule.setContent {
            MoniMedTheme {
                CaregiverPatientsScreen(
                    patientSummaries = listOf(PatientSummaryUi(patient, totalMedications = 1, totalAlerts = 0)),
                    onAddPatient = {},
                    onEditPatient = {},
                    onDeletePatient = { deletedPatientId = it },
                    onResetPatientCode = {}
                )
            }
        }

        composeRule.onNodeWithContentDescription(res.getString(R.string.patients_remove_cd)).performClick()
        composeRule.onNodeWithText(res.getString(R.string.patients_delete_dialog_title)).assertIsDisplayed()
        assertEquals(null, deletedPatientId)

        composeRule.onNodeWithText(res.getString(R.string.patients_delete_confirm_button)).performClick()
        assertEquals(patient.id, deletedPatientId)
    }

    @Test
    fun patientMedications_multiScheduleTogglesSingleSlotAtATime() {
        val res = InstrumentationRegistry.getInstrumentation().targetContext.resources
        var clickedSlot: String? = null
        val med = MedicationUi(
            id = "med-test-1",
            patientId = "pat-1",
            name = "Metformina",
            dosage = "500mg",
            schedules = listOf("08:00", "20:00"),
            currentStock = 10,
            minimumStock = 2,
            takenToday = false,
            takenSlotsToday = emptySet()
        )
        composeRule.setContent {
            MoniMedTheme {
                PatientMedicationsScreen(
                    medications = listOf(med),
                    onToggleTaken = { _, slot -> clickedSlot = slot },
                    onOpenSos = {},
                    onNavigateBack = {}
                )
            }
        }

        composeRule.onNodeWithContentDescription(res.getString(R.string.patient_meds_slot_pending_cd, "20:00"))
            .assertIsDisplayed()
        composeRule.onNodeWithText(res.getString(R.string.patient_meds_mark_slot_taken, "08:00"))
            .assertIsDisplayed()
            .performClick()

        assertEquals("08:00", clickedSlot)
    }
}
