package app.kalbukas.ui.story

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import app.kalbukas.R
import app.kalbukas.domain.model.StoryLine
import app.kalbukas.ui.components.AudioButton
import app.kalbukas.ui.components.GlassPill
import app.kalbukas.ui.components.rememberKalbukasHaptics
import app.kalbukas.ui.theme.KalbukasMotion
import app.kalbukas.ui.theme.KalbukasTextStyles
import app.kalbukas.ui.theme.KalbukasTheme

@Composable
internal fun PlayingBanner(contentColor: Color) {
    val transition = rememberInfiniteTransition(label = "story-playing")
    val pulse by transition.animateFloat(
        initialValue = 0.7f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(tween(KalbukasMotion.LONG_MS), RepeatMode.Reverse),
        label = "story-playing-dot",
    )
    val tokens = KalbukasTheme.colors
    GlassPill(contentColor = contentColor, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(14.dp),
            ) {
                Box(
                    Modifier
                        .scale(pulse)
                        .size(9.dp)
                        .background(tokens.bannerAccent, CircleShape),
                )
            }
            Text(
                stringResource(R.string.story_playing_now),
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
            )
        }
    }
}

@Composable
internal fun StorySpeakerBlockCard(
    block: StorySpeakerBlock,
    playingIndex: Int,
    state: StoryUiState,
    actions: StoryActions,
) {
    val scheme = MaterialTheme.colorScheme
    val tokens = KalbukasTheme.colors
    val haptics = rememberKalbukasHaptics()
    val blockKey =
        block.lines
            .first()
            .value.id
    val anyPlaying = block.lines.any { it.index == playingIndex }
    val showTranslation = state.showAllTranslations || blockKey in state.openTranslations
    val baseBg = if (block.isNarrator) tokens.grayCardBg else scheme.surface
    val activeBg = lerp(baseBg, scheme.primaryContainer, 0.25f)
    val container by animateColorAsState(
        targetValue = if (anyPlaying) activeBg else baseBg,
        animationSpec = tween(KalbukasMotion.MEDIUM_MS),
        label = "speaker-block-bg-$blockKey",
    )
    val borderColor by animateColorAsState(
        targetValue = if (anyPlaying) scheme.primary else scheme.outlineVariant,
        animationSpec = tween(KalbukasMotion.MEDIUM_MS),
        label = "speaker-block-border-$blockKey",
    )
    val borderWidth by animateDpAsState(
        targetValue = if (anyPlaying) 2.dp else 1.dp,
        animationSpec = tween(KalbukasMotion.MEDIUM_MS),
        label = "speaker-block-border-w-$blockKey",
    )

    Surface(
        color = container,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(borderWidth, borderColor),
        shadowElevation = 0.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, top = 12.dp, bottom = 10.dp, end = 6.dp),
        ) {
            if (block.isNarrator) {
                Text(
                    text = block.speaker,
                    style = MaterialTheme.typography.labelMedium,
                    fontStyle = FontStyle.Italic,
                    fontWeight = FontWeight.Medium,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(bottom = 4.dp),
                ) {
                    val accent = speakerColor(block.speaker)
                    Box(Modifier.size(8.dp).background(accent, CircleShape))
                    Text(
                        text = block.speaker,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = accent,
                    )
                }
            }
            StoryActionRow(
                playing = anyPlaying,
                showTranslation = showTranslation,
                onPlay = {
                    val lines = block.lines.map { it.value }
                    if (lines.size == 1) actions.onPlayLine(lines.first()) else actions.onPlayLines(lines)
                },
                onToggleTranslation = { actions.onToggleTranslation(blockKey) },
            ) {
                InteractiveLines(
                    lines = block.lines,
                    playingIndex = playingIndex,
                    state = state,
                    onSelectWord = { lIdx, tIdx ->
                        haptics.tap()
                        actions.onSelectWord(lIdx, tIdx)
                    },
                    modifier = Modifier.weight(1f),
                )
            }
            TranslationPanel(
                visible = showTranslation,
                text = block.lines.joinToString(" ") { it.value.ru },
            )
        }
    }
}

@Composable
private fun StoryActionRow(
    playing: Boolean,
    showTranslation: Boolean,
    onPlay: () -> Unit,
    onToggleTranslation: () -> Unit,
    content: @Composable RowScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val haptics = rememberKalbukasHaptics()

    Row(verticalAlignment = Alignment.CenterVertically) {
        content()
        AudioButton(
            onClick = onPlay,
            playing = playing,
            size = 36.dp,
        )
        IconButton(
            onClick = {
                haptics.tap()
                onToggleTranslation()
            },
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier =
                    Modifier
                        .size(36.dp)
                        .background(
                            if (showTranslation) {
                                scheme.primaryContainer
                            } else {
                                scheme.surfaceVariant.copy(alpha = 0.7f)
                            },
                            CircleShape,
                        ),
            ) {
                Icon(
                    painterResource(R.drawable.ic_translate),
                    contentDescription = stringResource(R.string.story_line_translation),
                    tint = if (showTranslation) scheme.primary else scheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun TranslationPanel(
    visible: Boolean,
    text: String,
) {
    val scheme = MaterialTheme.colorScheme
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(KalbukasMotion.gentleSpring()) + fadeIn(tween(KalbukasMotion.SHORT_MS)),
        exit = shrinkVertically(KalbukasMotion.gentleSpring()) + fadeOut(tween(KalbukasMotion.FAST_MS)),
    ) {
        Column(Modifier.padding(end = 12.dp, top = 6.dp, bottom = 2.dp)) {
            HorizontalDivider(
                color = scheme.outlineVariant.copy(alpha = 0.6f),
                modifier = Modifier.padding(bottom = 6.dp),
            )
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                fontStyle = FontStyle.Italic,
                color = scheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun InteractiveLines(
    lines: List<IndexedValue<StoryLine>>,
    playingIndex: Int,
    state: StoryUiState,
    onSelectWord: (Int, Int) -> Unit,
    modifier: Modifier,
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val highlightSpokenSentence = lines.size > 1
    val text =
        buildAnnotatedString {
            lines.forEachIndexed { pos, (lineIndex, line) ->
                if (pos > 0) append(' ')
                val isSpoken = highlightSpokenSentence && lineIndex == playingIndex
                val baseStyle =
                    if (isSpoken) {
                        SpanStyle(color = primaryColor, fontWeight = FontWeight.Medium)
                    } else {
                        SpanStyle()
                    }
                line.tokens.forEachIndexed { i, token ->
                    if (token.spaceBefore) append(' ')
                    val shown = if (state.showStress) state.stressMarks[token.text] ?: token.text else token.text
                    if (!token.isWord) {
                        pushStyle(baseStyle)
                        append(shown)
                        pop()
                        return@forEachIndexed
                    }
                    val selected = state.selected == SelectedWord(lineIndex, i)
                    val inDeck = token.cardId in state.deckIds
                    val style =
                        when {
                            selected -> {
                                SpanStyle(
                                    color = primaryColor,
                                    fontWeight = FontWeight.Bold,
                                    background = primaryColor.copy(alpha = 0.18f),
                                )
                            }

                            inDeck -> {
                                baseStyle.copy(textDecoration = TextDecoration.Underline, color = primaryColor)
                            }

                            else -> {
                                baseStyle
                            }
                        }
                    withLink(
                        LinkAnnotation.Clickable(
                            "w_${lineIndex}_$i",
                            TextLinkStyles(style),
                        ) { onSelectWord(lineIndex, i) },
                    ) {
                        append(shown)
                    }
                }
            }
        }
    Text(text, style = KalbukasTextStyles.storyLine, modifier = modifier.padding(vertical = 4.dp))
}

@Composable
private fun speakerColor(speaker: String): Color {
    val palette = KalbukasTheme.colors.speakerColors
    val index = (speaker.hashCode() and Int.MAX_VALUE) % palette.size
    return palette[index]
}

private const val NARRATOR_SPEAKER = "Pasakotojas"

internal data class StorySpeakerBlock(
    val speaker: String,
    val isNarrator: Boolean,
    val lines: List<IndexedValue<StoryLine>>,
) {
    val key: String = "block-${lines.first().value.id}"
}

/** Groups every consecutive run of lines spoken by the same narrator or dialogue character into one block. */
internal fun groupStoryLines(lines: List<StoryLine>): List<StorySpeakerBlock> {
    val result = mutableListOf<StorySpeakerBlock>()
    var i = 0
    while (i < lines.size) {
        val speaker = lines[i].speaker
        val block = mutableListOf<IndexedValue<StoryLine>>()
        while (i < lines.size && lines[i].speaker == speaker) {
            block += IndexedValue(i, lines[i])
            i++
        }
        result +=
            StorySpeakerBlock(
                speaker = speaker,
                isNarrator = speaker == NARRATOR_SPEAKER,
                lines = block,
            )
    }
    return result
}
