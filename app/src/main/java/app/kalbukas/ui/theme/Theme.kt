package app.kalbukas.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import app.kalbukas.domain.model.ThemeMode
import app.kalbukas.domain.model.UserSettings

@Composable
fun KalbukasTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    colorTheme: String = UserSettings.DEFAULT_COLOR_THEME,
    content: @Composable () -> Unit,
) {
    val dark =
        when (themeMode) {
            ThemeMode.SYSTEM -> isSystemInDarkTheme()
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
        }
    val scheme =
        when (colorTheme) {
            "theme.baltic_night" -> if (dark) BalticNightDarkColors else BalticNightLightColors
            "theme.linen_meadow" -> if (dark) LinenMeadowDarkColors else LinenMeadowLightColors
            else -> if (dark) DarkColors else LightColors
        }
    CompositionLocalProvider(LocalKalbukasColors provides if (dark) DarkKalbukasColors else LightKalbukasColors) {
        MaterialTheme(
            colorScheme = scheme,
            typography = KalbukasTypography,
            shapes = KalbukasShapes,
            content = content,
        )
    }
}

object KalbukasTheme {
    val colors: KalbukasColors
        @Composable
        @ReadOnlyComposable
        get() = LocalKalbukasColors.current
}
