package app.nimbus.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Nimbus palette: quiet neutrals with colour reserved for weather. */
@Immutable
data class NimbusColors(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceRaised: Color,
    val text: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val divider: Color,
    val precip: Color,
    val precipSoft: Color,
    val accent: Color,
    /** Switches and selection marks. */
    val control: Color,
)

val LightNimbus = NimbusColors(
    isDark = false,
    background = Color(0xFFF6F5F2),
    surface = Color(0xFFFFFFFF),
    surfaceRaised = Color(0xFFEFEDE8),
    text = Color(0xFF15171A),
    textSecondary = Color(0xFF666B73),
    textTertiary = Color(0xFFA2A6AD),
    divider = Color(0xFFE6E3DD),
    precip = Color(0xFF3D86DA),
    precipSoft = Color(0x333D86DA),
    accent = Color(0xFFF2A93B),
    control = Color(0xFF1F9E87),
)

val DarkNimbus = NimbusColors(
    isDark = true,
    background = Color(0xFF0A0C0F),
    surface = Color(0xFF1B1F26),
    surfaceRaised = Color(0xFF262B34),
    text = Color(0xFFF1F2F4),
    textSecondary = Color(0xFF959BA5),
    textTertiary = Color(0xFF5D636D),
    divider = Color(0xFF30363F),
    precip = Color(0xFF5EA2F0),
    precipSoft = Color(0x405EA2F0),
    accent = Color(0xFFFFB84D),
    control = Color(0xFF2FB89F),
)

val GreyNimbus = DarkNimbus.copy(
    background = Color(0xFF1E1F22),
    surface = Color(0xFF2A2C30),
    surfaceRaised = Color(0xFF35383D),
    textTertiary = Color(0xFF6C727C),
    divider = Color(0xFF3E4147),
)

val LocalNimbusColors = staticCompositionLocalOf { DarkNimbus }

object Nimbus {
    val colors: NimbusColors @Composable get() = LocalNimbusColors.current
}

@Composable
fun NimbusTheme(dark: Boolean, grey: Boolean = false, content: @Composable () -> Unit) {
    val c = if (!dark) LightNimbus else if (grey) GreyNimbus else DarkNimbus
    val scheme = if (dark) {
        darkColorScheme(
            primary = c.precip, onPrimary = Color.White,
            background = c.background, onBackground = c.text,
            surface = c.surface, onSurface = c.text,
            surfaceVariant = c.surfaceRaised, onSurfaceVariant = c.textSecondary,
            surfaceContainer = c.surface, surfaceContainerHigh = c.surfaceRaised,
            surfaceContainerLow = c.surface, surfaceContainerHighest = c.surfaceRaised,
            outline = c.divider, outlineVariant = c.divider,
            secondaryContainer = c.surfaceRaised, onSecondaryContainer = c.text,
            error = Color(0xFFFF6B5E),
        )
    } else {
        lightColorScheme(
            primary = c.precip, onPrimary = Color.White,
            background = c.background, onBackground = c.text,
            surface = c.surface, onSurface = c.text,
            surfaceVariant = c.surfaceRaised, onSurfaceVariant = c.textSecondary,
            surfaceContainer = c.surface, surfaceContainerHigh = c.surfaceRaised,
            surfaceContainerLow = c.surface, surfaceContainerHighest = c.surfaceRaised,
            outline = c.divider, outlineVariant = c.divider,
            secondaryContainer = c.surfaceRaised, onSecondaryContainer = c.text,
            error = Color(0xFFD64535),
        )
    }
    CompositionLocalProvider(LocalNimbusColors provides c) {
        MaterialTheme(colorScheme = scheme, typography = NimbusTypography, content = content)
    }
}
