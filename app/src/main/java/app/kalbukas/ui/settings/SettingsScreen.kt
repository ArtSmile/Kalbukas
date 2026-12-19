package app.kalbukas.ui.settings

import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.tts.TextToSpeech
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalbukas.R
import app.kalbukas.domain.model.AnswerStrictness
import app.kalbukas.domain.model.ThemeMode
import app.kalbukas.domain.model.UserSettings
import app.kalbukas.platform.audio.SystemTtsStatus
import app.kalbukas.ui.theme.KalbukasTheme
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun SettingsRoute(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val sample = stringResource(R.string.voice_sample_text)
    SettingsScreen(
        state = state,
        onUpdate = viewModel::update,
        onPlaySample = { slow -> viewModel.playSample(sample, slow) },
        onInstallVoice = {
            try {
                context.startActivity(
                    Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            } catch (_: ActivityNotFoundException) {
                // No TTS engine offers an installer; the card already explains the situation.
            }
        },
        onBack = onBack,
    )
}

/** Answer checking, stress marks, voice and speaking (SPEC.md §4 DataStore `settings`). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: SettingsUiState,
    onUpdate: ((UserSettings) -> UserSettings) -> Unit,
    onPlaySample: (slow: Boolean) -> Unit,
    onInstallVoice: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = state.settings
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.profile_settings)) },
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
            Section(stringResource(R.string.settings_section_answers))
            Text(stringResource(R.string.settings_strictness), style = MaterialTheme.typography.titleMedium)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                AnswerStrictness.entries.forEachIndexed { i, value ->
                    SegmentedButton(
                        selected = s.answerStrictness == value,
                        onClick = { onUpdate { it.copy(answerStrictness = value) } },
                        shape = SegmentedButtonDefaults.itemShape(i, AnswerStrictness.entries.size),
                    ) {
                        Text(
                            stringResource(
                                if (value == AnswerStrictness.SOFT) {
                                    R.string.settings_strictness_soft
                                } else {
                                    R.string.settings_strictness_strict
                                },
                            ),
                        )
                    }
                }
            }
            Text(
                stringResource(
                    if (s.answerStrictness == AnswerStrictness.SOFT) {
                        R.string.settings_strictness_soft_body
                    } else {
                        R.string.settings_strictness_strict_body
                    },
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline,
            )
            SwitchRow(
                stringResource(R.string.settings_show_stress),
                stringResource(R.string.settings_show_stress_body),
                s.showStress,
            ) { v -> onUpdate { it.copy(showStress = v) } }
            SwitchRow(
                stringResource(R.string.settings_challenge),
                stringResource(R.string.settings_challenge_body),
                s.challengeMode,
            ) { v -> onUpdate { it.copy(challengeMode = v) } }

            Section(stringResource(R.string.settings_section_voice))
            SpeedSlider(stringResource(R.string.settings_speed, s.ttsSpeed.format()), s.ttsSpeed, SPEED_RANGE) { v ->
                onUpdate { it.copy(ttsSpeed = v) }
            }
            SpeedSlider(
                stringResource(R.string.settings_slow_speed, s.slowSpeed.format()),
                s.slowSpeed,
                SLOW_RANGE,
            ) { v ->
                onUpdate { it.copy(slowSpeed = v) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FilledTonalButton(
                    onClick = { onPlaySample(false) },
                ) { Text(stringResource(R.string.settings_voice_test)) }
                OutlinedButton(onClick = { onPlaySample(true) }) { Text(stringResource(R.string.exercise_listen_slow)) }
            }
            SwitchRow(
                stringResource(R.string.settings_autoplay),
                stringResource(R.string.settings_autoplay_body),
                s.autoplayAudio,
            ) { v -> onUpdate { it.copy(autoplayAudio = v) } }
            SwitchRow(
                stringResource(R.string.settings_speaking),
                stringResource(R.string.settings_speaking_body),
                s.speakingEnabled,
            ) { v -> onUpdate { it.copy(speakingEnabled = v) } }
            VoiceCard(state, onInstallVoice)
        }
    }
}

@Composable
private fun Section(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 8.dp).semantics { heading() },
    )
}

@Composable
private fun SwitchRow(
    title: String,
    body: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun SpeedSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    Column {
        Text(label, style = MaterialTheme.typography.titleMedium)
        val steps = ((range.endInclusive - range.start) / SPEED_STEP).roundToInt() - 1
        Slider(
            value = value.coerceIn(range),
            onValueChange = { onChange((it / SPEED_STEP).roundToInt() * SPEED_STEP) },
            valueRange = range,
            steps = steps,
        )
    }
}

@Composable
private fun VoiceCard(
    state: SettingsUiState,
    onInstallVoice: () -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.settings_voice_title), style = MaterialTheme.typography.titleMedium)
            Text(pluralStringResource(R.plurals.settings_voice_clips, state.clipCount, state.clipCount))
            Text(
                stringResource(R.string.settings_voice_ai),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline,
            )
            Text(
                stringResource(R.string.settings_tts_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 8.dp),
            )
            Text(
                stringResource(
                    when (state.ttsStatus) {
                        SystemTtsStatus.UNKNOWN -> R.string.settings_tts_checking
                        SystemTtsStatus.READY -> R.string.settings_tts_ready
                        SystemTtsStatus.LANGUAGE_MISSING -> R.string.settings_tts_missing
                        SystemTtsStatus.NO_ENGINE -> R.string.settings_tts_no_engine
                    },
                ),
            )
            if (state.ttsStatus == SystemTtsStatus.LANGUAGE_MISSING) {
                FilledTonalButton(onClick = onInstallVoice) { Text(stringResource(R.string.settings_tts_install)) }
            }
        }
    }
}

private fun Float.format(): String = String.format(Locale.forLanguageTag("ru"), "%.2f", this)

private const val SPEED_STEP = 0.05f
private val SPEED_RANGE = 0.6f..1.25f
private val SLOW_RANGE = 0.5f..0.9f

@Preview(name = "Light")
@Composable
private fun SettingsLightPreview() {
    KalbukasTheme(ThemeMode.LIGHT) {
        SettingsScreen(SettingsUiState(clipCount = 616, ttsStatus = SystemTtsStatus.LANGUAGE_MISSING), {}, {}, {}, {})
    }
}

@Preview(name = "Dark")
@Composable
private fun SettingsDarkPreview() {
    KalbukasTheme(ThemeMode.DARK) {
        SettingsScreen(SettingsUiState(clipCount = 616, ttsStatus = SystemTtsStatus.READY), {}, {}, {}, {})
    }
}
