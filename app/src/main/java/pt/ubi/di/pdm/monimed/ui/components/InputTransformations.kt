package pt.ubi.di.pdm.monimed.ui.components

import androidx.compose.foundation.text.input.InputTransformation

fun digitsOnlyTransformation(maxLength: Int = Int.MAX_VALUE): InputTransformation =
    InputTransformation {
        val current = asCharSequence()
        if (current.length > maxLength || current.any { !it.isDigit() }) {
            val filtered = current.filter { it.isDigit() }.take(maxLength)
            replace(0, length, filtered)
        }
    }
