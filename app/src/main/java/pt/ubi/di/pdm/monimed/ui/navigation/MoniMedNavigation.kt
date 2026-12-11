package pt.ubi.di.pdm.monimed.ui.navigation

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith

/**
 * Shared Navigation 3 horizontal slide transitions across app root and caregiver flows.
 */
object MoniMedNavTransitions {
    private const val DURATION_MS = 260

    fun forward(): ContentTransform =
        slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(DURATION_MS)) togetherWith
            slideOutHorizontally(targetOffsetX = { -it / 3 }, animationSpec = tween(DURATION_MS))

    fun pop(): ContentTransform =
        slideInHorizontally(initialOffsetX = { -it / 3 }, animationSpec = tween(DURATION_MS)) togetherWith
            slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(DURATION_MS))
}
