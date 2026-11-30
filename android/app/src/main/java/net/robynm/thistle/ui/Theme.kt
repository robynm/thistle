// Thistle's colors from DESIGN.md: the light Thistle theme and the dark Dusk theme.
// Screens read them from `Thistle.colors`, never from MaterialTheme's scheme, which is
// only filled in so stock components (dialogs, menus, sheets) match.
package net.robynm.thistle.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import net.robynm.thistle.model.Kind

@Immutable
data class ThistleColors(
    val bg: Color,
    val surface: Color,
    val surface2: Color,
    val ink: Color,
    val muted: Color,
    val faint: Color,
    val line: Color,
    val dark: Boolean,
) {
    // Forest green, the one accent: primary buttons, the active tab, switches.
    val brand = Color(0xFF2E7D4F)
    // Text and icons on `brand`.
    val onBrand = Color(0xFFFFFFFF)
    val brandSoft = Color(0xFFD7EBDD)
    // Text and icons on a step color (and counter colors), which are all bright.
    val onKind = Color(0xFF17160F)

    // Colored text that reads on `bg`.
    fun kindInk(kind: Kind): Color = if (dark) {
        when (kind) {
            Kind.WORK -> Color(0xFFFF8A7E)
            Kind.REST -> Color(0xFF5FDC9B)
            Kind.WARMUP -> Color(0xFFB8A9FF)
            Kind.COOLDOWN -> Color(0xFF7CC8FF)
            Kind.READY -> Color(0xFFFFD45C)
        }
    } else {
        when (kind) {
            Kind.WORK -> Color(0xFFC93A2D)
            Kind.REST -> Color(0xFF17804B)
            Kind.WARMUP -> Color(0xFF6A4FE0)
            Kind.COOLDOWN -> Color(0xFF1A6FB0)
            Kind.READY -> Color(0xFF8A6500)
        }
    }
}

// The step colors are the same in both themes.
fun kindColor(kind: Kind): Color = when (kind) {
    Kind.WORK -> Color(0xFFFF5E4F)
    Kind.REST -> Color(0xFF2FCB7E)
    Kind.WARMUP -> Color(0xFFA08CFF)
    Kind.COOLDOWN -> Color(0xFF45B3FF)
    Kind.READY -> Color(0xFFFFC629)
}

// For notifications, which take a plain ARGB int.
fun kindFill(kind: Kind): Int = kindColor(kind).toArgb()

private val Light = ThistleColors(
    bg = Color(0xFFFFFFFF),
    surface = Color(0xFFF4F3EF),
    surface2 = Color(0xFFEBE9E3),
    ink = Color(0xFF17160F),
    muted = Color(0xFF6F6B62),
    faint = Color(0xFFA8A49B),
    line = Color(0xFFECEAE4),
    dark = false,
)

private val Dusk = ThistleColors(
    bg = Color(0xFF131210),
    surface = Color(0xFF1F1E1A),
    surface2 = Color(0xFF2A2924),
    ink = Color(0xFFF4F2EC),
    muted = Color(0xFFA09C92),
    faint = Color(0xFF6B675F),
    line = Color(0xFF2A2925),
    dark = true,
)

private val LocalColors = staticCompositionLocalOf { Light }

object Thistle {
    val colors: ThistleColors
        @Composable @ReadOnlyComposable get() = LocalColors.current
}

@Composable
fun ThistleTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val c = if (dark) Dusk else Light
    val base = if (c.dark) darkColorScheme() else lightColorScheme()
    val scheme = base.copy(
        primary = c.brand,
        onPrimary = c.onBrand,
        background = c.bg,
        onBackground = c.ink,
        surface = c.bg,
        onSurface = c.ink,
        surfaceVariant = c.surface,
        onSurfaceVariant = c.muted,
        surfaceContainer = c.surface,
        surfaceContainerHigh = c.bg,
        surfaceContainerLow = c.bg,
        outline = c.line,
    )
    CompositionLocalProvider(LocalColors provides c) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
