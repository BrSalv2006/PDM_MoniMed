package pt.ubi.di.pdm.monimed.ui.state

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource

sealed interface UiText {
    data class StringResource(
        @param:StringRes val resId: Int
    ) : UiText

    @Composable
    fun asString(): String = when (this) {
        is StringResource -> stringResource(resId)
    }
}
