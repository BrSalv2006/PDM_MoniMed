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

        composeRule.onNodeWithContentDescription("Data: Selecionar data")
            .assertIsDisplayed()
            .performClick()
        composeRule.onNodeWithText("Confirmar")
            .assertIsDisplayed()
            .performClick()

        composeRule.onNodeWithContentDescription("Horário: Selecionar hora no relógio")
            .assertIsDisplayed()
            .performClick()
        composeRule.onNodeWithText("Selecionar hora da consulta").assertIsDisplayed()
        composeRule.onNodeWithText("Confirmar")
            .assertIsDisplayed()
            .performClick()

        composeRule.onNodeWithContentDescription("Horário: 10:00").assertIsDisplayed()
    }

    @Test
    fun dependentPatientHome_signOutIsHiddenBehindCaregiverPinGate() {
        var signedOut = false
        composeRule.setContent {
            MoniMedTheme {
                PatientHomeScreen(
                    patientName = "Sr. João",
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

        composeRule.onNodeWithContentDescription("Terminar Sessão").assertDoesNotExist()

        composeRule.onNodeWithText("Olá, Sr. João")
            .performTouchInput { longClick() }
        composeRule.onNodeWithText("Área do Cuidador").assertIsDisplayed()

        composeRule.onNodeWithText("Ex: 482910").performTextInput("000000")
        composeRule.onNodeWithText("Desvincular").performClick()
        composeRule.onNodeWithText("PIN inválido. Verifique o código de 6 dígitos no telemóvel do cuidador.")
            .assertIsDisplayed()
        assertFalse(signedOut)

        composeRule.onNodeWithText("Cancelar").performClick()
        composeRule.onNodeWithText("Olá, Sr. João")
            .performTouchInput { longClick() }
        composeRule.onNodeWithText("Ex: 482910").performTextInput("482910")
        composeRule.onNodeWithText("Desvincular").performClick()

        composeRule.onNodeWithText("Mudar de conta?").assertIsDisplayed()
        composeRule.onNodeWithText("Sair mesmo assim")
            .assertIsDisplayed()
            .performClick()

        assertTrue(signedOut)
    }

    @Test
    fun caregiverPatients_deleteButtonRequiresConfirmationDialog() {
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

        composeRule.onNodeWithContentDescription("Remover utente").performClick()
        composeRule.onNodeWithText("Remover utente?").assertIsDisplayed()
        assertEquals(null, deletedPatientId)

        composeRule.onNodeWithText("Remover").performClick()
        assertEquals(patient.id, deletedPatientId)
    }
}
