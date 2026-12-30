package app.kalbukas.ui.stories

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import app.kalbukas.ui.components.KalbukasStageHeader
import app.kalbukas.ui.components.LevelChip
import app.kalbukas.ui.components.LocalBottomBarPadding
import app.kalbukas.ui.components.StageCompactPill
import app.kalbukas.ui.components.TintedPill
import app.kalbukas.ui.components.rememberKalbukasHaptics
import app.kalbukas.ui.components.rememberStageCollapseFraction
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

private enum class StoryFilter { ALL, A1, A2, UNREAD }

@Composable
fun StoriesScreen(
    stories: List<StorySummary>,
    read: Set<String>,
    onOpenStory: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val collapseFraction by rememberStageCollapseFraction(listState)
    var headerHeight by remember { mutableStateOf(192.dp) }
    var filter by rememberSaveable { mutableStateOf(StoryFilter.ALL) }
    val haptics = rememberKalbukasHaptics()
    val tokens = KalbukasTheme.colors
    val readCount = stories.count { it.id in read }
    val filtered =
        remember(stories, read, filter) {
            when (filter) {
                StoryFilter.ALL -> stories
                StoryFilter.A1 -> stories.filter { it.level == CefrLevel.A1 }
                StoryFilter.A2 -> stories.filter { it.level == CefrLevel.A2 }
                StoryFilter.UNREAD -> stories.filter { it.id !in read }
            }
        }

    Box(modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp + LocalBottomBarPadding.current),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "header-spacer") {
                Spacer(Modifier.height(headerHeight))
            }
            if (filtered.isEmpty()) {
                item(key = "empty") {
                    Text(
                        stringResource(R.string.stories_filter_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(32.dp),
                    )
                }
            }
            items(filtered, key = { it.id }) { story ->
                StoryListCard(
                    story = story,
                    completed = story.id in read,
                    onClick = { onOpenStory(story.id) },
                )
            }
        }
        KalbukasStageHeader(
            title = stringResource(R.string.tab_stories),
            subtitle = stringResource(R.string.stories_subtitle),
            collapseFraction = collapseFraction,
            onExpandedHeightMeasured = { if (it > headerHeight || collapseFraction == 0f) headerHeight = it },
            topTrailingPersistent = {
                StageCompactPill(
                    text = stringResource(R.string.stories_progress_short, readCount, stories.size),
                )
            },
            expandedBody = {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StoryFilter.entries.forEach { option ->
                        val selected = option == filter
                        val label =
                            when (option) {
                                StoryFilter.ALL -> stringResource(R.string.stories_filter_all)
                                StoryFilter.A1 -> CefrLevel.A1.name
                                StoryFilter.A2 -> CefrLevel.A2.name
                                StoryFilter.UNREAD -> stringResource(R.string.stories_filter_unread)
                            }
                        Surface(
                            onClick = {
                                if (!selected) {
                                    haptics.tap()
                                    filter = option
                                }
                            },
                            shape = CircleShape,
                            color = if (selected) tokens.bannerActionBg else Color.White.copy(alpha = 0.14f),
                            border =
                                if (selected) {
                                    null
                                } else {
                                    BorderStroke(1.dp, Color.White.copy(alpha = 0.28f))
                                },
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) tokens.bannerActionFg else Color.White,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                            )
                        }
                    }
                }
            },
            modifier = Modifier.align(Alignment.TopCenter),
        )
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
