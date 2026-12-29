package app.kalbukas.ui.about

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.kalbukas.BuildConfig
import app.kalbukas.R
import app.kalbukas.data.content.AssetSource
import app.kalbukas.di.IoDispatcher
import app.kalbukas.domain.model.ThemeMode
import app.kalbukas.ui.components.KalbukasStageHeader
import app.kalbukas.ui.components.StageIconButton
import app.kalbukas.ui.components.TintedPill
import app.kalbukas.ui.components.rememberKalbukasHaptics
import app.kalbukas.ui.theme.KalbukasTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class AboutUiState(
    val attribution: String = "",
    val voiceLicense: String = "",
    val supertonicLicense: String = "",
)

/** Shows the voice licence and attribution that NewGenLTU Open RAIL-D requires us to ship (SPEC.md ADR-3). */
@HiltViewModel
class AboutViewModel
    @Inject
    constructor(
        assets: AssetSource,
        @IoDispatcher io: CoroutineDispatcher,
    ) : ViewModel() {
        private val mutableState = MutableStateFlow(AboutUiState())
        val state: StateFlow<AboutUiState> = mutableState.asStateFlow()

        init {
            viewModelScope.launch {
                mutableState.value =
                    withContext(io) {
                        AboutUiState(
                            attribution = runCatching { assets.readText("licenses/ATTRIBUTION.md") }.getOrDefault(""),
                            voiceLicense = runCatching { assets.readText("licenses/LICENSE-VOICE") }.getOrDefault(""),
                            supertonicLicense =
                                runCatching { assets.readText("licenses/LICENSE-SUPERTONIC") }.getOrDefault(""),
                        )
                    }
            }
        }
    }

@Composable
fun AboutRoute(
    onBack: () -> Unit,
    viewModel: AboutViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    AboutScreen(state = state, onBack = onBack)
}

@Composable
fun AboutScreen(
    state: AboutUiState,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberKalbukasHaptics()
    val scheme = MaterialTheme.colorScheme
    val baltic = KalbukasTheme.colors
    var licenseExpanded by rememberSaveable { mutableStateOf(true) }
    var supertonicExpanded by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        modifier = modifier,
        containerColor = scheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            KalbukasStageHeader(
                title = stringResource(R.string.profile_about),
                collapseFraction = 1f,
                compactOnly = true,
                navigationIcon = {
                    StageIconButton(
                        iconRes = R.drawable.ic_back,
                        contentDescription = stringResource(R.string.action_back),
                        onClick = {
                            haptics.tap()
                            onBack()
                        },
                    )
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = scheme.surface,
                border = BorderStroke(1.dp, scheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = scheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, scheme.outlineVariant),
                        modifier = Modifier.size(72.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Image(
                                painter = painterResource(R.drawable.ic_launcher_foreground),
                                contentDescription = null,
                                modifier = Modifier.size(64.dp),
                            )
                        }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall)
                        Text(
                            stringResource(R.string.about_version, BuildConfig.VERSION_NAME),
                            style = MaterialTheme.typography.labelLarge,
                            color = scheme.onSurfaceVariant,
                        )
                        TintedPill(
                            text = stringResource(R.string.about_offline_badge),
                            containerColor = baltic.successContainer,
                            contentColor = baltic.onSuccessContainer,
                        )
                    }
                }
            }

            Text(
                stringResource(R.string.about_body),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(horizontal = 4.dp),
            )

            // Prominent AI-synthesized voice notice required by NewGenLTU Open RAIL-D 1.0 Attachment A c.
            Surface(
                shape = MaterialTheme.shapes.large,
                color = baltic.warningContainer,
                border = BorderStroke(1.dp, baltic.warning.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        painterResource(R.drawable.ic_volume),
                        contentDescription = null,
                        tint = baltic.warning,
                        modifier = Modifier.size(22.dp).padding(top = 2.dp),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            stringResource(R.string.about_ai_disclosure_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = baltic.onWarningContainer,
                        )
                        Text(
                            stringResource(R.string.about_ai_disclosure_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = baltic.onWarningContainer,
                        )
                    }
                }
            }

            Heading(stringResource(R.string.about_attribution))
            Surface(
                shape = MaterialTheme.shapes.large,
                color = scheme.surface,
                border = BorderStroke(1.dp, scheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    state.attribution,
                    Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            Heading(stringResource(R.string.about_voice_license))
            OutlinedButton(
                onClick = {
                    haptics.tap()
                    licenseExpanded = !licenseExpanded
                },
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text(
                    stringResource(
                        if (licenseExpanded) {
                            R.string.about_license_toggle_hide
                        } else {
                            R.string.about_license_toggle_show
                        },
                    ),
                )
            }
            AnimatedVisibility(
                visible = licenseExpanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically(),
            ) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = scheme.surface,
                    border = BorderStroke(1.dp, scheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        state.voiceLicense,
                        Modifier.horizontalScroll(rememberScrollState()).padding(16.dp),
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                    )
                }
            }

            if (state.supertonicLicense.isNotBlank()) {
                Heading(stringResource(R.string.about_supertonic_license))
                OutlinedButton(
                    onClick = {
                        haptics.tap()
                        supertonicExpanded = !supertonicExpanded
                    },
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text(
                        stringResource(
                            if (supertonicExpanded) {
                                R.string.about_license_toggle_hide
                            } else {
                                R.string.about_license_toggle_show
                            },
                        ),
                    )
                }
                AnimatedVisibility(
                    visible = supertonicExpanded,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically(),
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = scheme.surface,
                        border = BorderStroke(1.dp, scheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            state.supertonicLicense,
                            Modifier.horizontalScroll(rememberScrollState()).padding(16.dp),
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Heading(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(horizontal = 4.dp).semantics { heading() },
    )
}

private val previewAbout =
    AboutUiState(
        attribution =
            "Ingutė (lt_LT-ingute-medium), Robertas & Claude, grown from Reginutė.\n" +
                "LIEPA corpus (CC BY 4.0).",
        voiceLicense =
            "NewGenLTU Open RAIL-D License 1.0\n" +
                "Full license text shipped in assets/licenses/LICENSE-VOICE.",
        supertonicLicense =
            "BigScience Open RAIL-M License\n" +
                "Full license text shipped in assets/licenses/LICENSE-SUPERTONIC.",
    )

@Preview(name = "Light 360dp", widthDp = 360, showBackground = true)
@Composable
private fun AboutLightPreview() {
    KalbukasTheme(ThemeMode.LIGHT) { AboutScreen(previewAbout, {}) }
}

@Preview(name = "Dark 360dp", widthDp = 360, showBackground = true, backgroundColor = 0xFF1C2124)
@Composable
private fun AboutDarkPreview() {
    KalbukasTheme(ThemeMode.DARK) { AboutScreen(previewAbout, {}) }
}
