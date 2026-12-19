package app.kalbukas.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import app.kalbukas.domain.model.ThemeMode

@Composable
fun KalbukasTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val dark =
        when (themeMode) {
            ThemeMode.SYSTEM -> isSystemInDarkTheme()
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
        }
    val scheme = if (dark) DarkColors else LightColors
    val extraColors = if (dark) DarkKalbukasColors else LightKalbukasColors
    CompositionLocalProvider(LocalKalbukasColors provides extraColors) {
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
