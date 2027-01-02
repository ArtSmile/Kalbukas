package app.kalbukas.ui.lesson.exercises

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.kalbukas.R
import app.kalbukas.domain.model.ShadowingExercise
import app.kalbukas.ui.components.KalbukasCard
import app.kalbukas.ui.components.rememberKalbukasHaptics
import app.kalbukas.ui.lesson.CurrentExercise

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SelfCheckPanel(
    current: CurrentExercise,
    exercise: ShadowingExercise,
    env: ExerciseEnv,
) {
    val haptics = rememberKalbukasHaptics()
    val scheme = MaterialTheme.colorScheme
    var recording by remember(current.key) { mutableStateOf(false) }
    var hasRecording by rememberSaveable(current.key) { mutableStateOf(false) }
    var micError by remember(current.key) { mutableStateOf(false) }
    DisposableEffect(current.key) { onDispose { if (recording) env.actions.stopRecording() } }

    KalbukasCard(
        borderColor = if (recording) scheme.error.copy(alpha = 0.5f) else scheme.outlineVariant,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(R.string.speaking_self_check_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
            )
            Button(
                onClick = {
                    haptics.tap()
                    if (recording) {
                        env.actions.stopRecording()
                        recording = false
                        hasRecording = true
                    } else {
                        micError = !env.actions.startRecording()
                        recording = !micError
                    }
                },
                shape = CircleShape,
                colors =
                    if (recording) {
                        ButtonDefaults.buttonColors(
                            containerColor = scheme.error,
                            contentColor = scheme.onError,
                        )
                    } else {
                        ButtonDefaults.buttonColors()
                    },
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            ) {
                Icon(
                    painterResource(if (recording) R.drawable.ic_stop else R.drawable.ic_mic),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    stringResource(if (recording) R.string.speaking_stop else R.string.speaking_record),
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            AnimatedVisibility(visible = recording) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(Modifier.size(8.dp).background(scheme.error, CircleShape))
                    Text(
                        stringResource(R.string.speaking_recording),
                        style = MaterialTheme.typography.labelLarge,
                        color = scheme.error,
                    )
                }
            }
            if (micError) {
                Text(
                    stringResource(R.string.speaking_mic_error),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.error,
                )
            }
            if (hasRecording && !recording) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilledTonalButton(
                        onClick = {
                            haptics.tap()
                            env.actions.playRecording {}
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_play),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(stringResource(R.string.speaking_play_mine), modifier = Modifier.padding(start = 6.dp))
                    }
                    FilledTonalButton(
                        onClick = {
                            haptics.tap()
                            env.actions.speak(exercise.lt, false)
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_volume),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            stringResource(R.string.speaking_play_reference),
                            modifier = Modifier.padding(start = 6.dp),
                        )
                    }
                }
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.5f))
                Text(stringResource(R.string.speaking_rate_title), style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = { env.actions.submitSpeaking(true) },
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.speaking_rate_good))
                    }
                    FilledTonalButton(
                        onClick = { env.actions.submitSpeaking(true) },
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.speaking_rate_almost))
                    }
                    OutlinedButton(
                        onClick = { env.actions.submitSpeaking(false) },
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.speaking_rate_bad))
                    }
                }
            }
        }
    }
}

@Composable
internal fun SkipButton(env: ExerciseEnv) {
    val haptics = rememberKalbukasHaptics()
    TextButton(
        onClick = {
            haptics.tap()
            env.actions.submitSpeaking(false)
        },
    ) {
        Text(
            stringResource(R.string.speaking_skip),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun SkipOnlyCard(
    message: String,
    onContinue: () -> Unit,
) {
    KalbukasCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = onContinue,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            ) {
                Text(stringResource(R.string.lesson_continue))
            }
        }
    }
}
