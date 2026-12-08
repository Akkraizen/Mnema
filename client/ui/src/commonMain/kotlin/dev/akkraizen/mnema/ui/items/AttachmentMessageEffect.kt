package dev.akkraizen.mnema.ui.items

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import dev.akkraizen.mnema.presentation.items.AttachmentIntent
import dev.akkraizen.mnema.presentation.items.AttachmentMessage
import dev.akkraizen.mnema.ui.components.MessageEffect
import dev.akkraizen.mnema.ui.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun AttachmentMessageEffect(message: AttachmentMessage?, snackbar: SnackbarHostState, onIntent: (AttachmentIntent) -> Unit) {
    val text = when (message) {
        null -> null
        AttachmentMessage.ADDED -> stringResource(Res.string.attachments_message_added)
        AttachmentMessage.SAVED -> stringResource(Res.string.attachments_message_saved)
        AttachmentMessage.REMOVED -> stringResource(Res.string.attachments_message_removed)
        AttachmentMessage.TOO_LARGE -> stringResource(Res.string.attachments_message_too_large)
        AttachmentMessage.TOO_MANY -> stringResource(Res.string.attachments_message_too_many)
        AttachmentMessage.MISSING -> stringResource(Res.string.attachments_message_missing)
        AttachmentMessage.DAMAGED -> stringResource(Res.string.attachments_message_damaged)
        AttachmentMessage.FAILED -> stringResource(Res.string.message_failed)
    }
    MessageEffect(message, text, snackbar) { onIntent(AttachmentIntent.DismissMessage) }
}
