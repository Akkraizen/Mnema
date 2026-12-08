package dev.akkraizen.mnema.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import dev.akkraizen.mnema.ui.input.deleteBackward
import dev.akkraizen.mnema.ui.input.isShiftBackspace
import dev.akkraizen.mnema.ui.input.toChord
import dev.akkraizen.mnema.ui.resources.Res
import dev.akkraizen.mnema.ui.resources.hide
import dev.akkraizen.mnema.ui.resources.show
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun SecretTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    error: String? = null,
    singleLine: Boolean = true,
    imeAction: ImeAction = ImeAction.Next,
    onDone: () -> Unit = {},
    hint: String? = null,
    keyboardType: KeyboardType = KeyboardType.Password,
    visibleTransformation: VisualTransformation = VisualTransformation.None,
) {
    var visible by remember { mutableStateOf(false) }
    var field by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    val current = if (field.text == value) field else TextFieldValue(value, TextRange(value.length))
    val update = { next: TextFieldValue ->
        field = next
        if (next.text != value) onValueChange(next.text)
    }
    val supporting = error ?: hint
    OutlinedTextField(
        value = current,
        onValueChange = update,
        label = { Text(label) },
        modifier = modifier.onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown || !event.toChord().isShiftBackspace()) return@onPreviewKeyEvent false
            update(current.deleteBackward())
            true
        },
        singleLine = singleLine,
        isError = error != null,
        supportingText = supporting?.let { { Text(it) } },
        visualTransformation = if (visible) visibleTransformation else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, autoCorrectEnabled = false, imeAction = imeAction),
        keyboardActions = if (imeAction == ImeAction.Done) KeyboardActions(onDone = { onDone() }) else KeyboardActions.Default,
        trailingIcon = {
            TextButton(onClick = { visible = !visible }, modifier = Modifier.padding(horizontal = 6.dp)) {
                Text(stringResource(if (visible) Res.string.hide else Res.string.show))
            }
        },
    )
}
