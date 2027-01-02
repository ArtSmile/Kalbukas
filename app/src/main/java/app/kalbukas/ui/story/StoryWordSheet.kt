package app.kalbukas.ui.story

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.kalbukas.R
import app.kalbukas.domain.model.StoryToken
import app.kalbukas.ui.components.AudioButton
import app.kalbukas.ui.components.CaseTagPill
import app.kalbukas.ui.components.PrimaryPillButton
import app.kalbukas.ui.components.TintedPill
import app.kalbukas.ui.components.rememberKalbukasHaptics
import app.kalbukas.ui.theme.KalbukasMotion
import app.kalbukas.ui.theme.KalbukasTheme

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun WordSheet(
    token: StoryToken,
    displayWord: String,
    caseName: Pair<String, String>?,
    inDeck: Boolean,
    speaking: Boolean,
    onSpeak: () -> Unit,
    onAdd: () -> Unit,
    onDismiss: () -> Unit,
) {
    val haptics = rememberKalbukasHaptics()
    val scheme = MaterialTheme.colorScheme
    val baltic = KalbukasTheme.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = scheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 24.dp, end = 24.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        displayWord,
                        style = MaterialTheme.typography.headlineMedium,
                        color = scheme.primary,
                    )
                    token.ru?.let {
                        Text(it, style = MaterialTheme.typography.titleLarge, color = scheme.onSurface)
                    }
                }
                AudioButton(onClick = onSpeak, playing = speaking, size = 50.dp)
            }
            val lemma = token.lemma
            if (lemma != null && lemma != token.text) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = scheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        stringResource(R.string.word_lemma, lemma),
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
            val labels = grammarLabels(token)
            val case = token.case
            if (labels.isNotEmpty() || (case != null && caseName != null)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (case != null && caseName != null) {
                        CaseTagPill(
                            case = case,
                            label = caseName.first,
                        )
                    }
                    labels.forEach { label ->
                        TintedPill(text = label)
                    }
                }
            }
            if (token.cardId != null) {
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.6f))
                AnimatedContent(
                    targetState = inDeck,
                    transitionSpec = {
                        fadeIn(tween(KalbukasMotion.SHORT_MS)) togetherWith fadeOut(tween(KalbukasMotion.FAST_MS))
                    },
                    label = "word-deck-cta",
                ) { alreadyInDeck ->
                    if (alreadyInDeck) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = baltic.successContainer,
                            border = BorderStroke(1.dp, baltic.success.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    painterResource(R.drawable.ic_check),
                                    contentDescription = null,
                                    tint = baltic.success,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    stringResource(R.string.word_in_deck),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = baltic.onSuccessContainer,
                                )
                            }
                        }
                    } else {
                        PrimaryPillButton(
                            onClick = {
                                haptics.confirm()
                                onAdd()
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        ) {
                            Icon(
                                painterResource(R.drawable.ic_add),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.word_add), style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun grammarLabels(token: StoryToken): List<String> =
    buildList {
        posLabel(token.pos)?.let { add(stringResource(it)) }
        when (token.number) {
            "SG" -> add(stringResource(R.string.grammar_num_SG))
            "PL" -> add(stringResource(R.string.grammar_num_PL))
        }
        when (token.gender) {
            "M" -> add(stringResource(R.string.grammar_gender_M))
            "F" -> add(stringResource(R.string.grammar_gender_F))
        }
        when (token.tense) {
            "PRES" -> add(stringResource(R.string.grammar_tense_PRES))
            "PAST" -> add(stringResource(R.string.grammar_tense_PAST))
            "FUT" -> add(stringResource(R.string.grammar_tense_FUT))
        }
        token.person?.let { add(stringResource(R.string.grammar_person, it)) }
        when (token.mood) {
            "IMP" -> add(stringResource(R.string.grammar_mood_IMP))
            "COND" -> add(stringResource(R.string.grammar_mood_COND))
        }
    }

private fun posLabel(pos: String): Int? =
    when (pos) {
        "NOUN" -> R.string.grammar_pos_NOUN
        "VERB" -> R.string.grammar_pos_VERB
        "ADJ" -> R.string.grammar_pos_ADJ
        "ADV" -> R.string.grammar_pos_ADV
        "PRON" -> R.string.grammar_pos_PRON
        "PREP" -> R.string.grammar_pos_PREP
        "NUM" -> R.string.grammar_pos_NUM
        "PART" -> R.string.grammar_pos_PART
        "CONJ" -> R.string.grammar_pos_CONJ
        "INTJ" -> R.string.grammar_pos_INTJ
        else -> null
    }
