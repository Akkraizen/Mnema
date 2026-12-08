package dev.akkraizen.mnema.ui.rotation

import dev.akkraizen.mnema.ui.components.asHeading
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import dev.akkraizen.mnema.presentation.rotation.ExpiryMonth
import org.jetbrains.compose.resources.stringArrayResource
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.rotation.ExpiryEntry
import dev.akkraizen.mnema.core.rotation.ExpiryKind
import dev.akkraizen.mnema.presentation.rotation.ExpiryIntent
import dev.akkraizen.mnema.presentation.rotation.ExpiryMessage
import dev.akkraizen.mnema.presentation.rotation.ExpiryUiState
import dev.akkraizen.mnema.ui.components.BackButton
import dev.akkraizen.mnema.ui.components.segmentShapes
import dev.akkraizen.mnema.ui.components.segmentedItemColors
import dev.akkraizen.mnema.ui.motion.appear
import dev.akkraizen.mnema.ui.resources.*
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource
import dev.akkraizen.mnema.ui.components.SearchField

@Composable
internal fun ExpiryScreen(state: ExpiryUiState, onIntent: (ExpiryIntent) -> Unit, onOpen: (ItemId) -> Unit, onBack: () -> Unit) {
    val snackbar = remember { SnackbarHostState() }
    ExpiryMessages(state.message, snackbar, onDismiss = { onIntent(ExpiryIntent.DismissMessage) })
    var byMonth by rememberSaveable { mutableStateOf(false) }
    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(Res.string.expiry_title)) },
                navigationIcon = { BackButton(onBack) },
                actions = { if (state.total > 0) ExpiryViewToggle(byMonth, onByMonthChange = { byMonth = it }) },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (state.total > 0) {
                SearchField(state.query, onChange = { onIntent(ExpiryIntent.Search(it)) }, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            }
            val modifier = Modifier.fillMaxWidth().weight(1f)
            when {
                state.total == 0 -> ExpiryEmpty(modifier)
                state.entries.isEmpty() -> Text(stringResource(Res.string.nothing_found), modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                byMonth -> ExpiryTimeline(state, onIntent, onOpen, modifier)
                else -> ExpiryByUrgency(state, onIntent, onOpen, modifier)
            }
        }
    }
}

@Composable
private fun ExpiryMessages(message: ExpiryMessage?, snackbar: SnackbarHostState, onDismiss: () -> Unit) {
    val renewedText = stringResource(Res.string.expiry_renewed)
    val failedText = stringResource(Res.string.expiry_renew_failed)
    LaunchedEffect(message) {
        val shown = message ?: return@LaunchedEffect
        onDismiss()
        snackbar.showSnackbar(if (shown == ExpiryMessage.RENEWED) renewedText else failedText)
    }
}

@Composable
private fun ExpiryViewToggle(byMonth: Boolean, onByMonthChange: (Boolean) -> Unit) {
    Row(Modifier.padding(end = 8.dp), horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
        ToggleButton(checked = !byMonth, onCheckedChange = { onByMonthChange(false) }, shapes = ButtonGroupDefaults.connectedLeadingButtonShapes()) {
            Text(stringResource(Res.string.expiry_view_urgency))
        }
        ToggleButton(checked = byMonth, onCheckedChange = { onByMonthChange(true) }, shapes = ButtonGroupDefaults.connectedTrailingButtonShapes()) {
            Text(stringResource(Res.string.expiry_view_months))
        }
    }
}

@Composable
private fun ExpiryByUrgency(state: ExpiryUiState, onIntent: (ExpiryIntent) -> Unit, onOpen: (ItemId) -> Unit, modifier: Modifier) {
    val groups = state.entries.groupBy { it.urgency }.toSortedMap()
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
    ) {
        if (state.spending.isNotEmpty()) item(key = "spending") { SpendingCard(state.spending, Modifier.animateItem().appear(0)) }
        groups.forEach { (urgency, entries) ->
            item(key = urgency.name) {
                GroupHeader(urgency, entries.size, Modifier.animateItem())
            }
            itemsIndexed(entries, key = { _, entry -> entry.itemId.value }) { index, entry ->
                ExpiryRow(
                    entry = entry,
                    index = index,
                    count = entries.size,
                    renewing = entry.itemId.value in state.renewing,
                    onRenew = { onIntent(ExpiryIntent.Renew(entry.itemId)) },
                    onClick = { onOpen(entry.itemId) },
                    modifier = Modifier.animateItem().appear(index),
                )
            }
        }
    }
}

@Composable
private fun ExpiryTimeline(state: ExpiryUiState, onIntent: (ExpiryIntent) -> Unit, onOpen: (ItemId) -> Unit, modifier: Modifier) {
    val months = remember(state.entries) { ExpiryMonth.of(state.entries) }
    val names = stringArrayResource(Res.array.month_names)
    val overdueTitle = stringResource(Res.string.expiry_group_overdue)
    val busiest = months.filterNot { it.overdue }.maxOfOrNull { it.entries.size } ?: 1
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
    ) {
        if (state.spending.isNotEmpty()) item(key = "spending") { SpendingCard(state.spending, Modifier.animateItem().appear(0)) }
        item(key = "strip") {
            MonthStrip(months.filterNot { it.overdue }, names, busiest, Modifier.animateItem().appear(0))
        }
        months.forEach { month ->
            item(key = "month-" + month.key) {
                val urgency = if (month.overdue) Urgency.OVERDUE else month.entries.minOf { it.urgency }
                val title = if (month.overdue) overdueTitle else names[month.month - 1] + " " + month.year
                val totals = month.totals.joinToString(" · ") { it.format() }
                MonthHeader(title, month.entries.size, totals, urgency.colors().accent, Modifier.animateItem())
            }
            itemsIndexed(month.entries, key = { _, entry -> "m" + entry.itemId.value }) { index, entry ->
                ExpiryRow(
                    entry = entry,
                    index = index,
                    count = month.entries.size,
                    renewing = entry.itemId.value in state.renewing,
                    onRenew = { onIntent(ExpiryIntent.Renew(entry.itemId)) },
                    onClick = { onOpen(entry.itemId) },
                    modifier = Modifier.animateItem().appear(index),
                )
            }
        }
    }
}

@Composable
private fun MonthStrip(months: List<ExpiryMonth>, names: List<String>, busiest: Int, modifier: Modifier = Modifier) {
    if (months.isEmpty()) return
    val colors = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        months.forEach { month ->
            val accent = month.entries.minOf { it.urgency }.colors().accent
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(month.entries.size.toString(), style = MaterialTheme.typography.labelMedium, color = accent)
                Box(
                    Modifier
                        .width(28.dp)
                        .height(STRIP_MIN + (STRIP_MAX - STRIP_MIN) * (month.entries.size.toFloat() / busiest))
                        .background(accent.copy(alpha = STRIP_ALPHA), MaterialTheme.shapes.small),
                )
                Text(names[month.month - 1].take(3), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun MonthHeader(title: String, count: Int, totals: String, accent: Color, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().padding(start = 8.dp, top = 16.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.size(8.dp).background(accent, CircleShape))
        Text(title, style = MaterialTheme.typography.titleSmall, color = accent, modifier = Modifier.asHeading())
        Text(count.toString(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (totals.isNotEmpty()) Text(totals, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private val STRIP_MIN = 6.dp
private val STRIP_MAX = 56.dp
private const val STRIP_ALPHA = 0.7f

@Composable
private fun GroupHeader(urgency: Urgency, count: Int, modifier: Modifier = Modifier) {
    val colors = urgency.colors()
    Row(
        modifier.fillMaxWidth().padding(start = 8.dp, top = 16.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.size(8.dp).background(colors.accent, CircleShape))
        Text(stringResource(urgency.title), style = MaterialTheme.typography.titleSmall, color = colors.accent, modifier = Modifier.asHeading())
        Text(count.toString(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ExpiryRow(
    entry: ExpiryEntry,
    index: Int,
    count: Int,
    renewing: Boolean,
    onRenew: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = entry.urgency.colors()
    SegmentedListItem(
        onClick = onClick,
        shapes = segmentShapes(index, count),
        colors = segmentedItemColors(),
        modifier = modifier,
        leadingContent = { KindBadge(entry.kind, colors) },
        overlineContent = { Text(stringResource(entry.kind.label), color = colors.accent) },
        supportingContent = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(vectorResource(Res.drawable.ic_event_busy), contentDescription = null, modifier = Modifier.size(14.dp))
                Text(entry.date.formatDayMonthYear(), maxLines = 1)
                if (entry.yearly || entry.monthly) {
                    Icon(vectorResource(Res.drawable.ic_autorenew), contentDescription = null, modifier = Modifier.size(14.dp))
                    Text(stringResource(if (entry.monthly) Res.string.expiry_monthly else Res.string.expiry_yearly), maxLines = 1)
                }
                entry.renewalDays?.let { days ->
                    Icon(vectorResource(Res.drawable.ic_autorenew), contentDescription = null, modifier = Modifier.size(14.dp))
                    Text(stringResource(Res.string.expiry_every, days), maxLines = 1)
                }
                entry.price?.let { Text("· " + it.format(), maxLines = 1) }
            }
        },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                entry.renewalDays?.let { days ->
                    FilledTonalIconButton(onClick = onRenew, enabled = !renewing) {
                        Icon(vectorResource(Res.drawable.ic_autorenew), contentDescription = stringResource(Res.string.expiry_renew_description, days))
                    }
                }
                DaysCounter(entry.daysLeft, colors)
            }
        },
    ) {
        Text(entry.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun KindBadge(kind: ExpiryKind, colors: UrgencyColors) {
    Box(
        Modifier.size(44.dp).clip(kind.shape()).background(colors.container),
        contentAlignment = Alignment.Center,
    ) {
        Icon(vectorResource(kind.icon), contentDescription = null, tint = colors.onContainer, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun DaysCounter(daysLeft: Long, colors: UrgencyColors) {
    Column(
        Modifier
            .widthIn(min = 76.dp)
            .clip(MaterialTheme.shapes.large)
            .background(colors.container)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (daysLeft == 0L) {
            Icon(vectorResource(Res.drawable.ic_warning), contentDescription = null, tint = colors.onContainer, modifier = Modifier.size(22.dp))
            Text(stringResource(Res.string.expiry_caption_today), style = MaterialTheme.typography.labelSmall, color = colors.onContainer)
            return@Column
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                kotlin.math.abs(daysLeft).toString(),
                style = MaterialTheme.typography.titleLargeEmphasized,
                color = colors.onContainer,
            )
            Text(
                stringResource(Res.string.expiry_unit_days),
                style = MaterialTheme.typography.labelSmall,
                color = colors.onContainer,
                modifier = Modifier.padding(start = 3.dp, bottom = 3.dp),
            )
        }
        Text(
            stringResource(if (daysLeft < 0) Res.string.expiry_caption_overdue else Res.string.expiry_caption_left),
            style = MaterialTheme.typography.labelSmall,
            color = colors.onContainer,
        )
    }
}

@Composable
private fun ExpiryEmpty(modifier: Modifier = Modifier) {
    Column(modifier.padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(96.dp).clip(MaterialShapes.Cookie9Sided.toShape()).background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                vectorResource(Res.drawable.ic_event_busy),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(44.dp),
            )
        }
        Spacer(Modifier.height(20.dp))
        Text(
            stringResource(Res.string.expiry_empty),
            style = MaterialTheme.typography.titleMediumEmphasized,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

private enum class Urgency(val title: StringResource) {
    OVERDUE(Res.string.expiry_group_overdue),
    SOON(Res.string.expiry_group_soon),
    LATER(Res.string.expiry_group_later),
}

private data class UrgencyColors(val accent: Color, val container: Color, val onContainer: Color)

private val ExpiryEntry.urgency: Urgency
    get() = when {
        daysLeft < 0 -> Urgency.OVERDUE
        daysLeft <= WARNING_DAYS -> Urgency.SOON
        else -> Urgency.LATER
    }

@Composable
private fun Urgency.colors(): UrgencyColors {
    val scheme = MaterialTheme.colorScheme
    return when (this) {
        Urgency.OVERDUE -> UrgencyColors(scheme.error, scheme.errorContainer, scheme.onErrorContainer)
        Urgency.SOON -> UrgencyColors(scheme.tertiary, scheme.tertiaryContainer, scheme.onTertiaryContainer)
        Urgency.LATER -> UrgencyColors(scheme.primary, scheme.secondaryContainer, scheme.onSecondaryContainer)
    }
}

private val ExpiryKind.icon: DrawableResource
    get() = when (this) {
        ExpiryKind.NUMBER_RENTAL -> Res.drawable.ic_mobile_fill
        ExpiryKind.CARD -> Res.drawable.ic_credit_card_fill
        ExpiryKind.SERVER -> Res.drawable.ic_dns_fill
        ExpiryKind.LICENSE -> Res.drawable.ic_license_fill
        ExpiryKind.DOCUMENT -> Res.drawable.ic_id_document_fill
    }

@Composable
private fun ExpiryKind.shape(): Shape = when (this) {
    ExpiryKind.NUMBER_RENTAL -> MaterialShapes.Cookie6Sided.toShape()
    ExpiryKind.CARD -> MaterialShapes.Square.toShape()
    ExpiryKind.SERVER -> MaterialShapes.Pill.toShape()
    ExpiryKind.LICENSE -> MaterialShapes.Sunny.toShape()
    ExpiryKind.DOCUMENT -> MaterialShapes.Pentagon.toShape()
}

private const val WARNING_DAYS = 7L
