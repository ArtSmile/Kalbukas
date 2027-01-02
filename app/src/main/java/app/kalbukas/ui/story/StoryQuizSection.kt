package app.kalbukas.ui.story

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.kalbukas.R
import app.kalbukas.domain.model.StoryQuestion
import app.kalbukas.platform.audio.LocalSoundEffects
import app.kalbukas.ui.components.KalbukasCard
import app.kalbukas.ui.components.PrimaryPillButton
import app.kalbukas.ui.components.rememberKalbukasHaptics
import app.kalbukas.ui.theme.KalbukasMotion
import app.kalbukas.ui.theme.KalbukasTheme

@Composable
internal fun QuestionCard(
    question: StoryQuestion,
    answer: Int?,
    checked: Boolean,
    onAnswer: (String, Int) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val baltic = KalbukasTheme.colors
    val haptics = rememberKalbukasHaptics()
    KalbukasCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(14.dp).selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                question.ru,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            )
            question.options.forEachIndexed { i, option ->
                val isSelected = answer == i
                val isCorrect = checked && i == question.correctIndex
                val isWrong = checked && isSelected && i != question.correctIndex
                val rowBg by animateColorAsState(
                    targetValue =
                        when {
                            isCorrect -> baltic.successContainer
                            isWrong -> scheme.errorContainer
                            isSelected -> scheme.primaryContainer
                            else -> scheme.surfaceContainerLow
                        },
                    animationSpec = tween(KalbukasMotion.SHORT_MS),
                    label = "q-bg-${question.id}-$i",
                )
                val rowBorder by animateColorAsState(
                    targetValue =
                        when {
                            isCorrect -> baltic.success
                            isWrong -> scheme.error
                            isSelected -> scheme.primary
                            else -> scheme.outlineVariant.copy(alpha = 0.7f)
                        },
                    animationSpec = tween(KalbukasMotion.SHORT_MS),
                    label = "q-border-${question.id}-$i",
                )
                val rowText =
                    when {
                        isCorrect -> baltic.onSuccessContainer
                        isWrong -> scheme.onErrorContainer
                        isSelected -> scheme.onPrimaryContainer
                        else -> scheme.onSurface
                    }

                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = rowBg,
                    border = BorderStroke(if (isSelected || isCorrect || isWrong) 1.5.dp else 1.dp, rowBorder),
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .selectable(selected = isSelected, enabled = !checked, role = Role.RadioButton) {
                                haptics.tap()
                                onAnswer(question.id, i)
                            },
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        QuestionIndicator(selected = isSelected, correct = isCorrect, wrong = isWrong)
                        Text(
                            option,
                            style = MaterialTheme.typography.bodyLarge,
                            color = rowText,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuestionIndicator(
    selected: Boolean,
    correct: Boolean,
    wrong: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val baltic = KalbukasTheme.colors
    when {
        correct -> {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(22.dp).background(baltic.success, CircleShape),
            ) {
                Icon(
                    painterResource(R.drawable.ic_check),
                    contentDescription = null,
                    tint = baltic.onSuccess,
                    modifier = Modifier.size(14.dp),
                )
            }
        }

        wrong -> {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(22.dp).background(scheme.error, CircleShape),
            ) {
                Icon(
                    painterResource(R.drawable.ic_wrong),
                    contentDescription = null,
                    tint = scheme.onError,
                    modifier = Modifier.size(14.dp),
                )
            }
        }

        else -> {
            Box(
                contentAlignment = Alignment.Center,
                modifier =
                    Modifier
                        .size(22.dp)
                        .border(2.dp, if (selected) scheme.primary else scheme.outline, CircleShape),
            ) {
                if (selected) {
                    Box(Modifier.size(10.dp).background(scheme.primary, CircleShape))
                }
            }
        }
    }
}

@Composable
internal fun QuestionsFooter(
    state: StoryUiState,
    total: Int,
    actions: StoryActions,
) {
    val haptics = rememberKalbukasHaptics()
    val sfx = LocalSoundEffects.current
    val baltic = KalbukasTheme.colors
    Column(
        Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        when {
            !state.checked -> {
                PrimaryPillButton(
                    onClick = {
                        if (total > 0 && state.correctCount == total) {
                            haptics.confirm()
                            sfx.playCorrect()
                        } else {
                            haptics.reject()
                            sfx.playWrong()
                        }
                        actions.onCheck()
                    },
                    enabled = state.allAnswered,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                ) {
                    Text(stringResource(R.string.story_check), style = MaterialTheme.typography.titleMedium)
                }
            }

            state.finishedXp == null -> {
                KalbukasCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        stringResource(R.string.story_score, state.correctCount, total),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(16.dp),
                    )
                }
                PrimaryPillButton(
                    onClick = {
                        haptics.confirm()
                        actions.onFinish()
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                ) {
                    Text(stringResource(R.string.story_finish), style = MaterialTheme.typography.titleMedium)
                }
            }

            else -> {
                KalbukasCard(
                    containerColor = baltic.successContainer,
                    borderColor = baltic.success.copy(alpha = 0.4f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.size(30.dp).background(baltic.success, CircleShape),
                            ) {
                                Icon(
                                    painterResource(R.drawable.ic_check),
                                    contentDescription = null,
                                    tint = baltic.onSuccess,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Text(
                                stringResource(R.string.story_score, state.correctCount, total),
                                style = MaterialTheme.typography.titleMedium,
                                color = baltic.onSuccessContainer,
                            )
                        }
                        Text(
                            if (state.finishedXp > 0) {
                                stringResource(R.string.story_finished_xp, state.finishedXp)
                            } else {
                                stringResource(R.string.story_finished_again)
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = baltic.onSuccessContainer,
                        )
                    }
                }
                OutlinedButton(
                    onClick = {
                        haptics.tap()
                        actions.onBack()
                    },
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) {
                    Text(stringResource(R.string.review_done), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}
