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
    val ErrorContainer = Color(0xFFF9E5E3)
    val OnErrorContainer = Color(0xFF5A120E)
    val ErrorDark = Color(0xFFF2B8B5)
    val ErrorContainerDark = Color(0xFF4C1F1D)
    val OnErrorContainerDark = Color(0xFFF9D8D6)
    val Success = Color(0xFF2E7D4F)
    val SuccessContainer = Color(0xFFE3F2E9)
    val OnSuccessContainer = Color(0xFF103A22)
    val SuccessDark = Color(0xFF7DD3A0)
    val SuccessContainerDark = Color(0xFF1A3A29)
    val OnSuccessContainerDark = Color(0xFFC4F1D6)
    val Warning = Color(0xFFB66A0C)
    val WarningContainer = Color(0xFFFDF1DC)
    val OnWarningContainer = Color(0xFF472800)
    val WarningDark = Color(0xFFF4BA66)
    val WarningContainerDark = Color(0xFF443011)
    val OnWarningContainerDark = Color(0xFFFCE2B8)
    val PathTrack = Color(0xFFD8CEBC)
    val PathTrackDark = Color(0xFF3A4348)
    val AmberRimLight = Color(0xFFB06B10)
    val AmberRimDark = Color(0xFFB67E2B)
    val PineRimLight = Color(0xFF133E31)
    val PineRimDark = Color(0xFF0A2C22)
    val LockedRimLight = Color(0xFFBFB5A3)
    val LockedRimDark = Color(0xFF293035)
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
        errorContainer = Palette.ErrorContainer,
        onErrorContainer = Palette.OnErrorContainer,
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
        errorContainer = Palette.ErrorContainerDark,
        onErrorContainer = Palette.OnErrorContainerDark,
    )

// Built-in theme: "modern" — inspired by ArtSmile/CV (warm sand, crisp white/obsidian, cobalt blue, bold black & vivid accents).
internal object ModernPalette {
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
    val Red = Color(0xFFEA3737)
    val RedDark = Color(0xFFFF6B6B)
    val Purple = Color(0xFF8E4FE8)
    val PurpleDark = Color(0xFFC79DFC)
    val Green = Color(0xFF129E3B)
    val GreenDark = Color(0xFF1BE349)
    val PathTrack = Color(0xFFDDD2C9)
    val PathTrackDark = Color(0xFF2B2F37)
}

internal val ModernLightColors =
    lightColorScheme(
        primary = ModernPalette.Cobalt,
        onPrimary = Color.White,
        primaryContainer = Color(0xFFDCEBFF),
        onPrimaryContainer = Color(0xFF002C5C),
        secondary = ModernPalette.InkPill,
        onSecondary = Color.White,
        secondaryContainer = ModernPalette.LightSurface,
        onSecondaryContainer = ModernPalette.InkBlack,
        tertiary = ModernPalette.Purple,
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFEFE4FF),
        onTertiaryContainer = Color(0xFF2B0B52),
        background = ModernPalette.SandBg,
        onBackground = ModernPalette.InkBlack,
        surface = ModernPalette.White,
        onSurface = ModernPalette.InkBlack,
        surfaceVariant = ModernPalette.LightSurface,
        onSurfaceVariant = ModernPalette.InkMuted,
        surfaceContainerLowest = ModernPalette.White,
        surfaceContainerLow = ModernPalette.White,
        surfaceContainer = ModernPalette.LightSurface,
        surfaceContainerHigh = Color(0xFFE4E9F0),
        surfaceContainerHighest = Color(0xFFDAE1EB),
        outline = Color(0xFF6B6560),
        outlineVariant = Color(0xFFD8CFC8),
        error = ModernPalette.Red,
        onError = Color.White,
        errorContainer = Color(0xFFFFE4E4),
        onErrorContainer = Color(0xFF5F0A0A),
    )

internal val ModernDarkColors =
    darkColorScheme(
        primary = ModernPalette.CobaltDark,
        onPrimary = Color(0xFF001B3D),
        primaryContainer = ModernPalette.Navy,
        onPrimaryContainer = Color(0xFFE3F0FF),
        secondary = ModernPalette.Yellow,
        onSecondary = Color(0xFF1A1200),
        secondaryContainer = Color(0xFF3A2B00),
        onSecondaryContainer = Color(0xFFFFE08A),
        tertiary = ModernPalette.PurpleDark,
        onTertiary = Color(0xFF2B0B52),
        tertiaryContainer = Color(0xFF42236E),
        onTertiaryContainer = Color(0xFFF0E3FF),
        background = ModernPalette.ObsidianBg,
        onBackground = Color.White,
        surface = ModernPalette.ObsidianSurface,
        onSurface = Color.White,
        surfaceVariant = ModernPalette.ObsidianVariant,
        onSurfaceVariant = ModernPalette.WhiteMuted,
        surfaceContainerLowest = Color(0xFF000000),
        surfaceContainerLow = Color(0xFF121417),
        surfaceContainer = Color(0xFF1C1F24),
        surfaceContainerHigh = ModernPalette.ObsidianVariant,
        surfaceContainerHighest = Color(0xFF2D313A),
        outline = Color(0xFF6E737D),
        outlineVariant = Color(0xFF363940),
        error = ModernPalette.RedDark,
        onError = Color(0xFF4F0606),
        errorContainer = Color(0xFF5A1414),
        onErrorContainer = Color(0xFFFFD6D6),
    )
