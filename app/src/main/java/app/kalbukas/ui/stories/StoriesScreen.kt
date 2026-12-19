package app.kalbukas.ui.stories

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import app.kalbukas.ui.components.rememberKalbukasHaptics
import app.kalbukas.ui.theme.KalbukasMotion
import app.kalbukas.ui.theme.KalbukasTheme
import app.kalbukas.ui.theme.ModernUi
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
        itemsIndexed(stories, key = { _, story -> story.id }) { index, story ->
            StoryListCard(
                story = story,
                index = index,
                completed = story.id in read,
                onClick = { onOpenStory(story.id) },
            )
        }
    }
}

@Composable
private fun StoryListCard(
    story: StorySummary,
    index: Int,
    completed: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val baltic = KalbukasTheme.colors
    val modern = KalbukasTheme.isModern
    val cardSlot = index % 3
    val isDarkCard = modern && cardSlot == 2
    val cardBg =
        when {
            isDarkCard -> baltic.darkCardBg
            modern && cardSlot == 1 -> baltic.grayCardBg
            else -> scheme.surface
        }
    val cardFg = if (isDarkCard) baltic.darkCardFg else scheme.onSurface
    val cardMuted = if (isDarkCard) baltic.darkCardMuted else scheme.onSurfaceVariant
    val cardBorder =
        when {
            isDarkCard -> baltic.darkCardBorder
            completed -> baltic.success.copy(alpha = 0.45f)
            else -> scheme.outlineVariant
        }
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.98f else 1f,
        animationSpec = KalbukasMotion.snappySpring(),
        label = "story-card-scale-${story.id}",
    )

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = MaterialTheme.shapes.large,
        color = cardBg,
        contentColor = cardFg,
        border = BorderStroke(1.dp, cardBorder),
        shadowElevation = ModernUi.cardElevation(if (pressed) 0.dp else 1.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).scale(scale),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier =
                    Modifier
                        .size(48.dp)
                        .background(
                            when {
                                completed -> baltic.pillGreenBg
                                isDarkCard -> baltic.unitBanner
                                else -> scheme.primaryContainer
                            },
                            RoundedCornerShape(if (modern) 16.dp else 14.dp),
                        ),
            ) {
                Icon(
                    painterResource(if (completed) R.drawable.ic_check else R.drawable.ic_tab_stories),
                    contentDescription = null,
                    tint =
                        when {
                            completed -> baltic.pillGreenFg
                            isDarkCard -> baltic.onUnitBanner
                            else -> scheme.onPrimaryContainer
                        },
                    modifier = Modifier.size(24.dp),
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    story.titleRu,
                    style = if (modern) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                    color = cardFg,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    story.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontStyle = FontStyle.Italic,
                    color = cardMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 2.dp),
                ) {
                    Text(
                        pluralStringResource(R.plurals.stories_line_count, story.lineCount, story.lineCount),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isDarkCard) baltic.bannerAccent else cardMuted,
                    )
                    if (completed) {
                        Surface(
                            shape = CircleShape,
                            color = if (modern) baltic.pillGreenBg else baltic.successContainer,
                        ) {
                            Text(
                                text =
                                    if (modern) {
                                        stringResource(R.string.story_read).uppercase()
                                    } else {
                                        stringResource(R.string.story_read)
                                    },
                                style =
                                    if (modern) {
                                        MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.6.sp,
                                        )
                                    } else {
                                        MaterialTheme.typography.labelSmall
                                    },
                                color = if (modern) baltic.pillGreenFg else baltic.onSuccessContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LevelChip(story.level)
                Icon(
                    painterResource(R.drawable.ic_chevron_right),
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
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

@Preview(name = "Dark 360dp", widthDp = 360, showBackground = true, backgroundColor = 0xFF1C2124)
@Composable
private fun StoriesDarkPreview() {
    KalbukasTheme(ThemeMode.DARK) { StoriesScreen(previewStories, setOf("s01"), {}) }
}
