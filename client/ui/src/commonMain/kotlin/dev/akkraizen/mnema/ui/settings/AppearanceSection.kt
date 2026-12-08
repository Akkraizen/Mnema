package dev.akkraizen.mnema.ui.settings

import dev.akkraizen.mnema.ui.components.asHeading
import kotlin.math.roundToInt
import dev.akkraizen.mnema.core.vault.TextSize
import dev.akkraizen.mnema.core.vault.ListDensity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.materialkolor.dynamicColorScheme
import com.materialkolor.dynamiccolor.ColorSpec
import dev.akkraizen.mnema.core.vault.AccentColor
import dev.akkraizen.mnema.core.vault.Appearance
import dev.akkraizen.mnema.core.vault.PaletteVariant
import dev.akkraizen.mnema.core.vault.ThemeMode
import dev.akkraizen.mnema.presentation.settings.AppearanceIntent
import dev.akkraizen.mnema.ui.components.CardPadding
import dev.akkraizen.mnema.ui.components.SectionVerticalPadding
import dev.akkraizen.mnema.ui.resources.*
import dev.akkraizen.mnema.ui.theme.isDark
import dev.akkraizen.mnema.ui.theme.seed
import dev.akkraizen.mnema.ui.theme.style
import dev.akkraizen.mnema.ui.theme.systemSeedColor
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource

@Composable
internal fun AppearanceSection(appearance: Appearance, onIntent: (AppearanceIntent) -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = CardPadding, vertical = SectionVerticalPadding),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Icon(vectorResource(Res.drawable.ic_palette), contentDescription = null)
            Text(stringResource(Res.string.appearance_title), style = MaterialTheme.typography.titleMediumEmphasized, modifier = Modifier.asHeading())
        }
        Text(stringResource(Res.string.appearance_mode), style = MaterialTheme.typography.bodyMedium)
        ModeChoices(appearance.mode) { onIntent(AppearanceIntent.SetMode(it)) }
        Text(stringResource(Res.string.appearance_accent), style = MaterialTheme.typography.bodyMedium)
        AccentChoices(appearance) { onIntent(AppearanceIntent.SetAccent(it)) }
        Text(stringResource(Res.string.appearance_palette), style = MaterialTheme.typography.bodyMedium)
        PaletteChoices(appearance) { onIntent(AppearanceIntent.SetPalette(it)) }
        Text(stringResource(Res.string.appearance_density), style = MaterialTheme.typography.bodyMedium)
        ConnectedChoices(ListDensity.entries, appearance.density, label = { stringResource(it.label) }) { onIntent(AppearanceIntent.SetDensity(it)) }
        Text(stringResource(Res.string.appearance_text_size), style = MaterialTheme.typography.bodyMedium)
        ConnectedChoices(TextSize.entries, appearance.textSize, label = { stringResource(Res.string.text_size_value, (it.scale * PERCENT).roundToInt()) }) { onIntent(AppearanceIntent.SetTextSize(it)) }
    }
}

@Composable
private fun <T> ConnectedChoices(options: List<T>, selected: T, label: @Composable (T) -> String, onSelect: (T) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
        options.forEachIndexed { index, option ->
            ToggleButton(
                checked = selected == option,
                onCheckedChange = { onSelect(option) },
                shapes = when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                colors = choiceColors(),
                modifier = Modifier.weight(1f),
            ) {
                Text(label(option), maxLines = 1)
            }
        }
    }
}

private val ListDensity.label: StringResource
    get() = when (this) {
        ListDensity.COMFORTABLE -> Res.string.density_comfortable
        ListDensity.COMPACT -> Res.string.density_compact
    }

private const val PERCENT = 100

@Composable
private fun ModeChoices(selected: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    val modes = ThemeMode.entries
    Row(horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
        modes.forEachIndexed { index, mode ->
            ToggleButton(
                checked = selected == mode,
                onCheckedChange = { onSelect(mode) },
                shapes = when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    modes.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                colors = choiceColors(),
                modifier = Modifier.weight(1f),
            ) {
                Icon(vectorResource(mode.icon), contentDescription = null, modifier = Modifier.padding(end = 6.dp).size(18.dp))
                Text(stringResource(mode.label), maxLines = 1)
            }
        }
    }
}

@Composable
private fun AccentChoices(appearance: Appearance, onSelect: (AccentColor) -> Unit) {
    val systemSeed = systemSeedColor()
    val choices = AccentColor.entries.filter { it != AccentColor.SYSTEM || systemSeed != null }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        choices.forEach { accent ->
            val seed = accent.seed ?: systemSeed ?: return@forEach
            val preview = remember(seed, appearance.palette) {
                dynamicColorScheme(seed, isDark = false, style = appearance.palette.style, specVersion = ColorSpec.SpecVersion.SPEC_2025)
            }
            AccentSwatch(
                container = preview.primary,
                content = preview.onPrimary,
                label = stringResource(accent.label),
                selected = appearance.accent == accent,
                system = accent == AccentColor.SYSTEM,
                onClick = { onSelect(accent) },
            )
        }
    }
}

@Composable
private fun AccentSwatch(container: Color, content: Color, label: String, selected: Boolean, system: Boolean, onClick: () -> Unit) {
    val motion = MaterialTheme.motionScheme
    val rotation by animateFloatAsState(if (selected) SELECTED_ROTATION else 0f, motion.defaultSpatialSpec(), label = "swatchRotation")
    val scale by animateFloatAsState(if (selected) 1f else UNSELECTED_SCALE, motion.fastSpatialSpec(), label = "swatchScale")
    val shape = if (selected) MaterialShapes.Cookie9Sided.toShape() else CircleShape
    Surface(
        onClick = onClick,
        shape = shape,
        color = container,
        modifier = Modifier
            .size(SWATCH_SIZE)
            .graphicsLayer {
                rotationZ = rotation
                scaleX = scale
                scaleY = scale
            }
            .semantics {
                contentDescription = label
                role = Role.RadioButton
                this.selected = selected
            },
    ) {
        Box(contentAlignment = Alignment.Center) {
            AnimatedVisibility(selected || system) {
                Icon(
                    imageVector = vectorResource(if (selected) Res.drawable.ic_check else Res.drawable.ic_brightness_auto),
                    contentDescription = null,
                    tint = content,
                    modifier = Modifier.graphicsLayer { rotationZ = -rotation },
                )
            }
        }
    }
}

@Composable
private fun PaletteChoices(appearance: Appearance, onSelect: (PaletteVariant) -> Unit) {
    val dark = appearance.mode.isDark()
    val seed = appearance.accent.seed ?: systemSeedColor() ?: MaterialTheme.colorScheme.primary
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PaletteVariant.entries.forEach { palette ->
            val preview = remember(seed, dark, palette) {
                dynamicColorScheme(seed, dark, style = palette.style, specVersion = ColorSpec.SpecVersion.SPEC_2025)
            }
            val selected = appearance.palette == palette
            val colors = MaterialTheme.colorScheme
            val tile = if (selected) colors.primaryContainer else unselectedChoiceColor()
            Surface(
                onClick = { onSelect(palette) },
                shape = MaterialTheme.shapes.large,
                color = tile,
                contentColor = if (selected) colors.onPrimaryContainer else colors.onSurface,
                modifier = Modifier
                    .semantics {
                        role = Role.RadioButton
                        this.selected = selected
                    },
            ) {
                Row(
                    Modifier.padding(start = 10.dp, end = 14.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PaletteDots(listOf(preview.primary, preview.secondary, preview.tertiary), tile, if (selected) colors.onPrimaryContainer else colors.outline)
                    Text(stringResource(palette.label), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun PaletteDots(colors: List<Color>, background: Color, ring: Color) {
    Box(Modifier.size(width = DOT_SIZE + DOT_STEP * (colors.size - 1), height = DOT_SIZE)) {
        colors.forEachIndexed { index, color ->
            Box(
                Modifier
                    .offset(x = DOT_STEP * index)
                    .size(DOT_SIZE)
                    .border(1.dp, background, CircleShape)
                    .padding(1.dp)
                    .border(1.dp, ring, CircleShape)
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}

private val ThemeMode.icon: DrawableResource
    get() = when (this) {
        ThemeMode.SYSTEM -> Res.drawable.ic_brightness_auto
        ThemeMode.LIGHT -> Res.drawable.ic_light_mode
        ThemeMode.DARK -> Res.drawable.ic_dark_mode
    }

private val ThemeMode.label: StringResource
    get() = when (this) {
        ThemeMode.SYSTEM -> Res.string.mode_system
        ThemeMode.LIGHT -> Res.string.mode_light
        ThemeMode.DARK -> Res.string.mode_dark
    }

private val AccentColor.label: StringResource
    get() = when (this) {
        AccentColor.SYSTEM -> Res.string.accent_system
        AccentColor.TEAL -> Res.string.accent_teal
        AccentColor.BLUE -> Res.string.accent_blue
        AccentColor.VIOLET -> Res.string.accent_violet
        AccentColor.PINK -> Res.string.accent_pink
        AccentColor.RED -> Res.string.accent_red
        AccentColor.ORANGE -> Res.string.accent_orange
        AccentColor.YELLOW -> Res.string.accent_yellow
        AccentColor.GREEN -> Res.string.accent_green
    }

private val PaletteVariant.label: StringResource
    get() = when (this) {
        PaletteVariant.EXPRESSIVE -> Res.string.palette_expressive
        PaletteVariant.TONAL -> Res.string.palette_tonal
        PaletteVariant.VIBRANT -> Res.string.palette_vibrant
        PaletteVariant.NEUTRAL -> Res.string.palette_neutral
    }

private val SWATCH_SIZE = 48.dp
private val DOT_SIZE = 20.dp
private val DOT_STEP = 12.dp
private const val SELECTED_ROTATION = 40f
private const val UNSELECTED_SCALE = 0.86f
