package com.androidircx.nulvex.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import kotlin.reflect.KProperty

/** Lets screens keep using `var pin by pinState` while the field itself owns the text. */
internal operator fun TextFieldState.getValue(thisRef: Any?, property: KProperty<*>): String =
    text.toString()

/** Replaces the text and drops undo history, so a cleared PIN cannot be brought back. */
@OptIn(ExperimentalFoundationApi::class)
internal operator fun TextFieldState.setValue(thisRef: Any?, property: KProperty<*>, value: String) {
    setTextAndPlaceCursorAtEnd(value)
    undoState.clearHistory()
}

/**
 * PIN/password input. Every character stays hidden (no "reveal last typed").
 * Hold [state] with `remember`, never `rememberTextFieldState`: the latter would write the
 * secret into the activity's saved instance state.
 */
@Composable
internal fun OutlinedSecretField(
    state: TextFieldState,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    keyboardOptions: KeyboardOptions = KeyboardOptions(
        keyboardType = KeyboardType.Password,
        autoCorrectEnabled = false
    )
) {
    OutlinedSecureTextField(
        state = state,
        modifier = modifier,
        label = { label() },
        textObfuscationMode = TextObfuscationMode.Hidden,
        keyboardOptions = keyboardOptions
    )
}
