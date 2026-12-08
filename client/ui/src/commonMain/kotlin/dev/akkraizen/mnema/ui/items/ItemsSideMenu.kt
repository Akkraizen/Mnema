package dev.akkraizen.mnema.ui.items

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.akkraizen.mnema.core.model.ItemType
import dev.akkraizen.mnema.presentation.items.ItemTab
import dev.akkraizen.mnema.presentation.items.ItemTabKind
import dev.akkraizen.mnema.ui.components.BrandMark
import dev.akkraizen.mnema.ui.components.icon
import dev.akkraizen.mnema.ui.resources.*
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource

internal class MenuDestination(
    val icon: DrawableResource,
    val label: StringResource,
    val onClick: () -> Unit,
    val selected: Boolean = false,
) {
    fun then(after: () -> Unit): MenuDestination = MenuDestination(icon, label, { onClick(); after() }, selected)
}

internal class SideMenuContent(
    val sections: List<ItemTab>,
    val selectedKey: String?,
    val onSelect: (String) -> Unit,
    val tools: List<MenuDestination>,
    val utilities: List<MenuDestination>,
    val lock: MenuDestination,
) {
    fun then(after: () -> Unit): SideMenuContent = SideMenuContent(
        sections = sections,
        selectedKey = selectedKey,
        onSelect = { key -> onSelect(key); after() },
        tools = tools.map { it.then(after) },
        utilities = utilities.map { it.then(after) },
        lock = lock.then(after),
    )
}

internal val ItemTab.menuIcon: DrawableResource
    get() = when (kind) {
        ItemTabKind.TYPE -> type.icon
        ItemTabKind.FAVORITES -> Res.drawable.ic_star_fill
        ItemTabKind.FILTER -> Res.drawable.ic_shield
    }

@Composable
internal fun ItemTab.title(): String = when (kind) {
    ItemTabKind.TYPE -> stringResource(type.sectionLabel)
    ItemTabKind.FAVORITES -> stringResource(Res.string.favorites)
    ItemTabKind.FILTER -> stringResource(Res.string.audit)
}

internal fun List<ItemTab>.current(key: String): ItemTab =
    firstOrNull { it.key == key } ?: first { it.type == ItemTab.DEFAULT_TYPE }

internal val WIDE_LAYOUT_MIN_WIDTH: Dp = 600.dp
internal val COLLAPSED_MENU_WIDTH: Dp = 80.dp
internal val EXPANDED_MENU_WIDTH: Dp = 304.dp
private val SideMenuShape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp)

@Composable
internal fun ItemsSideMenu(content: SideMenuContent, expanded: Boolean, modifier: Modifier = Modifier) {
    val width by animateDpAsState(
        if (expanded) EXPANDED_MENU_WIDTH else COLLAPSED_MENU_WIDTH,
        MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "sideMenuWidth",
    )
    Box(modifier.width(width).fillMaxHeight().background(MaterialTheme.colorScheme.surfaceContainerLow, SideMenuShape)) {
        SideMenuEntries(content, expanded)
    }
}

@Composable
internal fun SideMenuEntries(content: SideMenuContent, expanded: Boolean, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxHeight().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Header(expanded)
        content.sections.forEachIndexed { index, section ->
            if (index > 0 && section.kind != ItemTabKind.TYPE && content.sections[index - 1].kind == ItemTabKind.TYPE) MenuDivider()
            MenuEntry(
                icon = section.menuIcon,
                label = section.title(),
                count = section.items.size,
                selected = section.key == content.selectedKey,
                expanded = expanded,
                onClick = { content.onSelect(section.key) },
            )
        }
        MenuDivider()
        content.tools.forEach { MenuEntry(it, expanded) }
        MenuDivider()
        content.utilities.forEach { MenuEntry(it, expanded) }
        MenuDivider()
        MenuEntry(content.lock, expanded)
    }
}

@Composable
private fun Header(expanded: Boolean) {
    Row(Modifier.height(56.dp).padding(start = 12.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        BrandMark(diameter = 32.dp)
        Revealed(expanded) {
            Text(
                stringResource(Res.string.app_name),
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                modifier = Modifier.padding(start = 16.dp),
            )
        }
    }
}

@Composable
private fun MenuEntry(destination: MenuDestination, expanded: Boolean) {
    MenuEntry(destination.icon, stringResource(destination.label), null, selected = destination.selected, expanded = expanded, onClick = destination.onClick)
}

@Composable
private fun MenuEntry(icon: DrawableResource, label: String, count: Int?, selected: Boolean, expanded: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val tint = if (selected) colors.onSecondaryContainer else colors.onSurfaceVariant
    Row(
        Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(CircleShape)
            .background(if (selected) colors.secondaryContainer else Color.Transparent)
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics {
                contentDescription = label
                this.selected = selected
            }
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(vectorResource(icon), contentDescription = null, tint = tint)
        Revealed(expanded, Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge,
                    color = tint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(start = 12.dp),
                )
                if (count != null) CountPill(count, selected)
            }
        }
    }
}

@Composable
private fun Revealed(expanded: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    AnimatedVisibility(
        visible = expanded,
        enter = fadeIn() + expandHorizontally(expandFrom = Alignment.Start),
        exit = fadeOut() + shrinkHorizontally(shrinkTowards = Alignment.Start),
        modifier = modifier,
    ) {
        content()
    }
}

@Composable
private fun CountPill(count: Int, selected: Boolean) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier
            .padding(start = 8.dp)
            .widthIn(min = 24.dp)
            .background(if (selected) colors.primary else colors.surfaceContainerHighest, CircleShape)
            .padding(horizontal = 7.dp, vertical = 1.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(count.toString(), style = MaterialTheme.typography.labelSmall, color = if (selected) colors.onPrimary else colors.onSurfaceVariant)
    }
}

@Composable
private fun MenuDivider() {
    HorizontalDivider(Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
}

internal val ItemType.sectionLabel: StringResource
    get() = when (this) {
        ItemType.LOGIN -> Res.string.tab_login
        ItemType.CARD -> Res.string.tab_card
        ItemType.NOTE -> Res.string.tab_note
        ItemType.IDENTITY -> Res.string.tab_identity
        ItemType.DOCUMENT -> Res.string.tab_document
        ItemType.PHONE -> Res.string.tab_phone
        ItemType.EMAIL -> Res.string.tab_email
        ItemType.RECOVERY_CODES -> Res.string.tab_recovery_codes
        ItemType.SERVER -> Res.string.tab_server
        ItemType.LICENSE -> Res.string.tab_license
    }
