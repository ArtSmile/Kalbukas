package app.kalbukas.ui.cheatsheet

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import app.kalbukas.ui.components.CheatSheetPageBody
import app.kalbukas.ui.components.KalbukasBottomActionBar
import app.kalbukas.ui.components.KalbukasStageHeader
import app.kalbukas.ui.components.PlaceholderContent
import app.kalbukas.ui.components.PrimaryPillButton
import app.kalbukas.ui.components.StageCompactPill
import app.kalbukas.ui.components.StageIconButton
import app.kalbukas.ui.components.rememberKalbukasHaptics
import app.kalbukas.ui.components.rememberStageCollapseFraction
import app.kalbukas.ui.theme.KalbukasMotion
import app.kalbukas.ui.theme.KalbukasTheme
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

/** Grammar cheat sheet before a unit (SPEC.md §1, "микро-подсказки"): 2-4 short pages. */
@Composable
fun CheatSheetScreen(
    state: CheatSheetUiState,
    speakingText: String?,
    onSpeak: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sheet = state.sheet
    val haptics = rememberKalbukasHaptics()
    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        when {
            state.loading -> {
                Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
            }

            sheet == null || sheet.pages.isEmpty() -> {
                Column(Modifier.fillMaxSize()) {
                    KalbukasStageHeader(
                        title = stringResource(R.string.learn_cheat_sheet),
                        collapseFraction = 1f,
                        compactOnly = true,
                        navigationIcon = {
                            StageIconButton(
                                iconRes = R.drawable.ic_back,
                                contentDescription = stringResource(R.string.action_back),
                                onClick = {
                                    haptics.tap()
                                    onBack()
                                },
                            )
                        },
                    )
                    PlaceholderContent(R.drawable.ic_notes, stringResource(R.string.cheat_sheet_missing), "")
                }
            }

            else -> {
                Pages(sheet, speakingText, onSpeak, onBack, Modifier.fillMaxSize())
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
    val scrollStates = remember { mutableStateMapOf<Int, ScrollState>() }
    val activeScroll = scrollStates.getOrPut(pager.currentPage) { ScrollState(0) }
    val collapseFraction by rememberStageCollapseFraction(activeScroll)
    var headerHeight by remember { mutableStateOf(164.dp) }
    val currentPage = sheet.pages[pager.currentPage]
    val progressRail = (pager.currentPage + 1).toFloat() / sheet.pages.size.coerceAtLeast(1)

    Column(modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            HorizontalPager(pager, Modifier.fillMaxSize()) { index ->
                val pageScroll = scrollStates.getOrPut(index) { ScrollState(0) }
                CheatSheetPageBody(
                    page = sheet.pages[index],
                    speakingText = speakingText,
                    onSpeak = onSpeak,
                    showTitle = false,
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(pageScroll)
                            .padding(start = 20.dp, end = 20.dp, top = headerHeight + 12.dp, bottom = 20.dp),
                )
            }
            KalbukasStageHeader(
                title = currentPage.title,
                subtitle = stringResource(R.string.cheat_sheet_stage_subtitle, sheet.unitTitle),
                collapseFraction = collapseFraction,
                progressRail = progressRail,
                onExpandedHeightMeasured = { if (it > headerHeight || collapseFraction == 0f) headerHeight = it },
                navigationIcon = {
                    StageIconButton(
                        iconRes = R.drawable.ic_back,
                        contentDescription = stringResource(R.string.action_back),
                        onClick = {
                            haptics.tap()
                            onDone()
                        },
                    )
                },
                topTrailingPersistent = {
                    StageCompactPill(
                        text = stringResource(R.string.cheat_sheet_page_short, pager.currentPage + 1, sheet.pages.size),
                    )
                },
                modifier = Modifier.align(Alignment.TopCenter),
            )
        }
        KalbukasBottomActionBar {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val label = stringResource(R.string.cheat_sheet_page, pager.currentPage + 1, sheet.pages.size)
                Row(
                    Modifier.semantics { contentDescription = label },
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
                PrimaryPillButton(
                    onClick = {
                        haptics.tap()
                        if (last) onDone() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 50.dp),
                ) {
                    Text(
                        stringResource(if (last) R.string.cheat_sheet_done else R.string.cheat_sheet_next),
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                    )
                }
            }
        }
    }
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
                            CheatSheetBlock.Text("Прямое дополнение стоит в Galininkas (винительном падеже)."),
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
