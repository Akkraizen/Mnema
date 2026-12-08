package dev.akkraizen.mnema.ui.browser

import androidx.compose.ui.draw.clip
import dev.akkraizen.mnema.ui.components.MnemaDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.akkraizen.mnema.core.browser.PasskeyApproval
import dev.akkraizen.mnema.presentation.browser.BrowserIntent
import dev.akkraizen.mnema.ui.resources.*
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource

@Composable
internal fun PasskeyApprovalDialog(request: PasskeyApproval, onIntent: (BrowserIntent) -> Unit) {
    var selected by remember(request) { mutableIntStateOf(0) }
    val creating = request.kind == PasskeyApproval.Kind.CREATE
    MnemaDialog(
        onDismissRequest = { onIntent(BrowserIntent.DenyPasskey) },
        icon = { Icon(vectorResource(Res.drawable.ic_fingerprint), contentDescription = null) },
        title = { Text(stringResource(if (creating) Res.string.passkey_create_title else Res.string.passkey_sign_in_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (creating) {
                    Text(stringResource(Res.string.passkey_create_text, request.rpId, request.accounts.firstOrNull().orEmpty()))
                } else {
                    Text(stringResource(Res.string.passkey_sign_in_text, request.rpId))
                    Column(Modifier.selectableGroup()) {
                        request.accounts.forEachIndexed { index, account ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).selectable(selected = selected == index, role = Role.RadioButton, onClick = { selected = index }),
                            ) {
                                RadioButton(selected = selected == index, onClick = null)
                                Text(account, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onIntent(BrowserIntent.ApprovePasskey(selected)) }, shapes = ButtonDefaults.shapes(), elevation = null) {
                Text(stringResource(if (creating) Res.string.passkey_create else Res.string.passkey_sign_in))
            }
        },
        dismissButton = { TextButton(onClick = { onIntent(BrowserIntent.DenyPasskey) }, shapes = ButtonDefaults.shapes()) { Text(stringResource(Res.string.passkey_deny)) } },
    )
}
