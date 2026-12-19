package app.kalbukas.ui.lesson.exercises

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.kalbukas.R
import app.kalbukas.domain.model.Direction
import app.kalbukas.domain.model.ListenExercise
import app.kalbukas.domain.model.WordBankExercise
import app.kalbukas.ui.lesson.CurrentExercise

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
        if (exercise.direction == Direction.LT_RU) {
            SpokenLine(exercise.prompt, env)
        } else {
            Text(exercise.prompt, style = MaterialTheme.typography.headlineSmall)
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
        ListenButtons(exercise.lt, env)
        if (env.locked) Text(exercise.ru, color = MaterialTheme.colorScheme.outline)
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
    ExerciseScaffold(
        instruction = instruction,
        checkEnabled = chosen.value.isNotEmpty() && !env.locked,
        showCheck = !env.locked,
        onCheck = { env.actions.submitTiles(chosen.value.map { current.tiles[it] }) },
    ) {
        prompt()
        OutlinedCard(Modifier.fillMaxWidth().heightIn(min = 112.dp).animateContentSize()) {
            if (chosen.value.isEmpty()) {
                Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.CenterStart) {
                    Text(stringResource(R.string.exercise_tiles_empty), color = MaterialTheme.colorScheme.outline)
                }
            }
            FlowRow(
                modifier = Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                chosen.value.forEach { index ->
                    val word = current.tiles[index]
                    val label = stringResource(R.string.exercise_remove_tile, word)
                    Tile(word, enabled = !env.locked, label = label) {
                        chosen.value = chosen.value - index
                    }
                }
            }
        }
        HorizontalDivider()
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            current.tiles.forEachIndexed { index, word ->
                val used = index in chosen.value
                val label = stringResource(R.string.exercise_add_tile, word)
                Box(Modifier.alpha(if (used) 0.25f else 1f)) {
                    Tile(word, enabled = !used && !env.locked, label = label) {
                        chosen.value = chosen.value + index
                    }
                }
            }
        }
    }
}

@Composable
private fun Tile(
    word: String,
    enabled: Boolean,
    label: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 1.dp,
        modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = label },
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(word, style = MaterialTheme.typography.titleMedium)
        }
    }
}
