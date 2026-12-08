package dev.akkraizen.mnema.ui.components

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.akkraizen.mnema.core.model.ItemType

@Composable
internal fun SiteMonogram(domain: String, modifier: Modifier = Modifier, diameter: Dp = 44.dp) {
    val scheme = MaterialTheme.colorScheme
    val hue = remember(domain) { Monogram.hue(domain) }
    val dark = scheme.surface.luminance() < HALF
    val accent = remember(hue, dark) { Color.hsl(hue, SATURATION, if (dark) DARK_LIGHTNESS else LIGHT_LIGHTNESS) }
    val container = lerp(scheme.surfaceContainerHighest, accent, if (dark) DARK_MIX else LIGHT_MIX)
    Box(
        modifier
            .size(diameter)
            .clip(ItemType.LOGIN.badgeShape())
            .background(container)
            .clearAndSetSemantics { contentDescription = domain },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            Monogram.letters(domain),
            color = accent,
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.titleMedium,
            fontSize = with(LocalDensity.current) { (diameter * LETTER_RATIO).toSp() },
        )
    }
}

internal object Monogram {
    fun letters(domain: String): String {
        val name = significantLabel(domain)
        return name.firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "?"
    }

    fun hue(domain: String): Float {
        val name = significantLabel(domain)
        var hash = 0
        name.forEach { hash = hash * 31 + it.code }
        return ((hash % 360) + 360) % 360f
    }

    private fun significantLabel(domain: String): String {
        val labels = domain.lowercase().split('.').filter(String::isNotEmpty)
        return when {
            labels.size >= 3 && labels[labels.size - 2].length <= 3 -> labels[labels.size - 3]
            labels.size >= 2 -> labels[labels.size - 2]
            else -> labels.firstOrNull().orEmpty()
        }
    }
}

private fun Color.luminance(): Float = 0.2126f * red + 0.7152f * green + 0.0722f * blue

private const val HALF = 0.5f
private const val SATURATION = 0.55f
private const val LIGHT_LIGHTNESS = 0.38f
private const val DARK_LIGHTNESS = 0.78f
private const val LIGHT_MIX = 0.16f
private const val DARK_MIX = 0.22f
private const val LETTER_RATIO = 0.36f
