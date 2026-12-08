package dev.akkraizen.mnema.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamicColorScheme
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.ktx.toDynamicScheme
import kotlin.test.Test
import kotlin.test.assertTrue

class LiftedDarkSurfacesTest {
    @Test
    fun `dark surfaces never fall to pure black and keep their order`() {
        PaletteStyle.entries.forEach { style ->
            val seed = Color(0xFF00696B)
            val generated = dynamicColorScheme(seed, isDark = true, style = style, specVersion = ColorSpec.SpecVersion.SPEC_2025)
            val neutral = seed.toDynamicScheme(true, style, specVersion = ColorSpec.SpecVersion.SPEC_2025).neutralPalette
            val scheme = generated.withLiftedSurfaces(neutral)
            val ladder = listOf(
                scheme.surfaceContainerLowest,
                scheme.surface,
                scheme.surfaceContainerLow,
                scheme.surfaceContainer,
                scheme.surfaceContainerHigh,
                scheme.surfaceContainerHighest,
                scheme.surfaceBright,
            )
            assertTrue(ladder.none { it == Color.Black }, "$style")
            assertTrue(ladder.zipWithNext().all { (lower, upper) -> lower.luminance() < upper.luminance() }, "$style")
            assertTrue(scheme.background == scheme.surface, "$style")
        }
    }
}
