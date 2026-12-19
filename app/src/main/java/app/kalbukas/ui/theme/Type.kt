package app.kalbukas.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp
import app.kalbukas.R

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

// Bundled OFL 1.1 variable fonts matching ArtSmile/CV (Playfair Display editorial serif + Onest geometric grotesk).
// Body styles stay on system sans-serif so Lithuanian combining stress accents (ė́, ū̃) remain 100% crisp.
@OptIn(ExperimentalTextApi::class)
val PlayfairDisplayFamily: FontFamily =
    FontFamily(
        Font(
            resId = R.font.playfair_display,
            weight = FontWeight.Bold,
            variationSettings = FontVariation.Settings(FontVariation.weight(700)),
        ),
        Font(
            resId = R.font.playfair_display,
            weight = FontWeight.ExtraBold,
            variationSettings = FontVariation.Settings(FontVariation.weight(800)),
        ),
    )

@OptIn(ExperimentalTextApi::class)
val OnestFamily: FontFamily =
    FontFamily(
        Font(
            resId = R.font.onest,
            weight = FontWeight.Normal,
            variationSettings = FontVariation.Settings(FontVariation.weight(400)),
        ),
        Font(
            resId = R.font.onest,
            weight = FontWeight.Medium,
            variationSettings = FontVariation.Settings(FontVariation.weight(500)),
        ),
        Font(
            resId = R.font.onest,
            weight = FontWeight.SemiBold,
            variationSettings = FontVariation.Settings(FontVariation.weight(600)),
        ),
        Font(
            resId = R.font.onest,
            weight = FontWeight.Bold,
            variationSettings = FontVariation.Settings(FontVariation.weight(700)),
        ),
    )

private val TightLineHeightStyle =
    LineHeightStyle(
        alignment = LineHeightStyle.Alignment.Center,
        trim = LineHeightStyle.Trim.Both,
    )

private val ModernDisplay =
    TextStyle(
        fontFamily = PlayfairDisplayFamily,
        fontFeatureSettings = "lnum",
        platformStyle = PlatformTextStyle(includeFontPadding = false),
        lineHeightStyle = TightLineHeightStyle,
    )

private val ModernUiFont =
    TextStyle(
        fontFamily = OnestFamily,
        platformStyle = PlatformTextStyle(includeFontPadding = false),
        lineHeightStyle = TightLineHeightStyle,
    )

internal val ModernTypography =
    KalbukasTypography.copy(
        displayMedium =
            ModernDisplay.copy(
                fontWeight = FontWeight.ExtraBold,
                fontSize = 40.sp,
                lineHeight = 46.sp,
                letterSpacing = (-1.2).sp,
            ),
        displaySmall =
            ModernDisplay.copy(
                fontWeight = FontWeight.ExtraBold,
                fontSize = 34.sp,
                lineHeight = 40.sp,
                letterSpacing = (-1.0).sp,
            ),
        headlineLarge =
            ModernDisplay.copy(
                fontWeight = FontWeight.ExtraBold,
                fontSize = 30.sp,
                lineHeight = 36.sp,
                letterSpacing = (-0.8).sp,
            ),
        headlineMedium =
            ModernDisplay.copy(
                fontWeight = FontWeight.ExtraBold,
                fontSize = 27.sp,
                lineHeight = 33.sp,
                letterSpacing = (-0.7).sp,
            ),
        headlineSmall =
            ModernDisplay.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 23.sp,
                lineHeight = 29.sp,
                letterSpacing = (-0.6).sp,
            ),
        titleLarge =
            ModernDisplay.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 21.sp,
                lineHeight = 27.sp,
                letterSpacing = (-0.5).sp,
            ),
        titleMedium =
            ModernUiFont.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                lineHeight = 23.sp,
                letterSpacing = (-0.1).sp,
            ),
        titleSmall =
            ModernUiFont.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                lineHeight = 20.sp,
            ),
        labelLarge =
            ModernUiFont.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                lineHeight = 20.sp,
            ),
        labelMedium =
            ModernUiFont.copy(
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                lineHeight = 16.sp,
            ),
        labelSmall =
            ModernUiFont.copy(
                fontWeight = FontWeight.Medium,
                fontSize = 11.sp,
                lineHeight = 15.sp,
            ),
    )
