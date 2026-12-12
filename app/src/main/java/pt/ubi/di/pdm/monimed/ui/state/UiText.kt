package pt.ubi.di.pdm.monimed.ui.state

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource

/**
 * Presentation-layer text wrapper allowing ViewModels to emit localization-safe string resources
 * without holding a [android.content.Context] reference.
 */
sealed interface UiText {
    data class StringResource(
        @param:StringRes val resId: Int
    ) : UiText

    @Composable
    fun asString(): String = when (this) {
        is StringResource -> stringResource(resId)
    }
}
