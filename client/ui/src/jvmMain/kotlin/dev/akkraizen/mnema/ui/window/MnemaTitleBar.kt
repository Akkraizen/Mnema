package dev.akkraizen.mnema.ui.window

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowState
import dev.akkraizen.mnema.ui.resources.Res
import dev.akkraizen.mnema.ui.resources.app_name
import dev.akkraizen.mnema.ui.resources.title_demo
import org.jetbrains.compose.resources.stringResource

private val TitleBarHeight = 40.dp
private val ControlWidth = 46.dp
private val ControlInset = 4.dp
private val GlyphCorner = 2.dp
private val CloseHover = Color(0xFFE81123)

@Composable
fun MnemaTitleBar(windowState: WindowState, caption: CaptionArea, onClose: () -> Unit, demoPassword: String? = null) {
    Column(Modifier.fillMaxWidth().then(caption.bar())) {
        Row(
            Modifier.fillMaxWidth().height(TitleBarHeight).background(MaterialTheme.colorScheme.surfaceContainer),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier.weight(1f).fillMaxHeight().padding(start = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(Res.string.app_name),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (demoPassword != null) DemoBadge(demoPassword)
            }
            WindowButton(onClick = { windowState.isMinimized = true }, modifier = caption.control("minimize")) { color -> MinimizeGlyph(color) }
            WindowButton(onClick = windowState::toggleMaximized, modifier = caption.control("maximize")) { color ->
                if (windowState.isMaximized) RestoreGlyph(color) else MaximizeGlyph(color)
            }
            WindowButton(onClick = onClose, modifier = caption.control("close"), hoverColor = CloseHover, hoverContent = Color.White) { color -> CloseGlyph(color) }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

private val WindowState.isMaximized: Boolean
    get() = placement == WindowPlacement.Maximized

private fun WindowState.toggleMaximized() {
    placement = if (isMaximized) WindowPlacement.Floating else WindowPlacement.Maximized
}

@Composable
private fun DemoBadge(password: String) {
    Text(
        text = stringResource(Res.string.title_demo, password),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onTertiaryContainer,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.tertiaryContainer)
            .padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

@Composable
private fun WindowButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    hoverColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    hoverContent: Color = MaterialTheme.colorScheme.onSurface,
    glyph: @Composable BoxScope.(Color) -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    Box(
        modifier
            .width(ControlWidth)
            .fillMaxHeight()
            .hoverable(interaction)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(ControlInset)
            .background(if (hovered) hoverColor else Color.Transparent, MaterialTheme.shapes.small),
        contentAlignment = Alignment.Center,
    ) {
        glyph(if (hovered) hoverContent else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun MinimizeGlyph(color: Color) = Canvas(Modifier.size(10.dp)) {
    val y = size.height / 2
    drawLine(color, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
}

@Composable
private fun MaximizeGlyph(color: Color) = Canvas(Modifier.size(10.dp)) {
    drawRoundRect(color, cornerRadius = CornerRadius(GlyphCorner.toPx()), style = Stroke(width = 1.dp.toPx()))
}

@Composable
private fun RestoreGlyph(color: Color) = Canvas(Modifier.size(10.dp)) {
    val stroke = Stroke(width = 1.dp.toPx())
    val offset = 2.dp.toPx()
    val corner = GlyphCorner.toPx()
    drawRoundRect(color, topLeft = Offset(0f, offset), size = size.copy(size.width - offset, size.height - offset), cornerRadius = CornerRadius(corner), style = stroke)
    val back = Path().apply {
        moveTo(offset, 0f)
        lineTo(size.width - corner, 0f)
        quadraticTo(size.width, 0f, size.width, corner)
        lineTo(size.width, size.height - offset)
    }
    drawPath(back, color, style = stroke)
}

@Composable
private fun CloseGlyph(color: Color) = Canvas(Modifier.size(10.dp)) {
    val width = 1.dp.toPx()
    drawLine(color, Offset.Zero, Offset(size.width, size.height), strokeWidth = width)
    drawLine(color, Offset(size.width, 0f), Offset(0f, size.height), strokeWidth = width)
}
