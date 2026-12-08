package dev.akkraizen.mnema.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.akkraizen.mnema.ui.resources.Res
import dev.akkraizen.mnema.ui.resources.ic_key_vertical_fill
import org.jetbrains.compose.resources.vectorResource

@Composable
internal fun BrandMark(modifier: Modifier = Modifier, diameter: Dp = 80.dp) {
    val colors = MaterialTheme.colorScheme
    val tile = if (colors.surface.luminance() < DARK_LUMINANCE) colors.primaryContainer else colors.primary
    Box(
        modifier
            .size(diameter)
            .background(tile, RoundedCornerShape(percent = CORNER_PERCENT)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = vectorResource(Res.drawable.ic_key_vertical_fill),
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(diameter * GLYPH_SCALE),
        )
    }
}

private const val CORNER_PERCENT = 28
private const val GLYPH_SCALE = 0.58f
private const val DARK_LUMINANCE = 0.5f
