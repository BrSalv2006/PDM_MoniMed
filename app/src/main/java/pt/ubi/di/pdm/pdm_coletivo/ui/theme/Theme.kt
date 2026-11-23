package pt.ubi.di.pdm.pdm_coletivo.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val LightColorScheme = lightColorScheme(
    primary = MoniMedBlue,
    onPrimary = Color.White,
    primaryContainer = MoniMedBlueLight,
    onPrimaryContainer = MoniMedBlueDark,
    secondary = MoniMedSky,
    onSecondary = Color.White,
    secondaryContainer = MoniMedSkyLight,
    onSecondaryContainer = MoniMedSkyDark,
    error = SosRed,
    onError = Color.White,
    errorContainer = SosRedBg,
    onErrorContainer = SosRedDark,
    background = ScreenBackgroundLight,
    onBackground = TextPrimaryLight,
    surface = CardSurfaceLight,
    onSurface = TextPrimaryLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = TextSecondaryLight,
    outline = OutlineLight
)

private val DarkColorScheme = darkColorScheme(
    primary = MoniMedBlueBright,
    onPrimary = Color(0xFF002F65),
    primaryContainer = Color(0xFF0D3B66),
    onPrimaryContainer = Color(0xFFD0E4FF),
    secondary = Color(0xFF81D4FA),
    onSecondary = Color(0xFF00354A),
    secondaryContainer = MoniMedSkyDark,
    onSecondaryContainer = Color(0xFFC5EBFF),
    error = SosRedDarkText,
    onError = Color(0xFF690005),
    errorContainer = SosRedDarkBg,
    onErrorContainer = Color(0xFFFFDAD6),
    background = ScreenBackgroundDark,
    onBackground = TextPrimaryDark,
    surface = CardSurfaceDark,
    onSurface = TextPrimaryDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = TextSecondaryDark,
    outline = OutlineDark
)

@Composable
fun MoniMedTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val view = LocalView.current

    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val insetsController = WindowCompat.getInsetsController(window, view)
                insetsController.isAppearanceLightStatusBars = !darkTheme
                insetsController.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
