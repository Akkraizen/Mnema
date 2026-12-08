package dev.akkraizen.mnema.ui.rotation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.akkraizen.mnema.core.model.Price
import dev.akkraizen.mnema.core.rotation.CurrencySpending
import dev.akkraizen.mnema.core.rotation.SpendingSummary
import dev.akkraizen.mnema.ui.components.CardPadding
import dev.akkraizen.mnema.ui.components.asHeading
import dev.akkraizen.mnema.ui.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun SpendingCard(spending: List<CurrencySpending>, modifier: Modifier = Modifier) {
    Card(
        modifier.fillMaxWidth().padding(bottom = 8.dp),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer),
    ) {
        Column(Modifier.padding(CardPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(Res.string.spending_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.asHeading())
            spending.forEach { currency ->
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    SpendingValue(stringResource(Res.string.spending_monthly), formatTotal(currency.monthly, currency.currency))
                    SpendingValue(stringResource(Res.string.spending_yearly), formatTotal(currency.yearly, currency.currency))
                    SpendingValue(stringResource(Res.string.spending_upcoming, SpendingSummary.UPCOMING_DAYS), formatTotal(currency.upcoming, currency.currency))
                }
            }
            Text(stringResource(Res.string.spending_explanation), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun SpendingValue(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall)
        Text(value, style = MaterialTheme.typography.titleMediumEmphasized)
    }
}

internal fun formatTotal(amount: Long, currency: String): String = Price(amount.coerceIn(0, Price.MAX_AMOUNT), currency).format()
