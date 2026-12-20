package app.kalbukas.ui.stories

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.kalbukas.R
import app.kalbukas.domain.model.CefrLevel
import app.kalbukas.domain.model.StorySummary
import app.kalbukas.domain.model.ThemeMode
import app.kalbukas.domain.repository.CurriculumRepository
import app.kalbukas.domain.repository.StoryRepository
import app.kalbukas.ui.components.KalbukasCard
import app.kalbukas.ui.components.LevelChip
import app.kalbukas.ui.components.ScreenHeader
import app.kalbukas.ui.components.TintedPill
import app.kalbukas.ui.components.rememberKalbukasHaptics
import app.kalbukas.ui.theme.KalbukasTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class StoriesViewModel
    @Inject
    constructor(
        curriculum: CurriculumRepository,
        stories: StoryRepository,
    ) : ViewModel() {
        val stories: StateFlow<List<StorySummary>> =
            curriculum
                .observeStories()
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

        val read: StateFlow<Set<String>> =
            stories
                .observeProgress()
                .map { it.keys }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())
    }

@Composable
fun StoriesScreenRoute(
    onOpenStory: (String) -> Unit,
    viewModel: StoriesViewModel = hiltViewModel(),
) {
    val stories by viewModel.stories.collectAsStateWithLifecycle()
    val read by viewModel.read.collectAsStateWithLifecycle()
    val haptics = rememberKalbukasHaptics()
    StoriesScreen(
        stories = stories,
        read = read,
        onOpenStory = {
            haptics.tap()
            onOpenStory(it)
        },
    )
}

@Composable
fun StoriesScreen(
    stories: List<StorySummary>,
    read: Set<String>,
    onOpenStory: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "header") {
            ScreenHeader(stringResource(R.string.tab_stories), subtitle = stringResource(R.string.stories_subtitle))
        }
        items(stories, key = { it.id }) { story ->
            StoryListCard(
                story = story,
                completed = story.id in read,
                onClick = { onOpenStory(story.id) },
            )
        }
    }
}

@Composable
private fun StoryListCard(
    story: StorySummary,
    completed: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val baltic = KalbukasTheme.colors
    KalbukasCard(
        onClick = onClick,
        borderColor = if (completed) baltic.success.copy(alpha = 0.5f) else scheme.outlineVariant,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        story.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = scheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    LevelChip(story.level)
                }
                Text(
                    story.titleRu,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (completed) {
                    TintedPill(
                        text = stringResource(R.string.story_read),
                        containerColor = baltic.pillGreenBg,
                        contentColor = baltic.pillGreenFg,
                        borderColor = Color.Transparent,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
            Icon(
                painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

private val previewStories =
    listOf(
        StorySummary("s01", 0, CefrLevel.A1, "Rytinė kava", "Утренний кофе", "u02", 16),
        StorySummary("s02", 1, CefrLevel.A1, "Turguje", "Покупки на рынке", "u02", 16),
        StorySummary("s03", 2, CefrLevel.A1, "Kaip nueiti į Senamiestį?", "Как пройти в Старый город?", "u03", 17),
    )

@Preview(name = "Light 360dp", widthDp = 360, showBackground = true)
@Composable
private fun StoriesLightPreview() {
    KalbukasTheme(ThemeMode.LIGHT) { StoriesScreen(previewStories, setOf("s01"), {}) }
}

@Preview(name = "Dark 360dp", widthDp = 360, showBackground = true, backgroundColor = 0xFF0A0B0D)
@Composable
private fun StoriesDarkPreview() {
    KalbukasTheme(ThemeMode.DARK) { StoriesScreen(previewStories, setOf("s01"), {}) }
}
