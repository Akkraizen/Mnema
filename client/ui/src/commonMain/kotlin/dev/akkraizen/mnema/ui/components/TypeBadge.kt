package dev.akkraizen.mnema.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.akkraizen.mnema.core.model.ItemType
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource

@Composable
internal fun TypeBadge(type: ItemType, modifier: Modifier = Modifier, diameter: Dp = 44.dp) {
    val colors = type.colors()
    Box(
        modifier.size(diameter).clip(type.badgeShape()).background(colors.accent),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = vectorResource(type.icon),
            contentDescription = stringResource(type.label),
            tint = colors.onAccent,
            modifier = Modifier.size(diameter * 0.5f),
        )
    }
}
