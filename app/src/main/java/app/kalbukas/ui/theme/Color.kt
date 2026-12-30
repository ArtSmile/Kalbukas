package app.kalbukas.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// Unified palette inspired by ArtSmile/CV (warm sand, crisp white/obsidian, cobalt blue, bold black & vivid accents).
internal object Palette {
    val SandBg = Color(0xFFF4E9E1)
    val LightSurface = Color(0xFFEEF1F5)
    val White = Color(0xFFFFFFFF)
    val ObsidianBg = Color(0xFF0A0B0D)
    val ObsidianSurface = Color(0xFF16181C)
    val ObsidianVariant = Color(0xFF22252B)
    val Cobalt = Color(0xFF0072E3)
    val CobaltDark = Color(0xFF4DA3FF)
    val Navy = Color(0xFF004E9B)
    val InkBlack = Color(0xFF000000)
    val InkPill = Color(0xFF111111)
    val InkMuted = Color(0xFF54504D)
    val WhiteMuted = Color(0xFFB8BDC7)
    val Yellow = Color(0xFFFFB200)
    val Orange = Color(0xFFFF5C38)
    val OrangeDark = Color(0xFFD94423)
    val Red = Color(0xFFEA3737)
    val RedDark = Color(0xFFFF6B6B)
    val Purple = Color(0xFF8E4FE8)
    val PurpleDark = Color(0xFFC79DFC)
    val Green = Color(0xFF129E3B)
    val GreenDark = Color(0xFF1BE349)
    val PathTrack = Color(0xFFDDD2C9)
    val PathTrackDark = Color(0xFF2B2F37)
}

internal val LightColors =
    lightColorScheme(
        primary = Palette.Cobalt,
        onPrimary = Color.White,
        primaryContainer = Color(0xFFDCEBFF),
        onPrimaryContainer = Color(0xFF002C5C),
        secondary = Palette.InkPill,
        onSecondary = Color.White,
        secondaryContainer = Palette.LightSurface,
        onSecondaryContainer = Palette.InkBlack,
        tertiary = Palette.Purple,
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFEFE4FF),
        onTertiaryContainer = Color(0xFF2B0B52),
        background = Palette.SandBg,
        onBackground = Palette.InkBlack,
        surface = Palette.White,
        onSurface = Palette.InkBlack,
        surfaceVariant = Palette.LightSurface,
        onSurfaceVariant = Palette.InkMuted,
        surfaceContainerLowest = Palette.White,
        surfaceContainerLow = Palette.White,
        surfaceContainer = Palette.LightSurface,
        surfaceContainerHigh = Color(0xFFE4E9F0),
        surfaceContainerHighest = Color(0xFFDAE1EB),
        outline = Color(0xFF6B6560),
        outlineVariant = Color(0xFFD8CFC8),
        error = Palette.Red,
        onError = Color.White,
        errorContainer = Color(0xFFFFE4E4),
        onErrorContainer = Color(0xFF5F0A0A),
    )

internal val DarkColors =
    darkColorScheme(
        primary = Palette.CobaltDark,
        onPrimary = Color(0xFF001B3D),
        primaryContainer = Palette.Navy,
        onPrimaryContainer = Color(0xFFE3F0FF),
        secondary = Palette.Yellow,
        onSecondary = Color(0xFF1A1200),
        secondaryContainer = Color(0xFF3A2B00),
        onSecondaryContainer = Color(0xFFFFE08A),
        tertiary = Palette.PurpleDark,
        onTertiary = Color(0xFF2B0B52),
        tertiaryContainer = Color(0xFF42236E),
        onTertiaryContainer = Color(0xFFF0E3FF),
        background = Palette.ObsidianBg,
        onBackground = Color.White,
        surface = Palette.ObsidianSurface,
        onSurface = Color.White,
        surfaceVariant = Palette.ObsidianVariant,
        onSurfaceVariant = Palette.WhiteMuted,
        surfaceContainerLowest = Color(0xFF000000),
        surfaceContainerLow = Color(0xFF121417),
        surfaceContainer = Color(0xFF1C1F24),
        surfaceContainerHigh = Palette.ObsidianVariant,
        surfaceContainerHighest = Color(0xFF2D313A),
        outline = Color(0xFF6E737D),
        outlineVariant = Color(0xFF363940),
        error = Palette.RedDark,
        onError = Color(0xFF4F0606),
        errorContainer = Color(0xFF5A1414),
        onErrorContainer = Color(0xFFFFD6D6),
    )
