package pt.ubi.di.pdm.monimed

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import pt.ubi.di.pdm.monimed.ui.MoniMedApp
import pt.ubi.di.pdm.monimed.ui.theme.MoniMedTheme
import pt.ubi.di.pdm.monimed.ui.viewmodel.MoniMedViewModel

/**
 * Main Activity for the MoniMed application.
 * Holds the system splash screen until local session restoration completes, then hosts [MoniMedApp].
 */
class MainActivity : ComponentActivity() {

    private val viewModel: MoniMedViewModel by viewModels { MoniMedViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)

        splashScreen.setKeepOnScreenCondition { viewModel.isSessionInitializing.value }
        enableEdgeToEdge()

        setContent {
            MoniMedTheme {
                MoniMedApp(viewModel = viewModel)
            }
        }
    }
}
