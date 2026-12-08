package dev.akkraizen.mnema.ui.items

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import dev.akkraizen.mnema.ui.settings.choiceColors
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.akkraizen.mnema.core.graph.audit.AuditRuleId
import dev.akkraizen.mnema.core.rotation.ExpiryEntry
import dev.akkraizen.mnema.presentation.audit.FindingView
import dev.akkraizen.mnema.presentation.items.ItemFilter
import dev.akkraizen.mnema.presentation.items.ItemFilterKind
import dev.akkraizen.mnema.ui.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource

internal object SecuritySummary {
    const val EXPIRING_DAYS = 30L

    private val rules = listOf(
        AuditRuleId.BREACHED_PASSWORD to ItemFilterKind.BREACHED,
        AuditRuleId.WEAK_PASSWORD to ItemFilterKind.WEAK,
        AuditRuleId.REUSED_PASSWORD to ItemFilterKind.REUSED,
        AuditRuleId.NO_TWO_FACTOR to ItemFilterKind.NO_TWO_FACTOR,
    )

    fun of(findings: List<FindingView>, expiry: List<ExpiryEntry>): List<ItemFilter> {
        val audited = rules.mapNotNull { (rule, kind) ->
            val ids = findings.filter { it.rule == rule }.flatMap { finding -> finding.items.map { it.first } }.toSet()
            ids.takeIf { it.isNotEmpty() }?.let { ItemFilter(kind, it) }
        }
        val expiring = expiry.filter { it.daysLeft <= EXPIRING_DAYS }.map { it.itemId }.toSet()
        return audited + listOfNotNull(expiring.takeIf { it.isNotEmpty() }?.let { ItemFilter(ItemFilterKind.EXPIRING, it) })
    }
}

internal val ItemFilterKind.label: StringResource
    get() = when (this) {
        ItemFilterKind.BREACHED -> Res.string.filter_breached
        ItemFilterKind.WEAK -> Res.string.filter_weak
        ItemFilterKind.REUSED -> Res.string.filter_reused
        ItemFilterKind.NO_TWO_FACTOR -> Res.string.filter_no_two_factor
        ItemFilterKind.EXPIRING -> Res.string.filter_expiring
    }

@Composable
internal fun SecuritySummaryRow(chips: List<ItemFilter>, active: ItemFilter?, onSelect: (ItemFilter?) -> Unit, modifier: Modifier = Modifier) {
    val shown = if (active != null && chips.none { it.kind == active.kind }) chips + active else chips
    if (shown.isEmpty()) return
    Row(
        modifier.fillMaxWidth().padding(PaddingValues(horizontal = 16.dp)),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        shown.forEach { chip ->
            val selected = active?.kind == chip.kind
            val urgent = chip.kind == ItemFilterKind.BREACHED || chip.kind == ItemFilterKind.WEAK
            ToggleButton(
                checked = selected,
                onCheckedChange = { onSelect(if (selected) null else chip) },
                modifier = Modifier.weight(1f),
                shapes = ToggleButtonDefaults.shapes(),
                colors = if (urgent) {
                    ToggleButtonDefaults.toggleButtonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    )
                } else {
                    choiceColors()
                },
            ) {
                Icon(
                    vectorResource(if (selected) Res.drawable.ic_close else if (urgent) Res.drawable.ic_warning else Res.drawable.ic_shield),
                    contentDescription = null,
                    modifier = Modifier.size(ButtonDefaults.IconSize),
                )
                Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                Text(stringResource(Res.string.filter_chip, stringResource(chip.kind.label), chip.ids.size), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
