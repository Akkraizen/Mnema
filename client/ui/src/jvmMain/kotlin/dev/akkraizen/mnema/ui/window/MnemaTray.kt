package dev.akkraizen.mnema.ui.window

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import dev.akkraizen.mnema.core.vault.Appearance
import dev.akkraizen.mnema.ui.components.BrandMark
import dev.akkraizen.mnema.ui.resources.Res
import dev.akkraizen.mnema.ui.resources.app_name
import dev.akkraizen.mnema.ui.resources.ic_lock
import dev.akkraizen.mnema.ui.resources.ic_open_in_new
import dev.akkraizen.mnema.ui.resources.ic_power_settings_new
import dev.akkraizen.mnema.ui.resources.ic_search
import dev.akkraizen.mnema.ui.resources.tray_quick_access
import dev.akkraizen.mnema.ui.resources.tray_hidden_text
import dev.akkraizen.mnema.ui.resources.tray_hidden_title
import dev.akkraizen.mnema.ui.resources.tray_lock
import dev.akkraizen.mnema.ui.resources.tray_open
import dev.akkraizen.mnema.ui.resources.tray_quit
import dev.akkraizen.mnema.ui.resources.tray_status_locked
import dev.akkraizen.mnema.ui.resources.tray_status_open
import dev.akkraizen.mnema.ui.theme.MnemaTheme
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource

val TrayMenuSize: DpSize
    get() = DpSize(TrayMenuWidth + TrayMenuShadow * 2, TrayMenuShadow * 2 + TrayMenuHeight)

@Composable
fun TrayMenu(
    appearance: Appearance,
    locked: Boolean,
    onOpen: () -> Unit,
    onLock: () -> Unit,
    onQuit: () -> Unit,
    onQuickAccess: () -> Unit = {},
    quickAccessHint: String? = null,
) {
    MnemaTheme(appearance) {
        val reveal = remember { Animatable(0f) }
        val spec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
        LaunchedEffect(Unit) { reveal.animateTo(1f, spec) }
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainer,
            shadowElevation = 4.dp,
            tonalElevation = 2.dp,
            modifier = Modifier
                .padding(TrayMenuShadow)
                .fillMaxSize()
                .graphicsLayer {
                    alpha = reveal.value.coerceIn(0f, 1f)
                    val scale = 0.92f + 0.08f * reveal.value
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = TransformOrigin(1f, 1f)
                },
        ) {
            Column(Modifier.padding(TrayMenuPadding)) {
                Row(
                    Modifier.fillMaxWidth().height(TrayHeaderHeight).padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    BrandMark(diameter = 24.dp)
                    Column {
                        Text(stringResource(Res.string.app_name), style = MaterialTheme.typography.labelLargeEmphasized)
                        Text(
                            stringResource(if (locked) Res.string.tray_status_locked else Res.string.tray_status_open),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Divider()
                TrayItem(Res.drawable.ic_open_in_new, stringResource(Res.string.tray_open), enabled = true, onClick = onOpen)
                TrayItem(Res.drawable.ic_search, stringResource(Res.string.tray_quick_access), enabled = true, onClick = onQuickAccess, hint = quickAccessHint)
                TrayItem(Res.drawable.ic_lock, stringResource(Res.string.tray_lock), enabled = !locked, onClick = onLock)
                Divider()
                TrayItem(Res.drawable.ic_power_settings_new, stringResource(Res.string.tray_quit), enabled = true, onClick = onQuit, danger = true)
            }
        }
    }
}

@Composable
fun trayHiddenMessage(): Pair<String, String> = stringResource(Res.string.tray_hidden_title) to stringResource(Res.string.tray_hidden_text)

@Composable
private fun Divider() {
    HorizontalDivider(Modifier.padding(vertical = TrayDividerPadding, horizontal = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun TrayItem(icon: DrawableResource, label: String, enabled: Boolean, onClick: () -> Unit, danger: Boolean = false, hint: String? = null) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val colors = MaterialTheme.colorScheme
    val content = when {
        !enabled -> colors.onSurface.copy(alpha = DISABLED_ALPHA)
        danger -> colors.error
        else -> colors.onSurface
    }
    val container = when {
        !enabled || !hovered -> Color.Transparent
        danger -> colors.error.copy(alpha = HOVER_ALPHA)
        else -> colors.onSurface.copy(alpha = HOVER_ALPHA)
    }
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = container,
        contentColor = content,
        modifier = Modifier
            .fillMaxWidth()
            .height(TrayItemHeight)
            .hoverable(interaction, enabled)
            .selectable(selected = false, enabled = enabled, role = Role.Button, interactionSource = interaction, indication = null, onClick = onClick),
    ) {
        Row(Modifier.padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(vectorResource(icon), contentDescription = null, modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1, modifier = Modifier.weight(1f))
            hint?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1) }
        }
    }
}

private val TrayMenuWidth = 264.dp
private val TrayMenuShadow = 8.dp
private val TrayMenuPadding = 8.dp
private val TrayHeaderHeight = 44.dp
private val TrayItemHeight = 34.dp
private val TrayDividerPadding = 3.dp
private val TrayMenuHeight = TrayMenuPadding * 2 + TrayHeaderHeight + (TrayDividerPadding * 2 + 1.dp) * 2 + TrayItemHeight * 4
private const val DISABLED_ALPHA = 0.38f
private const val HOVER_ALPHA = 0.1f
