package dev.akkraizen.mnema.ui.settings

import dev.akkraizen.mnema.ui.components.MnemaDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import dev.akkraizen.mnema.core.ssh.SshSignApproval
import dev.akkraizen.mnema.ui.resources.*
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource

@Composable
internal fun SshApprovalDialog(request: SshSignApproval, onApprove: () -> Unit, onDeny: () -> Unit) {
    MnemaDialog(
        onDismissRequest = onDeny,
        icon = { Icon(vectorResource(Res.drawable.ic_key_vertical), contentDescription = null) },
        title = { Text(stringResource(Res.string.ssh_agent_approve_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(Res.string.ssh_agent_approve_text, request.title))
                request.user?.let { Text(stringResource(Res.string.ssh_agent_approve_user, it)) }
                Text(request.fingerprint, fontFamily = FontFamily.Monospace)
            }
        },
        confirmButton = { Button(onClick = onApprove, shapes = ButtonDefaults.shapes(), elevation = null) { Text(stringResource(Res.string.ssh_agent_approve)) } },
        dismissButton = { TextButton(onClick = onDeny, shapes = ButtonDefaults.shapes()) { Text(stringResource(Res.string.ssh_agent_deny)) } },
    )
}
