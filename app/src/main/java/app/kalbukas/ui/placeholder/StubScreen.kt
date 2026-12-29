package app.kalbukas.ui.placeholder

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.kalbukas.R
import app.kalbukas.domain.model.ThemeMode
import app.kalbukas.ui.components.KalbukasStageHeader
import app.kalbukas.ui.components.PlaceholderContent
import app.kalbukas.ui.components.StageIconButton
import app.kalbukas.ui.theme.KalbukasTheme

/** Full-screen stub for routes whose feature arrives in a later phase. */
@Composable
fun StubScreen(
    title: String,
    body: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    detail: String? = null,
) {
    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            KalbukasStageHeader(
                title = title,
                collapseFraction = 1f,
                compactOnly = true,
                navigationIcon = {
                    StageIconButton(
                        iconRes = R.drawable.ic_back,
                        contentDescription = stringResource(R.string.action_back),
                        onClick = onBack,
                    )
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(top = 48.dp)) {
            PlaceholderContent(
                icon = R.drawable.ic_construction,
                title = stringResource(R.string.stub_title),
                body = body,
            )
            if (detail != null) {
                Text(
                    detail,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.padding(horizontal = 32.dp),
                )
            }
        }
    }
}

@Preview(name = "Light")
@Composable
private fun StubScreenLightPreview() {
    KalbukasTheme(ThemeMode.LIGHT) { StubScreen("Урок", "Упражнения появятся в Фазе 2.", onBack = {}) }
}

@Preview(name = "Dark")
@Composable
private fun StubScreenDarkPreview() {
    KalbukasTheme(ThemeMode.DARK) { StubScreen("Урок", "Упражнения появятся в Фазе 2.", onBack = {}) }
}
