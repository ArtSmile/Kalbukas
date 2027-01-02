package app.kalbukas.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp
import app.kalbukas.R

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

private val Display =
    TextStyle(
        fontFamily = PlayfairDisplayFamily,
        fontFeatureSettings = "lnum",
        platformStyle = PlatformTextStyle(includeFontPadding = false),
        lineHeightStyle = TightLineHeightStyle,
    )

private val UiFont =
    TextStyle(
        fontFamily = OnestFamily,
        platformStyle = PlatformTextStyle(includeFontPadding = false),
        lineHeightStyle = TightLineHeightStyle,
    )

private val BodyBase = TextStyle(fontFamily = FontFamily.SansSerif)

internal val KalbukasTypography =
    Typography(
        displayMedium =
            Display.copy(
                fontWeight = FontWeight.ExtraBold,
                fontSize = 40.sp,
                lineHeight = 46.sp,
                letterSpacing = (-1.2).sp,
            ),
        displaySmall =
            Display.copy(
                fontWeight = FontWeight.ExtraBold,
                fontSize = 34.sp,
                lineHeight = 40.sp,
                letterSpacing = (-1.0).sp,
            ),
        headlineLarge =
            Display.copy(
                fontWeight = FontWeight.ExtraBold,
                fontSize = 30.sp,
                lineHeight = 36.sp,
                letterSpacing = (-0.8).sp,
            ),
        headlineMedium =
            Display.copy(
                fontWeight = FontWeight.ExtraBold,
                fontSize = 27.sp,
                lineHeight = 33.sp,
                letterSpacing = (-0.7).sp,
            ),
        headlineSmall =
            Display.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 23.sp,
                lineHeight = 29.sp,
                letterSpacing = (-0.6).sp,
            ),
        titleLarge =
            Display.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 21.sp,
                lineHeight = 27.sp,
                letterSpacing = (-0.5).sp,
            ),
        titleMedium =
            UiFont.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                lineHeight = 23.sp,
                letterSpacing = (-0.1).sp,
            ),
        titleSmall =
            UiFont.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                lineHeight = 20.sp,
            ),
        bodyLarge = BodyBase.copy(fontSize = 16.sp, lineHeight = 24.sp),
        bodyMedium = BodyBase.copy(fontSize = 14.sp, lineHeight = 21.sp),
        bodySmall = BodyBase.copy(fontSize = 12.sp, lineHeight = 18.sp),
        labelLarge =
            UiFont.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                lineHeight = 20.sp,
            ),
        labelMedium =
            UiFont.copy(
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                lineHeight = 16.sp,
            ),
        labelSmall =
            UiFont.copy(
                fontWeight = FontWeight.Medium,
                fontSize = 11.sp,
                lineHeight = 15.sp,
            ),
    )

/** Reusable domain text styles derived from the unified typography tokens. */
object KalbukasTextStyles {
    const val COMPACT_STAGE_TITLE_SP: Float = 22f
    const val EXPANDED_STAGE_TITLE_SP: Float = 27f
    const val UNIT_CARD_TITLE_SP: Float = 24f

    val compactStageTitle: TextStyle =
        Display.copy(
            fontWeight = FontWeight.ExtraBold,
            fontSize = 22.sp,
            lineHeight = 28.sp,
            letterSpacing = (-0.55).sp,
        )

    val unitCardTitle: TextStyle =
        Display.copy(
            fontWeight = FontWeight.ExtraBold,
            fontSize = 24.sp,
            lineHeight = 30.sp,
            letterSpacing = (-0.6).sp,
        )

    val pillLabel: TextStyle =
        UiFont.copy(
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            lineHeight = 15.sp,
            letterSpacing = 0.7.sp,
        )

    val storyLine: TextStyle =
        BodyBase.copy(
            fontSize = 18.sp,
            lineHeight = 27.sp,
            fontWeight = FontWeight.Medium,
        )

    val kickerUppercase: TextStyle =
        KalbukasTypography.labelSmall.copy(
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp,
        )

    val pillUppercase: TextStyle =
        KalbukasTypography.labelSmall.copy(
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.5.sp,
        )

    val streakSplashNumber: TextStyle =
        KalbukasTypography.displayLarge.copy(
            fontSize = 64.sp,
            lineHeight = 68.sp,
            fontWeight = FontWeight.ExtraBold,
        )

    val tableHeader: TextStyle =
        KalbukasTypography.labelMedium.copy(
            fontWeight = FontWeight.SemiBold,
            lineHeight = 16.sp,
            hyphens = Hyphens.Auto,
            lineBreak = LineBreak.Heading,
        )

    val tableCell: TextStyle =
        KalbukasTypography.bodySmall.copy(
            fontSize = 13.sp,
            lineHeight = 18.sp,
            hyphens = Hyphens.Auto,
            lineBreak = LineBreak.Heading,
            fontFeatureSettings = "tnum",
        )

    val tableCardLabel: TextStyle =
        KalbukasTypography.labelSmall.copy(
            fontWeight = FontWeight.Medium,
            lineHeight = 15.sp,
            hyphens = Hyphens.Auto,
        )

    val tableCardTitle: TextStyle =
        KalbukasTypography.bodyMedium.copy(
            fontWeight = FontWeight.SemiBold,
            lineHeight = 20.sp,
        )

    val tableCardValue: TextStyle =
        KalbukasTypography.bodySmall.copy(
            fontSize = 13.5.sp,
            lineHeight = 19.sp,
            fontFeatureSettings = "tnum",
        )

    val ratingButtonLabel: TextStyle =
        KalbukasTypography.labelLarge.copy(
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
        )

    val ratingIntervalLabel: TextStyle =
        KalbukasTypography.labelSmall.copy(
            fontWeight = FontWeight.SemiBold,
        )

    val vocabCardTranslation: TextStyle =
        KalbukasTypography.titleMedium.copy(
            fontSize = 18.sp,
            lineHeight = 24.sp,
            fontWeight = FontWeight.Medium,
        )

    val shadowingTranslation: TextStyle =
        KalbukasTypography.titleMedium.copy(
            fontSize = 16.sp,
            lineHeight = 22.sp,
            fontWeight = FontWeight.Normal,
        )

    val matchTileLabel: TextStyle =
        KalbukasTypography.bodyLarge.copy(
            fontWeight = FontWeight.Medium,
            lineHeight = 20.sp,
            hyphens = Hyphens.Auto,
            lineBreak = LineBreak.Heading,
        )

    fun statNumber(compact: Boolean): TextStyle =
        Display.copy(
            fontFeatureSettings = "lnum, tnum",
            fontWeight = FontWeight.ExtraBold,
            fontSize = if (compact) 24.sp else 28.sp,
            lineHeight = 30.sp,
            letterSpacing = (-0.5).sp,
        )
}
