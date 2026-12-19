package app.kalbukas.ui.cheatsheet

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalbukas.R
import app.kalbukas.domain.model.CheatSheet
import app.kalbukas.domain.model.CheatSheetBlock
import app.kalbukas.domain.model.CheatSheetPage
import app.kalbukas.domain.model.GrammaticalCase
import app.kalbukas.domain.model.ThemeMode
import app.kalbukas.ui.components.AudioButton
import app.kalbukas.ui.components.CaseTagPill
import app.kalbukas.ui.components.PlaceholderContent
import app.kalbukas.ui.components.rememberKalbukasHaptics
import app.kalbukas.ui.theme.KalbukasMotion
import app.kalbukas.ui.theme.KalbukasTheme
import app.kalbukas.ui.theme.ModernUi
import kotlinx.coroutines.launch

@Composable
fun CheatSheetRoute(
    onBack: () -> Unit,
    viewModel: CheatSheetViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val speaking by viewModel.speaking.collectAsStateWithLifecycle()
    CheatSheetScreen(state, speaking, onSpeak = viewModel::speak, onBack = onBack)
}

/** Grammar cheat sheet before a unit (SPEC.md §1, "микро-подсказки"): 2–3 short pages. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CheatSheetScreen(
    state: CheatSheetUiState,
    speakingText: String?,
    onSpeak: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(state.sheet?.let { stringResource(R.string.cheat_sheet_title, it.unitTitle) }.orEmpty())
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painterResource(R.drawable.ic_back),
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
            )
        },
    ) { padding ->
        val sheet = state.sheet
        when {
            state.loading -> {
                Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) { CircularProgressIndicator() }
            }

            sheet == null || sheet.pages.isEmpty() -> {
                Box(Modifier.fillMaxSize().padding(padding)) {
                    PlaceholderContent(R.drawable.ic_notes, stringResource(R.string.cheat_sheet_missing), "")
                }
            }

            else -> {
                Pages(sheet, speakingText, onSpeak, onBack, Modifier.padding(padding))
            }
        }
    }
}

@Composable
private fun Pages(
    sheet: CheatSheet,
    speakingText: String?,
    onSpeak: (String) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pager = rememberPagerState { sheet.pages.size }
    val scope = rememberCoroutineScope()
    val haptics = rememberKalbukasHaptics()
    Column(modifier.fillMaxSize()) {
        HorizontalPager(pager, Modifier.weight(1f)) { index ->
            PageContent(sheet.pages[index], speakingText, onSpeak)
        }
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val label = stringResource(R.string.cheat_sheet_page, pager.currentPage + 1, sheet.pages.size)
            Row(
                Modifier.weight(1f).semantics { contentDescription = label },
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(sheet.pages.size) { i ->
                    val active = i == pager.currentPage
                    val width by animateDpAsState(
                        targetValue = if (active) 22.dp else 8.dp,
                        animationSpec = KalbukasMotion.snappySpring(),
                        label = "dot-$i",
                    )
                    Box(
                        Modifier
                            .width(width)
                            .height(8.dp)
                            .background(
                                if (active) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                },
                                CircleShape,
                            ),
                    )
                }
            }
            val last = pager.currentPage == sheet.pages.lastIndex
            Button(
                onClick = {
                    haptics.tap()
                    if (last) onDone() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                },
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(if (last) R.string.cheat_sheet_done else R.string.cheat_sheet_next))
            }
        }
    }
}

@Composable
private fun PageContent(
    page: CheatSheetPage,
    speakingText: String?,
    onSpeak: (String) -> Unit,
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(page.title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
        page.blocks.forEach { block ->
            when (block) {
                is CheatSheetBlock.Text -> Text(block.ru, style = MaterialTheme.typography.bodyLarge)
                is CheatSheetBlock.Tip -> TipCard(block.ru)
                is CheatSheetBlock.Example -> ExampleRow(block, speakingText == block.lt) { onSpeak(block.lt) }
                is CheatSheetBlock.Table -> TableBlock(block)
            }
        }
    }
}

@Composable
private fun TipCard(text: String) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Column(Modifier.padding(16.dp)) {
            Text(
                stringResource(R.string.cheat_sheet_tip),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}

@Composable
private fun ExampleRow(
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
private fun TableBlock(table: CheatSheetBlock.Table) {
    val case = table.case
    val modern = KalbukasTheme.isModern
    val scheme = MaterialTheme.colorScheme
    if (modern) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = scheme.surface,
            border = BorderStroke(1.dp, scheme.outlineVariant),
            shadowElevation = ModernUi.cardElevation(1.dp),
        ) {
            Column(Modifier.horizontalScroll(rememberScrollState()).padding(14.dp)) {
                if (case != null) {
                    CaseTagPill(
                        case = case,
                        label = case.displayName(),
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
                TableRow(table.header, header = true)
                HorizontalDivider(color = scheme.outlineVariant)
                table.rows.forEach { TableRow(it, header = false) }
            }
        }
    } else {
        Card(Modifier.fillMaxWidth()) {
            Row(Modifier.height(IntrinsicSize.Min)) {
                if (case != null) {
                    Box(Modifier.width(6.dp).fillMaxHeight().background(KalbukasTheme.colors.case(case)))
                }
                Column(Modifier.horizontalScroll(rememberScrollState()).padding(12.dp)) {
                    if (case != null) {
                        Text(
                            case.displayName(),
                            style = MaterialTheme.typography.labelLarge,
                            color = KalbukasTheme.colors.case(case),
                        )
                    }
                    TableRow(table.header, header = true)
                    HorizontalDivider()
                    table.rows.forEach { TableRow(it, header = false) }
                }
            }
        }
    }
}

@Composable
private fun TableRow(
    cells: List<String>,
    header: Boolean,
) {
    Row(Modifier.padding(vertical = 6.dp)) {
        cells.forEach { cell ->
            Text(
                cell,
                style = if (header) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodyMedium,
                fontWeight = if (header) FontWeight.Bold else FontWeight.Normal,
                modifier = Modifier.widthIn(min = 96.dp, max = 180.dp).padding(end = 12.dp),
            )
        }
    }
}

/** The case name is always printed next to its color (SPEC.md §6.4). */
private fun GrammaticalCase.displayName(): String =
    when (this) {
        GrammaticalCase.NOMINATIVE -> "Vardininkas"
        GrammaticalCase.GENITIVE -> "Kilmininkas"
        GrammaticalCase.DATIVE -> "Naudininkas"
        GrammaticalCase.ACCUSATIVE -> "Galininkas"
        GrammaticalCase.INSTRUMENTAL -> "Įnagininkas"
        GrammaticalCase.LOCATIVE -> "Vietininkas"
        GrammaticalCase.VOCATIVE -> "Šauksmininkas"
    }

private val previewState =
    CheatSheetUiState(
        loading = false,
        sheet =
            CheatSheet(
                "u02",
                "В кафе",
                listOf(
                    CheatSheetPage(
                        "Galininkas",
                        listOf(
                            CheatSheetBlock.Text("Прямое дополнение стоит в винительном падеже."),
                            CheatSheetBlock.Table(
                                listOf("Vard.", "Gal."),
                                listOf(listOf("kava", "kavą")),
                                GrammaticalCase.ACCUSATIVE,
                            ),
                            CheatSheetBlock.Example("Aš geriu kavą.", "Я пью кофе.", listOf("kavą")),
                            CheatSheetBlock.Tip("Окончание -ą читается как долгое «а»."),
                        ),
                    ),
                ),
            ),
    )

@Preview(name = "Light")
@Composable
private fun CheatSheetLightPreview() {
    KalbukasTheme(ThemeMode.LIGHT) { CheatSheetScreen(previewState, null, {}, {}) }
}

@Preview(name = "Dark")
@Composable
private fun CheatSheetDarkPreview() {
    KalbukasTheme(ThemeMode.DARK) { CheatSheetScreen(previewState, null, {}, {}) }
}
