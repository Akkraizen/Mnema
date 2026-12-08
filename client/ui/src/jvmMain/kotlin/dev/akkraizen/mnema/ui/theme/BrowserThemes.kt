package dev.akkraizen.mnema.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.toArgb
import com.materialkolor.dynamicColorScheme
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.ktx.toDynamicScheme
import dev.akkraizen.mnema.core.browser.BrowserTheme
import dev.akkraizen.mnema.core.browser.ThemeRole
import dev.akkraizen.mnema.core.vault.Appearance

object BrowserThemes {
    fun of(appearance: Appearance): BrowserTheme = BrowserTheme(
        mode = appearance.mode,
        light = palette(appearance, dark = false),
        dark = palette(appearance, dark = true),
    )

    private fun palette(appearance: Appearance, dark: Boolean): Map<ThemeRole, Int> {
        val seed = appearance.accent.seed ?: WindowsAccent.read() ?: DefaultSeed
        val style = appearance.palette.style
        val generated = dynamicColorScheme(seed, dark, style = style, specVersion = ColorSpec.SpecVersion.SPEC_2025)
        val neutral = seed.toDynamicScheme(dark, style, specVersion = ColorSpec.SpecVersion.SPEC_2025).neutralPalette
        val scheme = if (dark) generated.withLiftedSurfaces(neutral) else generated
        return ThemeRole.entries.associateWith { scheme.colorOf(it).toArgb() }
    }

    private fun ColorScheme.colorOf(role: ThemeRole) = when (role) {
        ThemeRole.SURFACE -> surface
        ThemeRole.SURFACE_CONTAINER_LOWEST -> surfaceContainerLowest
        ThemeRole.SURFACE_CONTAINER -> surfaceContainer
        ThemeRole.SURFACE_CONTAINER_HIGH -> surfaceContainerHigh
        ThemeRole.SURFACE_CONTAINER_HIGHEST -> surfaceContainerHighest
        ThemeRole.ON_SURFACE -> onSurface
        ThemeRole.ON_SURFACE_VARIANT -> onSurfaceVariant
        ThemeRole.PRIMARY -> primary
        ThemeRole.ON_PRIMARY -> onPrimary
        ThemeRole.PRIMARY_CONTAINER -> primaryContainer
        ThemeRole.ON_PRIMARY_CONTAINER -> onPrimaryContainer
        ThemeRole.SECONDARY_CONTAINER -> secondaryContainer
        ThemeRole.ON_SECONDARY_CONTAINER -> onSecondaryContainer
        ThemeRole.OUTLINE_VARIANT -> outlineVariant
        ThemeRole.ERROR -> error
    }
}
