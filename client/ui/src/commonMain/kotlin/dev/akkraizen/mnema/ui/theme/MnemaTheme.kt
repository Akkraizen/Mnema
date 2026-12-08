package dev.akkraizen.mnema.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalRippleThemeConfiguration
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.RippleDefaults
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.materialkolor.DynamicMaterialExpressiveTheme
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.rememberDynamicMaterialThemeState
import dev.akkraizen.mnema.core.vault.Appearance
import dev.akkraizen.mnema.core.vault.ThemeMode

private val MnemaShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun MnemaTheme(appearance: Appearance = Appearance.DEFAULT, content: @Composable () -> Unit) {
    DynamicMaterialExpressiveTheme(
        state = rememberDynamicMaterialThemeState(
            seedColor = appearance.accent.resolveSeed(),
            isDark = appearance.mode.isDark(),
            style = appearance.palette.style,
            specVersion = ColorSpec.SpecVersion.SPEC_2025,
            modifyColorScheme = LiftedDarkSurfaces,
        ),
        motionScheme = MotionScheme.expressive(),
        shapes = MnemaShapes,
        animate = true,
        content = {
        val platformDensity = LocalDensity.current
        CompositionLocalProvider(
            LocalDensity provides Density(platformDensity.density, platformDensity.fontScale * appearance.textSize.scale),
            LocalRippleThemeConfiguration provides RippleDefaults.InsetFocusRingRippleThemeConfiguration,
            LocalListDensity provides appearance.density,
            content = content,
        )
    },
    )
}

@Composable
internal fun ThemeMode.isDark(): Boolean = when (this) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}
