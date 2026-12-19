package app.kalbukas.ui.about

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.kalbukas.BuildConfig
import app.kalbukas.R
import app.kalbukas.data.content.AssetSource
import app.kalbukas.di.IoDispatcher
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
                        )
                    }
            }
        }
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutRoute(
    onBack: () -> Unit,
    viewModel: AboutViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.profile_about)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painterResource(R.drawable.ic_back),
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium)
            Text(stringResource(R.string.about_version, BuildConfig.VERSION_NAME))
            Text(stringResource(R.string.about_body))
            Text(stringResource(R.string.settings_voice_ai), color = MaterialTheme.colorScheme.outline)
            Heading(stringResource(R.string.about_attribution))
            Card { Text(state.attribution, Modifier.padding(16.dp), style = MaterialTheme.typography.bodySmall) }
            Heading(stringResource(R.string.about_voice_license))
            Card {
                Text(
                    state.voiceLicense,
                    Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                )
            }
        }
    }
}

@Composable
private fun Heading(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
}
