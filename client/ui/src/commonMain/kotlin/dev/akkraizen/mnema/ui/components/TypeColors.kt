package dev.akkraizen.mnema.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamicColorScheme
import com.materialkolor.ktx.harmonize
import dev.akkraizen.mnema.core.model.ItemType

internal data class TypeColors(val accent: Color, val onAccent: Color, val container: Color, val onContainer: Color)

@Composable
internal fun ItemType.colors(): TypeColors {
    val scheme = MaterialTheme.colorScheme
    val primary = scheme.primary
    val dark = scheme.surface.luminance() < DARK_LUMINANCE
    return remember(this, primary, dark) {
        val custom = dynamicColorScheme(seedColor = accent.harmonize(primary), isDark = dark, style = PaletteStyle.TonalSpot)
        TypeColors(custom.primary, custom.onPrimary, custom.primaryFixedDim, custom.onPrimaryFixed)
    }
}

private const val DARK_LUMINANCE = 0.5f
