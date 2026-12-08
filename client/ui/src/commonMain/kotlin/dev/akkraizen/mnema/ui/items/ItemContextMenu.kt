package dev.akkraizen.mnema.ui.items

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.DropdownMenu
import dev.akkraizen.mnema.ui.components.MnemaMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import dev.akkraizen.mnema.presentation.items.ItemSummary
import dev.akkraizen.mnema.ui.resources.*
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource
import kotlin.math.roundToInt

@Composable
internal fun ItemContextMenu(
    item: ItemSummary,
    selected: Boolean,
    onAction: (ItemRowAction) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    var anchor by remember { mutableStateOf<Offset?>(null) }
    Box(modifier.onSecondaryPress { anchor = it }) {
        content()
        anchor?.let { position ->
            Box(Modifier.offset { IntOffset(position.x.roundToInt(), position.y.roundToInt()) }) {
                DropdownMenu(
                    expanded = true,
                    onDismissRequest = { anchor = null },
                    shape = MaterialTheme.shapes.large,
                ) {
                    ItemRowAction.of(item, selected).forEach { action ->
                        if (action == ItemRowAction.DELETE) HorizontalDivider()
                        MnemaMenuItem(
                            text = { Text(stringResource(action.label)) },
                            leadingIcon = { Icon(vectorResource(action.icon), contentDescription = null) },
                            onClick = {
                                anchor = null
                                onAction(action)
                            },
                        )
                    }
                }
            }
        }
    }
}

private fun Modifier.onSecondaryPress(onPress: (Offset) -> Unit): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.type != PointerEventType.Press || !event.buttons.isSecondaryPressed) continue
            val change = event.changes.firstOrNull() ?: continue
            event.changes.forEach { it.consume() }
            onPress(change.position)
        }
    }
}

private val ItemRowAction.label: StringResource
    get() = when (this) {
        ItemRowAction.OPEN -> Res.string.item_menu_open
        ItemRowAction.COPY_USERNAME -> Res.string.item_menu_copy_username
        ItemRowAction.COPY_PASSWORD -> Res.string.item_menu_copy_password
        ItemRowAction.FAVORITE_ADD -> Res.string.favorite_add
        ItemRowAction.FAVORITE_REMOVE -> Res.string.favorite_remove
        ItemRowAction.SELECT -> Res.string.select
        ItemRowAction.DELETE -> Res.string.delete
    }

private val ItemRowAction.icon: DrawableResource
    get() = when (this) {
        ItemRowAction.OPEN -> Res.drawable.ic_open_in_new
        ItemRowAction.COPY_USERNAME -> Res.drawable.ic_content_copy
        ItemRowAction.COPY_PASSWORD -> Res.drawable.ic_key_vertical
        ItemRowAction.FAVORITE_ADD -> Res.drawable.ic_star
        ItemRowAction.FAVORITE_REMOVE -> Res.drawable.ic_star_fill
        ItemRowAction.SELECT -> Res.drawable.ic_check_circle
        ItemRowAction.DELETE -> Res.drawable.ic_delete
    }
