package app.kalbukas.ui.learn

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalbukas.R
import app.kalbukas.domain.model.CefrLevel
import app.kalbukas.domain.model.LearningUnit
import app.kalbukas.domain.model.LessonStatus
import app.kalbukas.domain.model.LessonSummary
import app.kalbukas.domain.model.PathLesson
import app.kalbukas.domain.model.PathUnit
import app.kalbukas.domain.model.ThemeMode
import app.kalbukas.ui.components.LevelChip
import app.kalbukas.ui.components.ScreenHeader
import app.kalbukas.ui.theme.KalbukasTheme
import kotlinx.coroutines.launch

@Composable
fun LearnRoute(
    snackbarHostState: SnackbarHostState,
    onOpenLesson: (String) -> Unit,
    onOpenCheatSheet: (String) -> Unit,
    onOpenMistakes: () -> Unit,
    viewModel: LearnViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val lockedHint = stringResource(R.string.learn_locked_hint)
    LearnScreen(
        state = state,
        onLessonClick = { lesson ->
            if (lesson.status == LessonStatus.LOCKED) {
                scope.launch {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(lockedHint)
                }
            } else {
                onOpenLesson(lesson.lesson.id)
            }
        },
        onOpenCheatSheet = onOpenCheatSheet,
        onOpenMistakes = onOpenMistakes,
    )
}

@Composable
fun LearnScreen(
    state: LearnUiState,
    onLessonClick: (PathLesson) -> Unit,
    onOpenCheatSheet: (String) -> Unit,
    onOpenMistakes: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (state.loading) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 32.dp),
    ) {
        item(key = "header") {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 16.dp)) {
                ScreenHeader(
                    title = stringResource(R.string.tab_learn),
                    subtitle = stringResource(R.string.learn_subtitle),
                    modifier = Modifier.weight(1f),
                )
                FilledTonalButton(onClick = onOpenMistakes) {
                    Icon(painterResource(R.drawable.ic_mistakes), contentDescription = null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (state.openMistakes > 0) {
                            stringResource(R.string.learn_mistakes_count, state.openMistakes)
                        } else {
                            stringResource(R.string.learn_mistakes)
                        },
                    )
                }
            }
        }
        if (state.units.isEmpty()) {
            item(key = "empty") {
                Text(
                    stringResource(R.string.learn_empty),
                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                    textAlign = TextAlign.Center,
                )
            }
        }
        state.units.forEach { pathUnit ->
            item(key = pathUnit.unit.id) {
                UnitHeader(pathUnit, onOpenCheatSheet = { onOpenCheatSheet(pathUnit.unit.id) })
            }
            items(pathUnit.lessons, key = { it.lesson.id }) { lesson ->
                LessonNode(lesson, onClick = { onLessonClick(lesson) })
            }
        }
    }
}

@Composable
private fun UnitHeader(pathUnit: PathUnit, onOpenCheatSheet: () -> Unit) {
    val unit = pathUnit.unit
    val total = pathUnit.lessons.size
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        colors =
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor = MaterialTheme.colorScheme.onSecondary,
            ),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LevelChip(unit.level)
                Text(
                    stringResource(R.string.learn_unit_number, unit.order),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            Text(
                unit.titleRu,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            Text(unit.title, style = MaterialTheme.typography.bodyMedium, fontStyle = FontStyle.Italic)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        pluralStringResource(R.plurals.learn_unit_progress, total, pathUnit.completedCount, total),
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { if (total == 0) 0f else pathUnit.completedCount.toFloat() / total },
                        modifier = Modifier.fillMaxWidth(0.9f),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.onSecondary.copy(alpha = 0.25f),
                        drawStopIndicator = {},
                    )
                }
                OutlinedButton(
                    onClick = onOpenCheatSheet,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSecondary.copy(alpha = 0.6f)),
                ) {
                    Icon(
                        painterResource(R.drawable.ic_notes),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.learn_cheat_sheet), color = MaterialTheme.colorScheme.onSecondary)
                }
            }
        }
    }
}

/** Duolingo-style zigzag: horizontal offsets repeat every eight lessons. */
private val ZigZagOffsetsDp = listOf(0, 44, 72, 44, 0, -44, -72, -44)

@Composable
private fun LessonNode(pathLesson: PathLesson, onClick: () -> Unit) {
    val lesson = pathLesson.lesson
    val scheme = MaterialTheme.colorScheme
    val (container, content, iconRes) =
        when (pathLesson.status) {
            LessonStatus.COMPLETED -> Triple(scheme.secondary, scheme.onSecondary, R.drawable.ic_check)
            LessonStatus.AVAILABLE -> Triple(scheme.primary, scheme.onPrimary, R.drawable.ic_play)
            LessonStatus.LOCKED -> Triple(KalbukasTheme.colors.lockedNode, scheme.onSurfaceVariant, R.drawable.ic_lock)
        }
    val description =
        when (pathLesson.status) {
            LessonStatus.COMPLETED -> stringResource(R.string.learn_lesson_completed, lesson.titleRu)
            LessonStatus.AVAILABLE -> stringResource(R.string.learn_lesson_available, lesson.titleRu)
            LessonStatus.LOCKED -> stringResource(R.string.learn_lesson_locked, lesson.titleRu)
        }
    val offset = ZigZagOffsetsDp[(lesson.order - 1).mod(ZigZagOffsetsDp.size)]
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
                .offset(x = offset.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier =
                Modifier
                    .size(76.dp)
                    .then(
                        if (pathLesson.status == LessonStatus.AVAILABLE) {
                            Modifier.border(4.dp, MaterialTheme.colorScheme.primaryContainer, CircleShape).padding(6.dp)
                        } else {
                            Modifier.padding(6.dp)
                        },
                    ).background(container, CircleShape)
                    .clickable(role = Role.Button, onClick = onClick)
                    .semantics { contentDescription = description },
        ) {
            Icon(painterResource(iconRes), contentDescription = null, tint = content, modifier = Modifier.size(32.dp))
        }
        Spacer(Modifier.height(4.dp))
        Text(
            lesson.titleRu,
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
            color = if (pathLesson.status == LessonStatus.LOCKED) scheme.onSurfaceVariant else Color.Unspecified,
        )
        Text(
            lesson.title,
            style = MaterialTheme.typography.labelSmall,
            fontStyle = FontStyle.Italic,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private val previewState =
    LearnUiState(
        loading = false,
        units =
            listOf(
                PathUnit(
                    LearningUnit("u01", 1, CefrLevel.A1, "Sveiki!", "Приветствия и знакомство", "wave"),
                    listOf(
                        PathLesson(
                            LessonSummary("u01.l01", "u01", 1, "Labas!", "Привет!", 12),
                            LessonStatus.COMPLETED,
                            1f,
                        ),
                        PathLesson(
                            LessonSummary("u01.l02", "u01", 2, "Kas tu?", "Кто ты?", 12),
                            LessonStatus.AVAILABLE,
                            null,
                        ),
                        PathLesson(
                            LessonSummary("u01.l03", "u01", 3, "Iš kur?", "Откуда ты?", 12),
                            LessonStatus.LOCKED,
                            null,
                        ),
                    ),
                ),
            ),
    )

@Preview(name = "Light", showBackground = true)
@Composable
private fun LearnScreenLightPreview() {
    KalbukasTheme(ThemeMode.LIGHT) { LearnScreen(previewState, {}, {}, {}) }
}

@Preview(name = "Dark", showBackground = true, backgroundColor = 0xFF1C2124)
@Composable
private fun LearnScreenDarkPreview() {
    KalbukasTheme(ThemeMode.DARK) { LearnScreen(previewState, {}, {}, {}) }
}
