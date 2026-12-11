package pt.ubi.di.pdm.monimed

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import pt.ubi.di.pdm.monimed.ui.screens.auth.RoleSelectionScreen
import pt.ubi.di.pdm.monimed.ui.theme.MoniMedTheme

@RunWith(AndroidJUnit4::class)
class ExampleInstrumentedTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun roleSelection_displaysAllThreeFlowsAndDispatchesCaregiverClick() {
        var caregiverSelected = false
        composeRule.setContent {
            MoniMedTheme {
                RoleSelectionScreen(
                    onSelectDependentPatient = {},
                    onSelectAutonomousPatient = {},
                    onSelectCaregiver = { caregiverSelected = true }
                )
            }
        }

        composeRule.onNodeWithText("MoniMed").assertIsDisplayed()
        composeRule.onNodeWithText("Utente Dependente").assertIsDisplayed()
        composeRule.onNodeWithText("Utente Autónomo").assertIsDisplayed()
        composeRule.onNodeWithText("Cuidador / Familiar")
            .assertIsDisplayed()
            .performClick()

        assertTrue(caregiverSelected)
    }
}
