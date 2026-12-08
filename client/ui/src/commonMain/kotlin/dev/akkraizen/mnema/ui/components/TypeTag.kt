package dev.akkraizen.mnema.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.akkraizen.mnema.core.model.ItemType
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun TypeTag(type: ItemType, modifier: Modifier = Modifier) {
    val colors = type.colors()
    Text(
        text = stringResource(type.label),
        style = MaterialTheme.typography.labelSmall,
        color = colors.onContainer,
        maxLines = 1,
        modifier = modifier.background(colors.container, CircleShape).padding(horizontal = 8.dp, vertical = 3.dp),
    )
}
