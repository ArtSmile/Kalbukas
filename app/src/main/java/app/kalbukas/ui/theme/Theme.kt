package app.kalbukas.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import app.kalbukas.domain.model.AppThemeStyle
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
    val style = AppThemeStyle.fromId(colorTheme)
    val scheme =
        when (style) {
            AppThemeStyle.CLASSIC -> if (dark) DarkColors else LightColors
            AppThemeStyle.MODERN -> if (dark) ModernDarkColors else ModernLightColors
        }
    val extraColors =
        when (style) {
            AppThemeStyle.CLASSIC -> if (dark) DarkKalbukasColors else LightKalbukasColors
            AppThemeStyle.MODERN -> if (dark) ModernDarkKalbukasColors else ModernLightKalbukasColors
        }
    val typography =
        when (style) {
            AppThemeStyle.CLASSIC -> KalbukasTypography
            AppThemeStyle.MODERN -> ModernTypography
        }
    val shapes =
        when (style) {
            AppThemeStyle.CLASSIC -> KalbukasShapes
            AppThemeStyle.MODERN -> ModernShapes
        }
    CompositionLocalProvider(LocalKalbukasColors provides extraColors) {
        MaterialTheme(
            colorScheme = scheme,
            typography = typography,
            shapes = shapes,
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
