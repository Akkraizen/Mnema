package dev.akkraizen.mnema.ui.items

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.ui.unit.Dp
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isMetaPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.presentation.items.ItemTab
import dev.akkraizen.mnema.ui.motion.appear
import dev.akkraizen.mnema.ui.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ItemSectionList(
    section: ItemTab,
    searching: Boolean,
    onOpen: (ItemId) -> Unit,
    modifier: Modifier = Modifier,
    selected: Set<ItemId> = emptySet(),
    onToggle: (ItemId) -> Unit = {},
    onRange: (ItemId) -> Unit = onToggle,
    onAction: (ItemRowAction, ItemId) -> Unit = { _, _ -> },
) {
    if (section.items.isEmpty()) {
        SectionEmpty(searching, modifier)
        return
    }
    val shown = remember(section.key) { mutableSetOf<String>() }
    val window = LocalWindowInfo.current
    val count = section.items.size
    BoxWithConstraints(modifier.fillMaxSize()) {
        val columns = columnCount(maxWidth)
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = ListPadding, end = ListPadding, top = 8.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            horizontalArrangement = Arrangement.spacedBy(ColumnGap),
        ) {
            itemsIndexed(section.items, key = { _, item -> item.id.value }) { index, item ->
                val first = remember(item.id.value) { shown.add(item.id.value) }
                ItemContextMenu(
                    item = item,
                    selected = item.id in selected,
                    onAction = { onAction(it, item.id) },
                    modifier = Modifier.animateItem().appear(index, enabled = first),
                ) {
                    ItemRow(
                        item = item,
                        index = index / columns,
                        count = rowsInColumn(count, columns, index % columns),
                        onClick = {
                            val keys = window.keyboardModifiers
                            when {
                                keys.isShiftPressed -> onRange(item.id)
                                keys.isCtrlPressed || keys.isMetaPressed || selected.isNotEmpty() -> onToggle(item.id)
                                else -> onOpen(item.id)
                            }
                        },
                        onLongClick = { onToggle(item.id) },
                        selected = item.id in selected,
                        selecting = selected.isNotEmpty(),
                        onToggle = { onToggle(item.id) },
                    )
                }
            }
        }
    }
}

private fun columnCount(width: Dp): Int {
    val available = width - ListPadding * 2 + ColumnGap
    return (available / (MinColumnWidth + ColumnGap)).toInt().coerceIn(1, MaxColumns)
}

private fun rowsInColumn(count: Int, columns: Int, column: Int): Int =
    (count - column + columns - 1) / columns

private val ListPadding = 16.dp
private val ColumnGap = 12.dp
private val MinColumnWidth = 340.dp
private const val MaxColumns = 3

@Composable
private fun SectionEmpty(searching: Boolean, modifier: Modifier) {
    Box(modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(
            stringResource(if (searching) Res.string.nothing_found else Res.string.tab_empty),
            style = MaterialTheme.typography.titleMediumEmphasized,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
