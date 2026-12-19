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
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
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
import app.kalbukas.ui.components.LevelChip
import app.kalbukas.ui.components.ScreenHeader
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
fun StoriesScreenRoute(onOpenStory: (String) -> Unit, viewModel: StoriesViewModel = hiltViewModel()) {
    val stories by viewModel.stories.collectAsStateWithLifecycle()
    val read by viewModel.read.collectAsStateWithLifecycle()
    StoriesScreen(stories, read, onOpenStory)
}

@Composable
fun StoriesScreen(
    stories: List<StorySummary>,
    read: Set<String>,
    onOpenStory: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ScreenHeader(stringResource(R.string.tab_stories), subtitle = stringResource(R.string.stories_subtitle))
        }
        items(stories, key = { it.id }) { story ->
            Card(
                onClick = { onOpenStory(story.id) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painterResource(R.drawable.ic_tab_stories),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(36.dp),
                    )
                    Column(
                        Modifier.weight(1f).padding(start = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(story.titleRu, style = MaterialTheme.typography.titleMedium)
                        Text(story.title, style = MaterialTheme.typography.bodyMedium, fontStyle = FontStyle.Italic)
                        Text(
                            pluralStringResource(R.plurals.stories_line_count, story.lineCount, story.lineCount),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (story.id in read) {
                            Text(
                                stringResource(R.string.story_read),
                                style = MaterialTheme.typography.labelMedium,
                                color = KalbukasTheme.colors.success,
                            )
                        }
                    }
                    LevelChip(story.level)
                }
            }
        }
    }
}

private val previewStories =
    listOf(
        StorySummary("s01", 0, CefrLevel.A1, "Rytinė kava", "Утренний кофе", "u02", 16),
        StorySummary("s02", 1, CefrLevel.A1, "Turguje", "Покупки на рынке", "u02", 16),
    )

@Preview(name = "Light", showBackground = true)
@Composable
private fun StoriesLightPreview() {
    KalbukasTheme(ThemeMode.LIGHT) { StoriesScreen(previewStories, setOf("s01"), {}) }
}

@Preview(name = "Dark", showBackground = true, backgroundColor = 0xFF1C2124)
@Composable
private fun StoriesDarkPreview() {
    KalbukasTheme(ThemeMode.DARK) { StoriesScreen(previewStories, emptySet(), {}) }
}
