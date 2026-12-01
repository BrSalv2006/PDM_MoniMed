package pt.ubi.di.pdm.monimed

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import pt.ubi.di.pdm.monimed.ui.MoniMedApp
import pt.ubi.di.pdm.monimed.ui.theme.MoniMedTheme

/**
 * Activity principal da aplicação MoniMed.
 * Inicializa a interface Jetpack Compose (Material 3) e carrega o MoniMedApp.
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()

        setContent {
            MoniMedTheme {
                MoniMedApp()
            }
        }
    }
}
