package dev.akkraizen.mnema.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.akkraizen.mnema.ui.motion.appear

@Composable
internal fun CenteredForm(
    title: String,
    explanation: String? = null,
    brand: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val alignment = if (brand) TextAlign.Center else TextAlign.Start
    Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier.widthIn(max = 440.dp).fillMaxWidth().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (brand) {
                Box(Modifier.fillMaxWidth().padding(bottom = 8.dp).appear(0), contentAlignment = Alignment.Center) { BrandMark() }
            }
            Text(title, style = if (brand) MaterialTheme.typography.headlineMediumEmphasized else MaterialTheme.typography.headlineSmallEmphasized, textAlign = alignment, modifier = Modifier.fillMaxWidth().appear(1))
            if (explanation != null) {
                Text(
                    explanation,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = alignment,
                    modifier = Modifier.fillMaxWidth().appear(2),
                )
            }
            Column(Modifier.appear(3), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
        }
    }
}
