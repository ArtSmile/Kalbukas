package app.kalbukas.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// System sans-serif (Roboto / Noto): reliable rendering of Lithuanian diacritics and stress marks (SPEC.md §6.2).
// Generous line heights give vertical headroom for ogoneks (ą ę į ų) and combining stress accents (ė́, ū̃).
private val Base = TextStyle(fontFamily = FontFamily.SansSerif)

internal val KalbukasTypography =
    Typography(
        displayMedium = Base.copy(fontWeight = FontWeight.Bold, fontSize = 40.sp, lineHeight = 48.sp),
        displaySmall = Base.copy(fontWeight = FontWeight.Bold, fontSize = 34.sp, lineHeight = 42.sp),
        headlineLarge = Base.copy(fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 38.sp),
        headlineMedium = Base.copy(fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 34.sp),
        headlineSmall = Base.copy(fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 30.sp),
        titleLarge = Base.copy(fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 28.sp),
        titleMedium = Base.copy(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 24.sp),
        titleSmall = Base.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
        bodyLarge = Base.copy(fontSize = 16.sp, lineHeight = 24.sp),
        bodyMedium = Base.copy(fontSize = 14.sp, lineHeight = 21.sp),
        bodySmall = Base.copy(fontSize = 12.sp, lineHeight = 18.sp),
        labelLarge = Base.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp),
        labelMedium = Base.copy(fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
        labelSmall = Base.copy(fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 16.sp),
    )

// Editorial serif display + crisp sans body inspired by ArtSmile/CV (Fraunces + Outfit),
// using system fonts so Lithuanian diacritics and stress marks stay crisp offline.
private val ModernDisplay = TextStyle(fontFamily = FontFamily.Serif)

internal val ModernTypography =
    KalbukasTypography.copy(
        displayMedium =
            ModernDisplay.copy(
                fontWeight = FontWeight.ExtraBold,
                fontSize = 40.sp,
                lineHeight = 46.sp,
                letterSpacing = (-1.0).sp,
            ),
        displaySmall =
            ModernDisplay.copy(
                fontWeight = FontWeight.ExtraBold,
                fontSize = 34.sp,
                lineHeight = 40.sp,
                letterSpacing = (-0.8).sp,
            ),
        headlineLarge =
            ModernDisplay.copy(
                fontWeight = FontWeight.ExtraBold,
                fontSize = 30.sp,
                lineHeight = 36.sp,
                letterSpacing = (-0.7).sp,
            ),
        headlineMedium =
            ModernDisplay.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 26.sp,
                lineHeight = 32.sp,
                letterSpacing = (-0.6).sp,
            ),
        headlineSmall =
            ModernDisplay.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                lineHeight = 28.sp,
                letterSpacing = (-0.5).sp,
            ),
        titleLarge =
            ModernDisplay.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                lineHeight = 26.sp,
                letterSpacing = (-0.4).sp,
            ),
    )
