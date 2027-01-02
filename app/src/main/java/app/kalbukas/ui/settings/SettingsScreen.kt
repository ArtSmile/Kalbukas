package app.kalbukas.ui.settings

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalbukas.R
import app.kalbukas.domain.model.AnswerStrictness
import app.kalbukas.domain.model.ThemeMode
import app.kalbukas.domain.model.UserSettings
import app.kalbukas.domain.update.ReleaseInfo
import app.kalbukas.domain.update.UpdateState
import app.kalbukas.platform.audio.SystemTtsStatus
import app.kalbukas.ui.components.KalbukasCard
import app.kalbukas.ui.components.KalbukasStageHeader
import app.kalbukas.ui.components.StageIconButton
import app.kalbukas.ui.components.rememberKalbukasHaptics
import app.kalbukas.ui.theme.KalbukasTheme
import app.kalbukas.ui.update.formatMegabytes
import app.kalbukas.ui.update.rememberApkInstallLauncher
import app.kalbukas.ui.update.updateErrorMessage
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun SettingsRoute(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val haptics = rememberKalbukasHaptics()
    val sample = stringResource(R.string.voice_sample_text)
    val msgInstallErrFmt = stringResource(R.string.update_err_install)
    val msgResetDone = stringResource(R.string.settings_reset_done)
    val msgModulesUnlocked = stringResource(R.string.settings_unlock_all_done)

    var autoInstallAfterDownload by remember { mutableStateOf(false) }

    val installLauncher = rememberApkInstallLauncher { viewModel.notifyInstallError(it) }

    LaunchedEffect(state.updateState, autoInstallAfterDownload) {
        if (autoInstallAfterDownload && state.updateState is UpdateState.ReadyToInstall) {
            autoInstallAfterDownload = false
            installLauncher(File((state.updateState as UpdateState.ReadyToInstall).filePath))
        } else if (state.updateState is UpdateState.Error) {
            autoInstallAfterDownload = false
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is SettingsEffect.UpdateInstallError -> {
                    haptics.reject()
                    snackbar.showSnackbar(String.format(Locale.ROOT, msgInstallErrFmt, effect.message))
                }

                SettingsEffect.ProgressReset -> {
                    haptics.confirm()
                    snackbar.showSnackbar(msgResetDone)
                }

                SettingsEffect.ModulesUnlocked -> {
                    haptics.confirm()
                    snackbar.showSnackbar(msgModulesUnlocked)
                }
            }
        }
    }

    val notificationPermissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            viewModel.update { it.copy(notificationsEnabled = granted) }
        }

    SettingsScreen(
        state = state,
        snackbarHostState = snackbar,
        onUpdate = viewModel::update,
        onToggleNotifications = { enabled ->
            if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                viewModel.update { it.copy(notificationsEnabled = enabled) }
            }
        },
        onCheckUpdates = viewModel::checkForUpdates,
        onDownloadUpdate = { release ->
            autoInstallAfterDownload = true
            viewModel.downloadUpdate(release)
        },
        onInstallUpdate = installLauncher,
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
        onUnlockAllModules = viewModel::unlockAllModules,
        onResetProgress = viewModel::resetProgress,
        onBack = onBack,
    )
}

/** Answer checking, stress marks, voice, reminders and OTA updates (SPEC.md §4, §7, §9). */
@Composable
fun SettingsScreen(
    state: SettingsUiState,
    snackbarHostState: SnackbarHostState,
    onUpdate: ((UserSettings) -> UserSettings) -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onCheckUpdates: () -> Unit,
    onDownloadUpdate: (ReleaseInfo) -> Unit,
    onInstallUpdate: (File) -> Unit,
    onPlaySample: (slow: Boolean) -> Unit,
    onInstallVoice: () -> Unit,
    onUnlockAllModules: () -> Unit,
    onResetProgress: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = state.settings
    var showResetDialog by remember { mutableStateOf(false) }
    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            KalbukasStageHeader(
                title = stringResource(R.string.profile_settings),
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
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Section(stringResource(R.string.profile_theme))
            val themeModes =
                listOf(
                    ThemeMode.SYSTEM to R.string.theme_system,
                    ThemeMode.LIGHT to R.string.theme_light,
                    ThemeMode.DARK to R.string.theme_dark,
                )
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                themeModes.forEachIndexed { index, (mode, label) ->
                    SegmentedButton(
                        selected = s.themeMode == mode,
                        onClick = { onUpdate { it.copy(themeMode = mode) } },
                        shape = SegmentedButtonDefaults.itemShape(index, themeModes.size),
                    ) { Text(stringResource(label)) }
                }
            }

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

            Section(stringResource(R.string.settings_section_reminders))
            SwitchRow(
                stringResource(R.string.settings_reminders_enabled),
                stringResource(R.string.settings_reminders_body),
                s.notificationsEnabled,
                onToggleNotifications,
            )
            if (s.notificationsEnabled) {
                Text(
                    stringResource(R.string.settings_reminder_time, formatMinute(s.reminderMinuteOfDay)),
                    style = MaterialTheme.typography.titleSmall,
                )
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    REMINDER_PRESETS.forEachIndexed { i, mins ->
                        SegmentedButton(
                            selected = s.reminderMinuteOfDay == mins,
                            onClick = { onUpdate { it.copy(reminderMinuteOfDay = mins) } },
                            shape = SegmentedButtonDefaults.itemShape(i, REMINDER_PRESETS.size),
                        ) {
                            Text(formatMinute(mins), maxLines = 1)
                        }
                    }
                }
            }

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

            Section(stringResource(R.string.settings_section_updates))
            SwitchRow(
                stringResource(R.string.settings_updates_auto_title),
                stringResource(R.string.settings_updates_auto_body),
                s.autoCheckUpdates,
            ) { v -> onUpdate { it.copy(autoCheckUpdates = v) } }
            UpdatesCard(
                currentVersion = state.currentVersion,
                updateState = state.updateState,
                onCheck = onCheckUpdates,
                onDownload = onDownloadUpdate,
                onInstall = onInstallUpdate,
            )

            Section(stringResource(R.string.settings_section_progress))
            Text(
                stringResource(R.string.settings_unlock_all_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline,
            )
            FilledTonalButton(
                onClick = onUnlockAllModules,
                enabled = !s.unlockAllPending,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text(
                    stringResource(
                        if (s.unlockAllPending) {
                            R.string.settings_unlock_all_active
                        } else {
                            R.string.settings_unlock_all
                        },
                    ),
                )
            }
            Text(
                stringResource(R.string.settings_reset_progress_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline,
            )
            OutlinedButton(
                onClick = { showResetDialog = true },
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.settings_reset_progress))
            }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text(stringResource(R.string.settings_reset_dialog_title)) },
            text = { Text(stringResource(R.string.settings_reset_dialog_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetDialog = false
                        onResetProgress()
                    },
                ) {
                    Text(
                        stringResource(R.string.settings_reset_dialog_confirm),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text(stringResource(R.string.settings_reset_dialog_cancel))
                }
            },
        )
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
        val coerced = value.coerceIn(range)
        val sliderState = rememberSliderState(value = coerced, steps = steps, trackRange = range)
        SideEffect {
            if (kotlin.math.abs(sliderState.value - coerced) > 0.001f) {
                sliderState.value = coerced
            }
        }
        Slider(
            state = sliderState,
            onValueChange = { raw ->
                val snapped = (raw / SPEED_STEP).roundToInt() * SPEED_STEP
                sliderState.value = snapped
                onChange(snapped)
            },
        )
    }
}

@Composable
private fun VoiceCard(
    state: SettingsUiState,
    onInstallVoice: () -> Unit,
) {
    KalbukasCard(Modifier.fillMaxWidth()) {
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

@Composable
private fun UpdatesCard(
    currentVersion: String,
    updateState: UpdateState,
    onCheck: () -> Unit,
    onDownload: (ReleaseInfo) -> Unit,
    onInstall: (File) -> Unit,
) {
    KalbukasCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (currentVersion.isNotBlank()) {
                Text(
                    stringResource(R.string.settings_updates_version, currentVersion),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            when (updateState) {
                UpdateState.Idle -> {}

                UpdateState.Checking -> {
                    Text(
                        stringResource(R.string.settings_updates_checking),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }

                is UpdateState.UpToDate -> {
                    Text(
                        stringResource(R.string.settings_updates_up_to_date, updateState.currentVersion),
                        style = MaterialTheme.typography.bodyMedium,
                        color = KalbukasTheme.colors.success,
                    )
                }

                is UpdateState.Available -> {
                    Text(
                        stringResource(R.string.settings_updates_available, updateState.release.versionName),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (updateState.release.apkSizeBytes > 0L) {
                        Text(
                            stringResource(
                                R.string.settings_updates_size,
                                formatMegabytes(updateState.release.apkSizeBytes),
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.outline,
                        )
                    }
                    if (updateState.release.releaseNotes.isNotBlank()) {
                        Text(
                            updateState.release.releaseNotes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                is UpdateState.Downloading -> {
                    val progress = updateState.progress
                    Text(
                        if (progress != null) {
                            stringResource(R.string.settings_updates_downloading, (progress * 100f).toInt())
                        } else {
                            stringResource(R.string.settings_updates_downloading_unknown)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (progress != null) {
                        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                    } else {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                }

                is UpdateState.ReadyToInstall -> {
                    Text(
                        stringResource(R.string.settings_updates_ready, updateState.release.versionName),
                        style = MaterialTheme.typography.bodyMedium,
                        color = KalbukasTheme.colors.success,
                    )
                }

                is UpdateState.Error -> {
                    Text(
                        updateErrorMessage(updateState.reason, updateState.detail),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                when (updateState) {
                    is UpdateState.Available -> {
                        FilledTonalButton(
                            onClick = { onDownload(updateState.release) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) { Text(stringResource(R.string.settings_updates_download), maxLines = 1) }
                    }

                    is UpdateState.ReadyToInstall -> {
                        FilledTonalButton(
                            onClick = { onInstall(File(updateState.filePath)) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) { Text(stringResource(R.string.settings_updates_install), maxLines = 1) }
                    }

                    UpdateState.Checking, is UpdateState.Downloading -> {}

                    else -> {
                        FilledTonalButton(
                            onClick = onCheck,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) { Text(stringResource(R.string.settings_updates_check), maxLines = 1) }
                    }
                }
            }
        }
    }
}

private fun Float.format(): String = String.format(Locale.forLanguageTag("ru"), "%.2f", this)

private fun formatMinute(minuteOfDay: Int): String =
    String.format(Locale.ROOT, "%02d:%02d", minuteOfDay / 60, minuteOfDay % 60)

private val REMINDER_PRESETS = listOf(9 * 60, 14 * 60, 19 * 60, 21 * 60)
private const val SPEED_STEP = 0.05f
private val SPEED_RANGE = 0.6f..1.25f
private val SLOW_RANGE = 0.5f..0.9f

@Preview(name = "Light")
@Composable
private fun SettingsLightPreview() {
    KalbukasTheme(ThemeMode.LIGHT) {
        SettingsScreen(
            SettingsUiState(
                clipCount = 616,
                ttsStatus = SystemTtsStatus.LANGUAGE_MISSING,
                currentVersion = "0.2.0",
                updateState = UpdateState.UpToDate("0.2.0"),
            ),
            SnackbarHostState(),
            {},
            {},
            {},
            {},
            {},
            {},
            {},
            {},
            {},
            {},
        )
    }
}

@Preview(name = "Dark")
@Composable
private fun SettingsDarkPreview() {
    KalbukasTheme(ThemeMode.DARK) {
        SettingsScreen(
            SettingsUiState(
                clipCount = 616,
                ttsStatus = SystemTtsStatus.READY,
                currentVersion = "0.2.0",
            ),
            SnackbarHostState(),
            {},
            {},
            {},
            {},
            {},
            {},
            {},
            {},
            {},
            {},
        )
    }
}
