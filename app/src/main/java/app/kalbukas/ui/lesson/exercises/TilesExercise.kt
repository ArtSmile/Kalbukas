package app.kalbukas.ui.lesson.exercises

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.kalbukas.R
import app.kalbukas.domain.model.Direction
import app.kalbukas.domain.model.ListenExercise
import app.kalbukas.domain.model.WordBankExercise
import app.kalbukas.ui.components.rememberKalbukasHaptics
import app.kalbukas.ui.lesson.CurrentExercise
import app.kalbukas.ui.theme.KalbukasMotion
import java.util.Locale

private val TILE_LOCALE: Locale = Locale.forLanguageTag("lt")

internal fun formatBankTile(word: String): String = word.lowercase(TILE_LOCALE)

internal fun formatPlacedTile(
    word: String,
    isFirst: Boolean,
): String {
    val lower = formatBankTile(word)
    if (!isFirst || lower.isEmpty()) return lower
    return lower.replaceFirstChar { ch ->
        if (ch.isLowerCase()) ch.titlecase(TILE_LOCALE) else ch.toString()
    }
}

/** Word bank (SPEC.md §3.4 type 1): build the translation from tiles. */
@Composable
fun WordBankContent(
    current: CurrentExercise,
    exercise: WordBankExercise,
    env: ExerciseEnv,
) {
    val instruction =
        stringResource(
            if (exercise.direction == Direction.RU_LT) {
                R.string.exercise_word_bank_ru_lt
            } else {
                R.string.exercise_word_bank_lt_ru
            },
        )
    TilesBoard(current, env, instruction) {
        PromptCard {
            if (exercise.direction == Direction.LT_RU) {
                SpokenLine(exercise.prompt, env)
            } else {
                Text(exercise.prompt, style = MaterialTheme.typography.headlineSmall)
            }
        }
    }
}

/** Listening, assemble mode (SPEC.md §3.4 type 4). */
@Composable
fun ListenAssembleContent(
    current: CurrentExercise,
    exercise: ListenExercise,
    env: ExerciseEnv,
) {
    TilesBoard(current, env, stringResource(R.string.exercise_listen_assemble)) {
        PromptCard {
            ListenButtons(exercise.lt, env)
            if (env.locked) {
                Text(
                    exercise.ru,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TilesBoard(
    current: CurrentExercise,
    env: ExerciseEnv,
    instruction: String,
    prompt: @Composable () -> Unit,
) {
    // Indices into current.tiles, so repeated words stay distinct.
    val chosen = rememberSaveable(current.key) { mutableListStateOf() }
    val haptics = rememberKalbukasHaptics()
    val scheme = MaterialTheme.colorScheme
    ExerciseScaffold(
        instruction = instruction,
        checkEnabled = chosen.value.isNotEmpty() && !env.locked,
        showCheck = !env.locked,
        onCheck = {
            env.actions.submitTiles(
                chosen.value.mapIndexed { position, index ->
                    formatPlacedTile(current.tiles[index], isFirst = position == 0)
                },
            )
        },
    ) {
        prompt()
        Surface(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 116.dp)
                    .animateContentSize(animationSpec = KalbukasMotion.gentleSpring()),
            shape = MaterialTheme.shapes.large,
            color = scheme.surfaceContainerLow,
            border =
                BorderStroke(
                    width = 1.dp,
                    color =
                        if (chosen.value.isNotEmpty()) {
                            scheme.primary.copy(alpha = 0.45f)
                        } else {
                            scheme.outlineVariant
                        },
                ),
        ) {
            if (chosen.value.isEmpty()) {
                Box(
                    Modifier.fillMaxWidth().heightIn(min = 116.dp).padding(16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        stringResource(R.string.exercise_tiles_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                    )
                }
            } else {
                FlowRow(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    chosen.value.forEachIndexed { position, index ->
                        val word = formatPlacedTile(current.tiles[index], isFirst = position == 0)
                        val label = stringResource(R.string.exercise_remove_tile, word)
                        Tile(word = word, enabled = !env.locked, placed = true, label = label) {
                            haptics.tap()
                            chosen.value = chosen.value - index
                        }
                    }
                }
            }
        }
        HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.65f))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            current.tiles.forEachIndexed { index, word ->
                val used = index in chosen.value
                val bankWord = formatBankTile(word)
                val label = stringResource(R.string.exercise_add_tile, bankWord)
                if (used) {
                    TilePlaceholder(bankWord)
                } else {
                    Tile(word = bankWord, enabled = !env.locked, placed = false, label = label) {
                        haptics.tap()
                        chosen.value = chosen.value + index
                    }
                }
            }
        }
    }
}

@Composable
private fun TilePlaceholder(word: String) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = Modifier.heightIn(min = 48.dp),
    ) {
        Box(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
            Text(word, style = MaterialTheme.typography.titleMedium, modifier = Modifier.alpha(0f))
        }
    }
}

@Composable
private fun Tile(
    word: String,
    enabled: Boolean,
    placed: Boolean,
    label: String,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = KalbukasMotion.snappySpring(),
        label = "tile-scale",
    )
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = MaterialTheme.shapes.medium,
        color = if (placed) scheme.primaryContainer else scheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, if (placed) scheme.primary.copy(alpha = 0.5f) else scheme.outlineVariant),
        shadowElevation = if (pressed) 0.dp else 1.5.dp,
        modifier =
            Modifier
                .scale(scale)
                .heightIn(min = 48.dp)
                .semantics { contentDescription = label },
    ) {
        Column(
            Modifier.padding(horizontal = 15.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = word,
                style = MaterialTheme.typography.titleMedium,
                color = if (placed) scheme.onPrimaryContainer else scheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
