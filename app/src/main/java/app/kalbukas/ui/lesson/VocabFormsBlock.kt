package app.kalbukas.ui.lesson

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.kalbukas.R
import app.kalbukas.domain.model.FormGender
import app.kalbukas.domain.model.FormNumber
import app.kalbukas.domain.model.GrammaticalCase
import app.kalbukas.domain.model.ThemeMode
import app.kalbukas.domain.model.VerbSlot
import app.kalbukas.domain.model.VocabFormEntry
import app.kalbukas.domain.model.VocabFormGroup
import app.kalbukas.domain.model.VocabFormLabel
import app.kalbukas.domain.model.VocabFormOrganizer
import app.kalbukas.domain.model.VocabFormSectionKind
import app.kalbukas.ui.theme.KalbukasTheme

/**
 * Structured declension/conjugation paradigm card for vocabulary flashcards and lists.
 * Uses aligned two-column rows in natural casing so Lithuanian diacritics stay easy to scan.
 */
@Composable
fun VocabFormsBlock(
    forms: Map<String, String>,
    headword: String,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val groups = remember(forms, headword) { VocabFormOrganizer.organize(forms, headword) }
    if (groups.isEmpty()) return

    val scheme = MaterialTheme.colorScheme
    val eyebrowText =
        if (groups.size == 1) {
            groupTitle(groups.single().kind)
        } else {
            val allConjugation = groups.all { it.kind.isConjugation() }
            stringResource(if (allConjugation) R.string.vocab_forms_conjugation else R.string.vocab_forms_other)
        }

    Surface(
        shape = if (compact) MaterialTheme.shapes.small else MaterialTheme.shapes.medium,
        color = scheme.surfaceContainerLow,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = if (compact) 0.45f else 0.6f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = if (compact) 12.dp else 14.dp,
                        vertical = if (compact) 8.dp else 12.dp,
                    ),
            verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp),
        ) {
            Text(
                text = eyebrowText,
                style = MaterialTheme.typography.labelMedium,
                color = scheme.primary,
            )

            groups.forEachIndexed { groupIndex, group ->
                GroupSection(
                    group = group,
                    showSubHeader = groups.size > 1,
                    compact = compact,
                    modifier = Modifier.padding(top = if (groupIndex > 0) (if (compact) 4.dp else 6.dp) else 0.dp),
                )
            }
        }
    }
}

@Composable
private fun GroupSection(
    group: VocabFormGroup,
    showSubHeader: Boolean,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier = modifier.fillMaxWidth()) {
        if (showSubHeader) {
            Text(
                text = groupTitle(group.kind),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = if (compact) 2.dp else 4.dp),
            )
        }
        group.entries.forEachIndexed { index, entry ->
            if (index > 0) {
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.35f))
            }
            VocabFormRow(entry = entry, compact = compact)
        }
    }
}

@Composable
private fun VocabFormRow(
    entry: VocabFormEntry,
    compact: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val tokens = KalbukasTheme.colors
    val labelStyle = if (compact) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium
    val valueStyle = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.titleMedium

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = if (compact) 5.dp else 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(modifier = Modifier.weight(1f)) {
            when (val label = entry.label) {
                is VocabFormLabel.CaseForm -> {
                    val caseColor = tokens.case(label.case)
                    val caseName = caseNameRu(label.case)
                    val modifiers =
                        buildList {
                            if (label.number == FormNumber.PL) add(stringResource(R.string.vocab_form_plural))
                            when (label.gender) {
                                FormGender.M -> {
                                    add(stringResource(R.string.vocab_gender_m))
                                }

                                FormGender.F -> {
                                    add(stringResource(R.string.vocab_gender_f))
                                }

                                null -> {}
                            }
                        }
                    val question = if (!compact) caseQuestionLt(label.case) else null
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier.size(8.dp).background(caseColor, CircleShape),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text =
                                    buildAnnotatedString {
                                        withStyle(SpanStyle(color = caseColor, fontWeight = FontWeight.Medium)) {
                                            append(caseName)
                                        }
                                        if (modifiers.isNotEmpty()) {
                                            withStyle(SpanStyle(color = scheme.onSurfaceVariant)) {
                                                append(" · ")
                                                append(modifiers.joinToString(" · "))
                                            }
                                        }
                                    },
                                style = labelStyle,
                            )
                            if (question != null) {
                                Text(
                                    text = question,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.onSurfaceVariant.copy(alpha = 0.78f),
                                )
                            }
                        }
                    }
                }

                is VocabFormLabel.GenderOnly -> {
                    Text(
                        text =
                            stringResource(
                                if (label.gender == FormGender.F) {
                                    R.string.vocab_form_gender_f_full
                                } else {
                                    R.string.vocab_form_gender_m_full
                                },
                            ),
                        style = labelStyle,
                        color = scheme.onSurfaceVariant,
                    )
                }

                is VocabFormLabel.VerbForm -> {
                    VerbSlotLabel(slot = label.slot, style = labelStyle)
                }

                is VocabFormLabel.Raw -> {
                    Text(
                        text = label.key,
                        style = labelStyle,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
        }

        Text(
            text = entry.value,
            style = valueStyle,
            fontWeight = FontWeight.SemiBold,
            color = scheme.onSurface,
            textAlign = TextAlign.End,
        )
    }
}

@Composable
private fun VerbSlotLabel(
    slot: VerbSlot,
    style: androidx.compose.ui.text.TextStyle,
) {
    val scheme = MaterialTheme.colorScheme
    when (slot) {
        VerbSlot.INF -> {
            Text(
                text = stringResource(R.string.vocab_form_slot_inf),
                style = style,
                color = scheme.onSurfaceVariant,
            )
        }

        VerbSlot.NEG_P3 -> {
            Text(
                text = stringResource(R.string.vocab_form_slot_neg),
                style = style,
                color = scheme.onSurfaceVariant,
            )
        }

        VerbSlot.SG1, VerbSlot.SG2, VerbSlot.P3, VerbSlot.PL1, VerbSlot.PL2 -> {
            val ltPronoun =
                when (slot) {
                    VerbSlot.SG1 -> "aš"
                    VerbSlot.SG2 -> "tu"
                    VerbSlot.P3 -> "jis / ji"
                    VerbSlot.PL1 -> "mes"
                    VerbSlot.PL2 -> "jūs"
                }
            val ruLabel =
                stringResource(
                    when (slot) {
                        VerbSlot.SG1 -> R.string.vocab_form_slot_sg1
                        VerbSlot.SG2 -> R.string.vocab_form_slot_sg2
                        VerbSlot.P3 -> R.string.vocab_form_slot_p3
                        VerbSlot.PL1 -> R.string.vocab_form_slot_pl1
                        else -> R.string.vocab_form_slot_pl2
                    },
                )
            Text(
                text =
                    buildAnnotatedString {
                        withStyle(SpanStyle(color = scheme.onSurface, fontWeight = FontWeight.Medium)) {
                            append(ltPronoun)
                        }
                        withStyle(SpanStyle(color = scheme.onSurfaceVariant)) {
                            append(" · ")
                            append(ruLabel)
                        }
                    },
                style = style,
            )
        }
    }
}

private fun VocabFormSectionKind.isConjugation(): Boolean =
    this != VocabFormSectionKind.DECLENSION && this != VocabFormSectionKind.OTHER

@Composable
private fun groupTitle(kind: VocabFormSectionKind): String =
    stringResource(
        when (kind) {
            VocabFormSectionKind.DECLENSION -> R.string.vocab_forms_declension
            VocabFormSectionKind.CONJUGATION_INFINITIVE -> R.string.vocab_forms_infinitive
            VocabFormSectionKind.CONJUGATION_PRESENT -> R.string.vocab_forms_tense_present
            VocabFormSectionKind.CONJUGATION_PAST -> R.string.vocab_forms_tense_past
            VocabFormSectionKind.CONJUGATION_PAST_FREQ -> R.string.vocab_forms_tense_past_freq
            VocabFormSectionKind.CONJUGATION_FUTURE -> R.string.vocab_forms_tense_future
            VocabFormSectionKind.CONJUGATION_IMPERATIVE -> R.string.vocab_forms_mood_imperative
            VocabFormSectionKind.CONJUGATION_CONDITIONAL -> R.string.vocab_forms_mood_conditional
            VocabFormSectionKind.OTHER -> R.string.vocab_forms_other
        },
    )

@Composable
private fun caseNameRu(case: GrammaticalCase): String =
    stringResource(
        when (case) {
            GrammaticalCase.NOMINATIVE -> R.string.vocab_form_nom
            GrammaticalCase.GENITIVE -> R.string.vocab_form_gen
            GrammaticalCase.DATIVE -> R.string.vocab_form_dat
            GrammaticalCase.ACCUSATIVE -> R.string.vocab_form_acc
            GrammaticalCase.INSTRUMENTAL -> R.string.vocab_form_ins
            GrammaticalCase.LOCATIVE -> R.string.vocab_form_loc
            GrammaticalCase.VOCATIVE -> R.string.vocab_form_voc
        },
    )

private fun caseQuestionLt(case: GrammaticalCase): String? =
    when (case) {
        GrammaticalCase.NOMINATIVE -> "kas?"
        GrammaticalCase.GENITIVE -> "ko?"
        GrammaticalCase.DATIVE -> "kam?"
        GrammaticalCase.ACCUSATIVE -> "ką?"
        GrammaticalCase.INSTRUMENTAL -> "kuo?"
        GrammaticalCase.LOCATIVE -> "kur?"
        GrammaticalCase.VOCATIVE -> null
    }

@Preview(showBackground = true)
@Composable
private fun VocabFormsBlockLightPreview() {
    KalbukasTheme(ThemeMode.LIGHT) {
        VocabFormsPreviewContent()
    }
}

@Preview(showBackground = true)
@Composable
private fun VocabFormsBlockDarkPreview() {
    KalbukasTheme(ThemeMode.DARK) {
        VocabFormsPreviewContent()
    }
}

@Composable
private fun VocabFormsPreviewContent() {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            VocabFormsBlock(
                headword = "aš",
                forms =
                    linkedMapOf(
                        "GEN.SG" to "manęs",
                        "DAT.SG" to "man",
                        "ACC.SG" to "mane",
                        "INS.SG" to "manimi",
                        "LOC.SG" to "manyje",
                    ),
            )
            VocabFormsBlock(
                headword = "būti",
                forms =
                    linkedMapOf(
                        "INF" to "būti",
                        "PRES.1SG" to "esu",
                        "PRES.2SG" to "esi",
                        "PRES.3" to "yra",
                        "PRES.1PL" to "esame",
                        "PRES.2PL" to "esate",
                        "NEG.PRES.3" to "nėra",
                        "PAST.3" to "buvo",
                    ),
            )
        }
    }
}
