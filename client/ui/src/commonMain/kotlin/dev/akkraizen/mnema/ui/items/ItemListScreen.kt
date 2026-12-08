package dev.akkraizen.mnema.ui.items

import dev.akkraizen.mnema.ui.components.MnemaDialog
import dev.akkraizen.mnema.ui.theme.LocalListDensity
import dev.akkraizen.mnema.core.vault.ListDensity
import androidx.compose.foundation.clickable
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import dev.akkraizen.mnema.ui.components.MnemaMenuItem
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import dev.akkraizen.mnema.presentation.items.ItemFilter
import dev.akkraizen.mnema.ui.components.SiteMonogram
import androidx.compose.foundation.background
import dev.akkraizen.mnema.ui.components.segmentShapes
import dev.akkraizen.mnema.ui.components.segmentedItemColors
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import dev.akkraizen.mnema.presentation.items.ItemTab
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.material3.ToggleFloatingActionButtonDefaults.animateIcon
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxHeight
import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.model.ItemType
import dev.akkraizen.mnema.presentation.items.ItemSummary
import dev.akkraizen.mnema.presentation.items.ItemsIntent
import dev.akkraizen.mnema.presentation.items.ItemsUiState
import dev.akkraizen.mnema.ui.components.BrandMark
import dev.akkraizen.mnema.ui.components.IconAction
import dev.akkraizen.mnema.ui.components.SearchField
import dev.akkraizen.mnema.ui.components.TypeBadge
import dev.akkraizen.mnema.ui.components.icon
import dev.akkraizen.mnema.ui.components.label
import dev.akkraizen.mnema.ui.motion.appear
import dev.akkraizen.mnema.ui.motion.fadeThrough
import dev.akkraizen.mnema.ui.components.PlatformBackHandler
import dev.akkraizen.mnema.ui.resources.*
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource
import kotlinx.coroutines.launch
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import dev.akkraizen.mnema.ui.input.KeyboardShortcut
import dev.akkraizen.mnema.ui.input.Shortcut

@Composable
internal fun ItemListScreen(
    state: ItemsUiState,
    onIntent: (ItemsIntent) -> Unit,
    menu: SideMenuContent,
    wide: Boolean,
    onToggleMenu: () -> Unit,
    onOpen: (ItemId) -> Unit,
    onAdd: (ItemType) -> Unit,
    focusSearch: Boolean = false,
    onSearchFocused: () -> Unit = {},
    summary: List<ItemFilter> = emptyList(),
    header: @Composable () -> Unit = {},
) {
    val search = SearchFocus(focusSearch, onSearchFocused)
    val sections = remember(state.items) { ItemTab.of(state.items) }
    val current = sections.current(state.tab)
    val filter = state.filter?.within(current)
    val section = filter?.let(current::narrowedTo) ?: current
    val chips = remember(summary, current) { ItemFilter.scoped(summary, current) }
    if (wide) {
        ItemListContent(state, current.key, section, filter, onIntent, onToggleMenu, onOpen, onAdd, search, chips, header, Modifier.fillMaxSize())
        return
    }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val closeDrawer: () -> Unit = { scope.launch { drawerState.close() } }
    PlatformBackHandler(enabled = drawerState.isOpen, onBack = closeDrawer)
    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = drawerState.isOpen,
        drawerContent = {
            ModalDrawerSheet(drawerContainerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                SideMenuEntries(menu.then(closeDrawer), expanded = true)
            }
        },
    ) {
        ItemListContent(state, current.key, section, filter, onIntent, { scope.launch { drawerState.open() } }, onOpen, onAdd, search, chips, header, Modifier.fillMaxSize())
    }
}

@Composable
private fun ItemListContent(
    state: ItemsUiState,
    sectionKey: String,
    section: ItemTab,
    filter: ItemFilter?,
    onIntent: (ItemsIntent) -> Unit,
    onMenu: () -> Unit,
    onOpen: (ItemId) -> Unit,
    onAdd: (ItemType) -> Unit,
    search: SearchFocus,
    summary: List<ItemFilter>,
    header: @Composable () -> Unit,
    modifier: Modifier,
) {
    val motion = MaterialTheme.motionScheme
    var addMenuOpen by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val searchFocus = remember { FocusRequester() }
    ItemsMessageEffect(state.message, snackbar, onIntent, offersUndo = true)
    LaunchedEffect(search.requested) {
        if (search.requested) {
            runCatching { searchFocus.requestFocus() }
            search.onFocused()
        }
    }
    KeyboardShortcut(Shortcut.NEW_ITEM) {
        addMenuOpen = false
        onAdd(section.type)
    }
    KeyboardShortcut(Shortcut.BACK, enabled = state.selecting) { onIntent(ItemsIntent.ClearSelection) }
    KeyboardShortcut(Shortcut.BACK, enabled = !state.selecting && state.query.isNotEmpty()) { onIntent(ItemsIntent.Search("")) }
    KeyboardShortcut(Shortcut.BACK, enabled = !state.selecting && state.query.isEmpty() && state.filter != null) { onIntent(ItemsIntent.Filter(null)) }
    PlatformBackHandler(enabled = state.selecting) { onIntent(ItemsIntent.ClearSelection) }
    PlatformBackHandler(enabled = addMenuOpen) { addMenuOpen = false }
    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            if (state.selecting) {
                SelectionBar(
                    state = state,
                    allSelected = section.items.isNotEmpty() && section.items.all { it.id in state.selected },
                    onIntent = onIntent,
                    onSelectAll = { onIntent(ItemsIntent.SelectAll(section.items.map { it.id })) },
                )
            } else {
                LargeFlexibleTopAppBar(
                    title = { Text(state.filter?.let { stringResource(it.kind.label) } ?: section.title()) },
                    subtitle = { Text(stringResource(Res.string.items_count, section.items.size)) },
                    scrollBehavior = scrollBehavior,
                    navigationIcon = {
                        IconAction(Res.drawable.ic_menu, stringResource(Res.string.open_menu), onMenu)
                    },
                )
            }
        },
        floatingActionButton = {
            AddMenu(
                expanded = addMenuOpen,
                onExpandedChange = { addMenuOpen = it },
                onAdd = { type ->
                    addMenuOpen = false
                    onAdd(type)
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            Column(Modifier.fillMaxHeight().widthIn(max = MaxContentWidth).fillMaxWidth().align(Alignment.TopCenter)) {
                SearchField(
                    state.query,
                    onChange = { onIntent(ItemsIntent.Search(it)) },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).focusRequester(searchFocus).appear(0),
                )
                if (state.query.isEmpty() && state.filter == null && !state.selecting) header()
                SecuritySummaryRow(summary, filter, onSelect = { onIntent(ItemsIntent.Filter(it)) }, modifier = Modifier.padding(bottom = 4.dp).appear(1))
                AnimatedContent(
                    targetState = if (state.totalCount == 0) null else sectionKey + (state.filter?.kind?.name.orEmpty()),
                    transitionSpec = { fadeThrough(motion) },
                    modifier = Modifier.fillMaxSize(),
                    label = "itemsSection",
                ) { key ->
                    if (key == null) {
                        EmptyState()
                    } else {
                        ItemSectionList(
                            section,
                            searching = state.query.isNotBlank(),
                            onOpen = onOpen,
                            selected = state.selected,
                            onToggle = { onIntent(ItemsIntent.ToggleSelected(it)) },
                            onRange = { id -> onIntent(ItemsIntent.SelectRange(id, section.items.map { it.id })) },
                            onAction = { action, id -> onRowAction(action, id, onOpen, onIntent) },
                        )
                    }
                }
            }
            AnimatedVisibility(visible = addMenuOpen, enter = fadeIn(), exit = fadeOut()) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.scrim.copy(alpha = SCRIM_ALPHA))
                        .clickable(interactionSource = null, indication = null) { addMenuOpen = false },
                )
            }
        }
    }
}

private const val SCRIM_ALPHA = 0.32f
private val MaxContentWidth = 1200.dp

private fun onRowAction(action: ItemRowAction, id: ItemId, onOpen: (ItemId) -> Unit, onIntent: (ItemsIntent) -> Unit) {
    when (action) {
        ItemRowAction.OPEN -> onOpen(id)
        ItemRowAction.COPY_USERNAME -> onIntent(ItemsIntent.CopyUsername(id))
        ItemRowAction.COPY_PASSWORD -> onIntent(ItemsIntent.CopyPassword(id))
        ItemRowAction.FAVORITE_ADD -> onIntent(ItemsIntent.SetFavorite(id, true))
        ItemRowAction.FAVORITE_REMOVE -> onIntent(ItemsIntent.SetFavorite(id, false))
        ItemRowAction.SELECT -> onIntent(ItemsIntent.ToggleSelected(id))
        ItemRowAction.DELETE -> onIntent(ItemsIntent.Delete(id))
    }
}

@Composable
private fun SelectionBar(state: ItemsUiState, allSelected: Boolean, onIntent: (ItemsIntent) -> Unit, onSelectAll: () -> Unit) {
    var tagging by remember { mutableStateOf(false) }
    TopAppBar(
        title = { Text(stringResource(Res.string.selected_count, state.selected.size)) },
        navigationIcon = { IconAction(Res.drawable.ic_close, stringResource(Res.string.selection_clear), { onIntent(ItemsIntent.ClearSelection) }) },
        actions = {
            if (!allSelected) IconAction(Res.drawable.ic_check_circle, stringResource(Res.string.select_all), onSelectAll)
            FavoriteSelectedAction(state.selectedFavorite, onIntent)
            IconAction(Res.drawable.ic_delete, stringResource(Res.string.delete), { onIntent(ItemsIntent.DeleteSelected) })
            SelectionMoreMenu(state.selectedTags, onTag = { tagging = true }, onUntag = { onIntent(ItemsIntent.UntagSelected(it)) })
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    )
    if (tagging) {
        TagSelectedDialog(
            onSave = {
                tagging = false
                onIntent(ItemsIntent.TagSelected(it))
            },
            onDismiss = { tagging = false },
        )
    }
}

@Composable
private fun FavoriteSelectedAction(favorite: Boolean, onIntent: (ItemsIntent) -> Unit) {
    if (favorite) {
        IconAction(Res.drawable.ic_star_fill, stringResource(Res.string.favorite_remove), { onIntent(ItemsIntent.FavoriteSelected(false)) })
    } else {
        IconAction(Res.drawable.ic_star, stringResource(Res.string.favorite_add), { onIntent(ItemsIntent.FavoriteSelected(true)) })
    }
}

@Composable
private fun SelectionMoreMenu(tags: List<String>, onTag: () -> Unit, onUntag: (String) -> Unit) {
    var more by remember { mutableStateOf(false) }
    Box {
        IconAction(Res.drawable.ic_more_vert, stringResource(Res.string.more_actions), { more = true })
        DropdownMenu(expanded = more, onDismissRequest = { more = false }) {
            MnemaMenuItem(
                text = { Text(stringResource(Res.string.tags_add_selected)) },
                leadingIcon = { Icon(vectorResource(Res.drawable.ic_label), contentDescription = null) },
                onClick = {
                    more = false
                    onTag()
                },
            )
            tags.forEach { tag ->
                MnemaMenuItem(
                    text = { Text(stringResource(Res.string.tag_remove_selected, tag), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = { Icon(vectorResource(Res.drawable.ic_remove), contentDescription = null) },
                    onClick = {
                        more = false
                        onUntag(tag)
                    },
                )
            }
        }
    }
}

@Composable
private fun TagSelectedDialog(onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf("") }
    MnemaDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(vectorResource(Res.drawable.ic_label), contentDescription = null) },
        title = { Text(stringResource(Res.string.tags_add_selected)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(stringResource(Res.string.tags_field)) },
                supportingText = { Text(stringResource(Res.string.tags_hint)) },
                singleLine = true,
            )
        },
        confirmButton = {
            Button(onClick = { onSave(text) }, enabled = text.isNotBlank(), shapes = ButtonDefaults.shapes(), elevation = null) { Text(stringResource(Res.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) { Text(stringResource(Res.string.cancel)) } },
    )
}

@Composable
private fun AddMenu(expanded: Boolean, onExpandedChange: (Boolean) -> Unit, onAdd: (ItemType) -> Unit) {
    val addLabel = stringResource(Res.string.add_item)
    val closeLabel = stringResource(Res.string.add_menu_close)
    FloatingActionButtonMenu(
        expanded = expanded,
        button = {
            ToggleFloatingActionButton(
                checked = expanded,
                onCheckedChange = onExpandedChange,
                modifier = Modifier.semantics { contentDescription = if (expanded) closeLabel else addLabel },
            ) {
                val icon = if (checkedProgress > 0.5f) Res.drawable.ic_close else Res.drawable.ic_add
                Icon(vectorResource(icon), contentDescription = null, modifier = Modifier.animateIcon({ checkedProgress }))
            }
        },
    ) {
        val types = ItemType.entries.reversed()
        val labels = types.map { stringResource(it.label) }
        val labelWidth = widestLabel(labels, MaterialTheme.typography.titleMedium)
        types.forEachIndexed { index, type ->
            FloatingActionButtonMenuItem(
                onClick = { onAdd(type) },
                text = { Text(labels[index], maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(labelWidth)) },
                icon = { Icon(vectorResource(type.icon), contentDescription = null) },
            )
        }
    }
}

@Composable
private fun widestLabel(labels: List<String>, style: TextStyle): Dp {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(labels, style, density) {
        val widest = labels.maxOfOrNull { measurer.measure(it, style, maxLines = 1).size.width } ?: 0
        with(density) { widest.toDp() }
    }
}

@Composable
internal fun ItemRow(
    item: ItemSummary,
    index: Int,
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    selecting: Boolean = false,
    onToggle: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
) {
    val selectLabel = stringResource(Res.string.select_item, item.title)
    val compact = LocalListDensity.current == ListDensity.COMPACT
    val badge = if (compact) COMPACT_BADGE else COMFORTABLE_BADGE
    SegmentedListItem(
        onClick = onClick,
        shapes = segmentShapes(index, count),
        colors = if (selected) segmentedItemColors(selected = true) else segmentedItemColors(),
        modifier = modifier,
        onLongClick = onLongClick,
        onLongClickLabel = onLongClick?.let { stringResource(Res.string.select) },
        contentPadding = if (compact) CompactRowPadding else ListItemDefaults.ContentPadding,
        leadingContent = {
            Box(
                Modifier
                    .clip(CircleShape)
                    .then(if (onToggle != null) Modifier.toggleable(value = selected, role = Role.Checkbox, onValueChange = { onToggle() }).semantics { contentDescription = selectLabel } else Modifier),
                contentAlignment = Alignment.Center,
            ) {
                AnimatedContent(targetState = selected, transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.7f)) togetherWith (fadeOut() + scaleOut(targetScale = 0.7f)) }, label = "rowBadge") { checked ->
                    when {
                        checked -> Box(
                            Modifier.size(badge).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center,
                        ) { Icon(vectorResource(Res.drawable.ic_check), contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary) }
                        item.domain != null && item.type == ItemType.LOGIN -> SiteMonogram(item.domain!!, diameter = badge)
                        else -> TypeBadge(item.type, diameter = badge)
                    }
                }
            }
        },
        supportingContent = item.subtitle.takeIf { it.isNotBlank() }?.let { subtitle ->
            { Text(subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        },
        trailingContent = if (selecting) null else ({ Icon(vectorResource(Res.drawable.ic_chevron_right), contentDescription = null) }),
    ) {
        Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun EmptyState() {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BrandMark(Modifier.appear(0), diameter = 96.dp)
        Spacer(Modifier.height(20.dp))
        Text(
            stringResource(Res.string.empty_vault),
            style = MaterialTheme.typography.titleMediumEmphasized,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.appear(1),
        )
    }
}

private val COMFORTABLE_BADGE = 44.dp
private val COMPACT_BADGE = 32.dp
private val CompactRowPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp)
