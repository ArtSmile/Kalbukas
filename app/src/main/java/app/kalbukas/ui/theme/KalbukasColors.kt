package app.kalbukas.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import app.kalbukas.domain.model.GrammaticalCase

/** Colors outside the Material scheme: answer feedback, Baltic path surfaces and the seven case colors (SPEC.md §3.1). */
@Immutable
data class KalbukasColors(
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val onWarning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val streak: Color,
    val gintarai: Color,
    val lockedNode: Color,
    val pathTrack: Color,
    val pathTrackDone: Color,
    val unitBanner: Color,
    val onUnitBanner: Color,
    val amberRim: Color,
    val pineRim: Color,
    val lockedRim: Color,
    val bronze: Color,
    val silver: Color,
    val gold: Color,
    val themeDefaultSwatch: Color,
    val themeNightSwatch: Color,
    val themeMeadowSwatch: Color,
    val mascotFeather: Color,
    val mascotBelly: Color,
    val mascotBeak: Color,
    val mascotStraw: Color,
    val mascotEyeInk: Color,
    private val cases: Map<GrammaticalCase, Color>,
) {
    fun case(case: GrammaticalCase): Color = cases.getValue(case)
}

internal val LightKalbukasColors =
    KalbukasColors(
        success = Palette.Success,
        onSuccess = Color.White,
        successContainer = Palette.SuccessContainer,
        onSuccessContainer = Palette.OnSuccessContainer,
        warning = Palette.Warning,
        onWarning = Color.White,
        warningContainer = Palette.WarningContainer,
        onWarningContainer = Palette.OnWarningContainer,
        streak = Color(0xFFE0661B),
        gintarai = Palette.Amber,
        lockedNode = Color(0xFFD9D1C2),
        pathTrack = Palette.PathTrack,
        pathTrackDone = Palette.Pine,
        unitBanner = Palette.Pine,
        onUnitBanner = Color.White,
        amberRim = Palette.AmberRimLight,
        pineRim = Palette.PineRimLight,
        lockedRim = Palette.LockedRimLight,
        bronze = Color(0xFFB56E3E),
        silver = Color(0xFF7D8B97),
        gold = Color(0xFFD69A1C),
        themeDefaultSwatch = Palette.Amber,
        themeNightSwatch = Color(0xFF28558A),
        themeMeadowSwatch = Color(0xFF3E6CB5),
        mascotFeather = Color(0xFF256B56),
        mascotBelly = Color(0xFFF6EFE0),
        mascotBeak = Color(0xFFE29327),
        mascotStraw = Color(0xFFE6C87D),
        mascotEyeInk = Color(0xFF1A2226),
        cases =
            mapOf(
                GrammaticalCase.NOMINATIVE to Color(0xFF3B6EA8),
                GrammaticalCase.GENITIVE to Color(0xFF8E5BB5),
                GrammaticalCase.DATIVE to Color(0xFF2E8B7A),
                GrammaticalCase.ACCUSATIVE to Color(0xFFC0532B),
                GrammaticalCase.INSTRUMENTAL to Color(0xFFA3772A),
                GrammaticalCase.LOCATIVE to Color(0xFF3F7D3A),
                GrammaticalCase.VOCATIVE to Color(0xFFB23A5E),
            ),
    )

internal val DarkKalbukasColors =
    KalbukasColors(
        success = Palette.SuccessDark,
        onSuccess = Color(0xFF003919),
        successContainer = Palette.SuccessContainerDark,
        onSuccessContainer = Palette.OnSuccessContainerDark,
        warning = Palette.WarningDark,
        onWarning = Color(0xFF3E2400),
        warningContainer = Palette.WarningContainerDark,
        onWarningContainer = Palette.OnWarningContainerDark,
        streak = Color(0xFFFF9A52),
        gintarai = Palette.AmberLight,
        lockedNode = Color(0xFF3C454B),
        pathTrack = Palette.PathTrackDark,
        pathTrackDone = Palette.PineLight,
        unitBanner = Palette.PineContainerDark,
        onUnitBanner = Palette.PineContainer,
        amberRim = Palette.AmberRimDark,
        pineRim = Palette.PineRimDark,
        lockedRim = Palette.LockedRimDark,
        bronze = Color(0xFFE09F6B),
        silver = Color(0xFFB5C4D0),
        gold = Color(0xFFF4C553),
        themeDefaultSwatch = Palette.AmberLight,
        themeNightSwatch = Color(0xFF8AB8F0),
        themeMeadowSwatch = Color(0xFF9CBDF4),
        mascotFeather = Color(0xFF5FA990),
        mascotBelly = Color(0xFFEDE6D6),
        mascotBeak = Color(0xFFF2B45A),
        mascotStraw = Color(0xFFEDD18A),
        mascotEyeInk = Color(0xFF1A2226),
        cases =
            mapOf(
                GrammaticalCase.NOMINATIVE to Color(0xFF8DB4E2),
                GrammaticalCase.GENITIVE to Color(0xFFC9A6E6),
                GrammaticalCase.DATIVE to Color(0xFF7FD1C1),
                GrammaticalCase.ACCUSATIVE to Color(0xFFF0A07F),
                GrammaticalCase.INSTRUMENTAL to Color(0xFFE4C07A),
                GrammaticalCase.LOCATIVE to Color(0xFF94CE8D),
                GrammaticalCase.VOCATIVE to Color(0xFFEE93B0),
            ),
    )

val LocalKalbukasColors = staticCompositionLocalOf { LightKalbukasColors }
