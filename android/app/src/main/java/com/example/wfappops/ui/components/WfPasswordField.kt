package com.example.wfappops.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActionScope
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.wfappops.R
import com.example.wfappops.ui.theme.WfRadius

/** Secure input with the same value/callback contract as the account form. */
@Composable
internal fun WfPasswordField(
    value: String, onValueChange: (String) -> Unit, label: String,
    modifier: Modifier = Modifier, placeholder: String? = null,
    leadingIcon: Int? = null, errorMessage: String? = null, enabled: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default, labelInside: Boolean = false
) {
    val state = rememberTextFieldState(value)
    val currentValue by rememberUpdatedState(value)
    val onChanged by rememberUpdatedState(onValueChange)
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(value) {
        if (state.text.toString() != value) state.setTextAndPlaceCursorAtEnd(value)
    }
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.collect { if (it != currentValue) onChanged(it) }
    }
    val scheme = MaterialTheme.colorScheme
    OutlinedSecureTextField(
        state = state,
        modifier = modifier.fillMaxWidth().semantics { if (labelInside) contentDescription = label },
        enabled = enabled, textStyle = MaterialTheme.typography.bodyLarge,
        placeholder = (if (labelInside) label else placeholder)?.let { { Text(it, style = MaterialTheme.typography.bodyLarge) } },
        leadingIcon = leadingIcon?.let { { Icon(painterResource(it), null, Modifier.size(20.dp)) } },
        trailingIcon = {
            IconButton(onClick = { visible = !visible }, enabled = enabled) {
                Icon(painterResource(if (visible) R.drawable.ic_visibility_off else R.drawable.ic_visibility),
                    stringResource(if (visible) R.string.auth_hide_password else R.string.auth_show_password), Modifier.size(20.dp))
            }
        },
        textObfuscationMode = if (visible) TextObfuscationMode.Visible else TextObfuscationMode.Hidden,
        isError = errorMessage != null,
        supportingText = errorMessage?.let { { Text(it, style = MaterialTheme.typography.bodySmall) } },
        keyboardOptions = keyboardOptions,
        onKeyboardAction = { performDefaultAction ->
            val action = when (keyboardOptions.imeAction) {
                ImeAction.Done -> keyboardActions.onDone
                ImeAction.Go -> keyboardActions.onGo
                ImeAction.Next -> keyboardActions.onNext
                ImeAction.Previous -> keyboardActions.onPrevious
                ImeAction.Search -> keyboardActions.onSearch
                ImeAction.Send -> keyboardActions.onSend
                else -> null
            }
            if (action == null) performDefaultAction() else action.invoke(object : KeyboardActionScope {
                override fun defaultKeyboardAction(imeAction: ImeAction) = performDefaultAction()
            })
        },
        shape = RoundedCornerShape(WfRadius.md),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = scheme.surfaceContainerLowest, unfocusedContainerColor = scheme.surfaceContainerLowest,
            disabledContainerColor = scheme.surfaceContainerLow, errorContainerColor = scheme.surfaceContainerLowest,
            focusedBorderColor = scheme.primary, unfocusedBorderColor = if (labelInside) scheme.outline else scheme.outlineVariant,
            focusedLeadingIconColor = scheme.primary, unfocusedLeadingIconColor = scheme.onSurfaceVariant,
            unfocusedTrailingIconColor = scheme.onSurfaceVariant, focusedTrailingIconColor = scheme.onSurfaceVariant,
            unfocusedPlaceholderColor = scheme.onSurfaceVariant, focusedPlaceholderColor = scheme.onSurfaceVariant
        )
    )
}
