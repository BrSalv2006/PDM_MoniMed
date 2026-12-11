package pt.ubi.di.pdm.monimed

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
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

        val res = InstrumentationRegistry.getInstrumentation().targetContext.resources
        composeRule.onNodeWithText(res.getString(R.string.app_name)).assertIsDisplayed()
        composeRule.onNodeWithText(res.getString(R.string.role_dependent_title)).assertIsDisplayed()
        composeRule.onNodeWithText(res.getString(R.string.role_autonomous_title)).assertIsDisplayed()
        composeRule.onNodeWithText(res.getString(R.string.role_caregiver_title))
            .assertIsDisplayed()
            .performClick()

        assertTrue(caregiverSelected)
    }
}
