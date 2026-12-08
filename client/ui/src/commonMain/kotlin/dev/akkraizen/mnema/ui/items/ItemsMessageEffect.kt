package dev.akkraizen.mnema.ui.items

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import dev.akkraizen.mnema.presentation.items.ItemsIntent
import dev.akkraizen.mnema.presentation.items.ItemsMessage
import dev.akkraizen.mnema.ui.components.MessageEffect
import dev.akkraizen.mnema.ui.resources.*
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ItemsMessageEffect(message: ItemsMessage?, snackbar: SnackbarHostState, onIntent: (ItemsIntent) -> Unit, offersUndo: Boolean = false) {
    if (message == ItemsMessage.DELETED) {
        if (offersUndo) UndoEffect(snackbar, onIntent)
        return
    }
    val text = when (message) {
        null, ItemsMessage.DELETED -> null
        ItemsMessage.COPIED -> stringResource(Res.string.message_copied)
        ItemsMessage.RESTORED -> stringResource(Res.string.message_restored)
        ItemsMessage.UPDATED -> stringResource(Res.string.message_updated)
        ItemsMessage.FAILED -> stringResource(Res.string.message_failed)
    }
    MessageEffect(message, text, snackbar) { onIntent(ItemsIntent.DismissMessage) }
}

@Composable
private fun UndoEffect(snackbar: SnackbarHostState, onIntent: (ItemsIntent) -> Unit) {
    val scope = rememberCoroutineScope()
    val text = stringResource(Res.string.message_deleted)
    val undo = stringResource(Res.string.undo)
    LaunchedEffect(Unit) {
        onIntent(ItemsIntent.DismissMessage)
        scope.launch {
            val result = snackbar.showSnackbar(text, actionLabel = undo, withDismissAction = true, duration = SnackbarDuration.Long)
            if (result == SnackbarResult.ActionPerformed) onIntent(ItemsIntent.UndoDelete)
        }
    }
}
