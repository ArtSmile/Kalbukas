package app.kalbukas.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import app.kalbukas.R
import app.kalbukas.domain.model.CheatSheetBlock
import app.kalbukas.domain.model.CheatSheetPage
import app.kalbukas.domain.model.GrammaticalCase
import app.kalbukas.ui.theme.KalbukasTheme

/** Horizontally scrollable page tabs for switching between theory pages inside a lesson or bottom sheet. */
@Composable
fun CheatSheetPageSelector(
    pages: List<CheatSheetPage>,
    selectedIndex: Int,
    recommendedIndex: Int?,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val haptics = rememberKalbukasHaptics()
    Row(
        modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        pages.forEachIndexed { index, page ->
            val selected = index == selectedIndex
            val label =
                if (recommendedIndex == index && pages.size > 1) {
                    "${index + 1}. ${page.title} ★"
                } else {
                    "${index + 1}. ${page.title}"
                }
            FilterChip(
                selected = selected,
                onClick = {
                    if (!selected) {
                        haptics.tap()
                        onSelect(index)
                    }
                },
                label = {
                    Text(
                        text = label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelLarge,
                    )
                },
                colors =
                    FilterChipDefaults.filterChipColors(
                        selectedContainerColor = scheme.primaryContainer,
                        selectedLabelColor = scheme.onPrimaryContainer,
                    ),
            )
        }
    }
}

/**
 * Shared cheat-sheet page body (text, tips, audio examples, and responsive tables).
 * Deliberately free of internal scrolling so it embeds cleanly in both full screens and modal bottom sheets.
 */
@Composable
fun CheatSheetPageBody(
    page: CheatSheetPage,
    speakingText: String?,
    onSpeak: (String) -> Unit,
    modifier: Modifier = Modifier,
    showTitle: Boolean = true,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (showTitle) {
            Text(
                page.title,
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { heading() },
            )
        }
        page.blocks.forEach { block ->
            when (block) {
                is CheatSheetBlock.Text -> {
                    Text(block.ru, style = MaterialTheme.typography.bodyLarge)
                }

                is CheatSheetBlock.Tip -> {
                    CheatSheetTipCard(block.ru)
                }

                is CheatSheetBlock.Example -> {
                    CheatSheetExampleRow(
                        block,
                        speakingText == block.lt,
                    ) { onSpeak(block.lt) }
                }

                is CheatSheetBlock.Table -> {
                    CheatSheetTableBlock(block)
                }
            }
        }
    }
}

@Composable
private fun CheatSheetTipCard(text: String) {
    val scheme = MaterialTheme.colorScheme
    KalbukasCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = scheme.secondaryContainer,
        contentColor = scheme.onSecondaryContainer,
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                stringResource(R.string.cheat_sheet_tip),
                style = MaterialTheme.typography.labelLarge,
                color = scheme.onSecondaryContainer,
            )
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSecondaryContainer,
            )
        }
    }
}

@Composable
private fun CheatSheetExampleRow(
    example: CheatSheetBlock.Example,
    playing: Boolean,
    onPlay: () -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    val text =
        buildAnnotatedString {
            var rest = example.lt
            // Bold every highlighted fragment, in order of appearance.
            while (rest.isNotEmpty()) {
                val hit =
                    example.highlight
                        .mapNotNull { h -> rest.indexOf(h).takeIf { it >= 0 }?.let { it to h } }
                        .minByOrNull { it.first }
                if (hit == null) {
                    append(rest)
                    break
                }
                append(rest.substring(0, hit.first))
                withStyle(SpanStyle(color = accent, fontWeight = FontWeight.Bold)) { append(hit.second) }
                rest = rest.substring(hit.first + hit.second.length)
            }
        }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AudioButton(onClick = onPlay, playing = playing, size = 48.dp)
        Column(Modifier.weight(1f)) {
            Text(text, style = MaterialTheme.typography.titleLarge)
            Text(
                example.ru,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CheatSheetTableBlock(table: CheatSheetBlock.Table) {
    val case = table.case
    KalbukasTable(
        headers = table.header,
        rows = table.rows,
        accentColor = case?.let { KalbukasTheme.colors.case(it) },
        topBanner =
            case?.let {
                { CaseTagPill(case = it, label = it.displayName()) }
            },
    )
}

/** The case name is always printed next to its color (SPEC.md §6.4). */
fun GrammaticalCase.displayName(): String =
    when (this) {
        GrammaticalCase.NOMINATIVE -> "Vardininkas"
        GrammaticalCase.GENITIVE -> "Kilmininkas"
        GrammaticalCase.DATIVE -> "Naudininkas"
        GrammaticalCase.ACCUSATIVE -> "Galininkas"
        GrammaticalCase.INSTRUMENTAL -> "Įnagininkas"
        GrammaticalCase.LOCATIVE -> "Vietininkas"
        GrammaticalCase.VOCATIVE -> "Šauksmininkas"
    }
