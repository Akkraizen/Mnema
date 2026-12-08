package dev.akkraizen.mnema.ui.settings

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ToggleButtonColors
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

@Composable
internal fun choiceColors(): ToggleButtonColors = ToggleButtonDefaults.toggleButtonColors(
    containerColor = unselectedChoiceColor(),
    contentColor = MaterialTheme.colorScheme.onSurface,
)

@Composable
internal fun unselectedChoiceColor(): Color = MaterialTheme.colorScheme.surfaceContainerHighest
