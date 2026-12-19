package app.kalbukas.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// Brand palette (SPEC.md §6.2): warm amber, Baltic pine green, linen (light) and slate (dark).
internal object Palette {
    val Amber = Color(0xFFD98A1F)
    val AmberLight = Color(0xFFF2B45A)
    val AmberContainer = Color(0xFFFFDDB0)
    val AmberContainerDark = Color(0xFF5E3D07)
    val Pine = Color(0xFF1F5C4A)
    val PineLight = Color(0xFF6FB89F)
    val PineContainer = Color(0xFFB9E8D6)
    val PineContainerDark = Color(0xFF0F4334)
    val Linen = Color(0xFFF7F2E8)
    val LinenSurface = Color(0xFFFFFBF3)
    val LinenVariant = Color(0xFFEDE4D3)
    val Slate = Color(0xFF1C2124)
    val SlateSurface = Color(0xFF252B2F)
    val SlateVariant = Color(0xFF323A3F)
    val Ink = Color(0xFF22201C)
    val InkMuted = Color(0xFF5F5A51)
    val Mist = Color(0xFFE7E3DA)
    val MistMuted = Color(0xFFB2ADA3)
    val Error = Color(0xFFB3261E)
    val ErrorDark = Color(0xFFF2B8B5)
    val Success = Color(0xFF2E7D4F)
    val SuccessDark = Color(0xFF7DD3A0)
}

internal val LightColors =
    lightColorScheme(
        primary = Palette.Amber,
        onPrimary = Color.White,
        primaryContainer = Palette.AmberContainer,
        onPrimaryContainer = Color(0xFF3B2400),
        secondary = Palette.Pine,
        onSecondary = Color.White,
        secondaryContainer = Palette.PineContainer,
        onSecondaryContainer = Color(0xFF002117),
        tertiary = Color(0xFF3B6EA8),
        onTertiary = Color.White,
        background = Palette.Linen,
        onBackground = Palette.Ink,
        surface = Palette.LinenSurface,
        onSurface = Palette.Ink,
        surfaceVariant = Palette.LinenVariant,
        onSurfaceVariant = Palette.InkMuted,
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Palette.LinenSurface,
        surfaceContainer = Color(0xFFF3EDE1),
        surfaceContainerHigh = Palette.LinenVariant,
        surfaceContainerHighest = Color(0xFFE6DCC8),
        outline = Color(0xFF8A8377),
        outlineVariant = Color(0xFFD6CDBC),
        error = Palette.Error,
        onError = Color.White,
    )

internal val DarkColors =
    darkColorScheme(
        primary = Palette.AmberLight,
        onPrimary = Color(0xFF3B2400),
        primaryContainer = Palette.AmberContainerDark,
        onPrimaryContainer = Palette.AmberContainer,
        secondary = Palette.PineLight,
        onSecondary = Color(0xFF00382A),
        secondaryContainer = Palette.PineContainerDark,
        onSecondaryContainer = Palette.PineContainer,
        tertiary = Color(0xFF8DB4E2),
        onTertiary = Color(0xFF00315C),
        background = Palette.Slate,
        onBackground = Palette.Mist,
        surface = Palette.SlateSurface,
        onSurface = Palette.Mist,
        surfaceVariant = Palette.SlateVariant,
        onSurfaceVariant = Palette.MistMuted,
        surfaceContainerLowest = Color(0xFF161A1C),
        surfaceContainerLow = Palette.Slate,
        surfaceContainer = Palette.SlateSurface,
        surfaceContainerHigh = Palette.SlateVariant,
        surfaceContainerHighest = Color(0xFF3C454B),
        outline = Color(0xFF8C9499),
        outlineVariant = Color(0xFF41494E),
        error = Palette.ErrorDark,
        onError = Color(0xFF601410),
    )
