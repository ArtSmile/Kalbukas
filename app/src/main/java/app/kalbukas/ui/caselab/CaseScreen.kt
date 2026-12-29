package app.kalbukas.ui.caselab

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.kalbukas.R
import app.kalbukas.domain.model.CaseEnding
import app.kalbukas.domain.model.CaseInfo
import app.kalbukas.domain.model.GrammaticalCase
import app.kalbukas.domain.model.ThemeMode
import app.kalbukas.domain.repository.CaseLabRepository
import app.kalbukas.ui.components.BannerActionButton
import app.kalbukas.ui.components.GlassPill
import app.kalbukas.ui.components.KalbukasCard
import app.kalbukas.ui.components.KalbukasStageHeader
import app.kalbukas.ui.components.KalbukasTable
import app.kalbukas.ui.components.PlaceholderContent
import app.kalbukas.ui.components.SectionHeading
import app.kalbukas.ui.components.StageCompactPill
import app.kalbukas.ui.components.StageIconButton
import app.kalbukas.ui.components.StageTone
import app.kalbukas.ui.components.rememberKalbukasHaptics
import app.kalbukas.ui.components.rememberStageCollapseFraction
import app.kalbukas.ui.theme.KalbukasTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CaseUiState(
    val loading: Boolean = true,
    val info: CaseInfo? = null,
)

@HiltViewModel
class CaseViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        caseLab: CaseLabRepository,
    ) : ViewModel() {
        private val mutableState = MutableStateFlow(CaseUiState())
        val state: StateFlow<CaseUiState> = mutableState.asStateFlow()

        init {
            val case = savedStateHandle.get<String>(CASE_CODE_ARG)?.let(GrammaticalCase::fromCode)
            viewModelScope.launch { mutableState.value = CaseUiState(false, case?.let { caseLab.getCase(it) }) }
        }

        companion object {
            const val CASE_CODE_ARG = "caseCode"
        }
    }

@Composable
fun CaseRoute(
    onBack: () -> Unit,
    onTrain: (String) -> Unit,
    viewModel: CaseViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    CaseScreen(state, onBack, onTrain)
}

/** Reference card of one case: questions, when to use it, endings by word type, and the way to its drills. */
@Composable
fun CaseScreen(
    state: CaseUiState,
    onBack: () -> Unit,
    onTrain: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val info = state.info
    val haptics = rememberKalbukasHaptics()
    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        when {
            state.loading -> {
                Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
            }

            info == null -> {
                Column(Modifier.fillMaxSize()) {
                    KalbukasStageHeader(
                        title = stringResource(R.string.review_case_lab),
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
                    PlaceholderContent(R.drawable.ic_notes, stringResource(R.string.case_missing), "")
                }
            }

            else -> {
                CaseContent(
                    info = info,
                    onBack = {
                        haptics.tap()
                        onBack()
                    },
                    onTrain = {
                        haptics.tap()
                        onTrain(info.case.code)
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CaseContent(
    info: CaseInfo,
    onBack: () -> Unit,
    onTrain: () -> Unit,
    modifier: Modifier,
) {
    val color = KalbukasTheme.colors.case(info.case)
    val stageColor = KalbukasTheme.colors.caseStage(info.case)
    val listState = rememberLazyListState()
    val collapseFraction by rememberStageCollapseFraction(listState)
    var headerHeight by remember { mutableStateOf(212.dp) }
    val questionsLabel =
        if (info.questions.isNotEmpty()) {
            stringResource(R.string.case_questions, info.questions.joinToString(" "))
        } else {
            stringResource(R.string.case_vocative_hint)
        }

    Box(modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "header-spacer") {
                Spacer(Modifier.height(headerHeight))
            }
            if (info.usageRu.isNotEmpty()) {
                item(key = "usage-title") {
                    SectionHeading(
                        stringResource(R.string.case_usage),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
                item(key = "usage-card") { UsageCard(info.usageRu, color) }
            }
            if (info.endings.isNotEmpty()) {
                item(key = "endings-title") {
                    SectionHeading(
                        stringResource(R.string.case_endings),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
                item(key = "endings-table") { EndingsTable(info.endings, color) }
            }
        }
        KalbukasStageHeader(
            title = info.name,
            subtitle = info.nameRu,
            tone = StageTone.Custom(stageColor),
            collapseFraction = collapseFraction,
            onExpandedHeightMeasured = { if (it > headerHeight || collapseFraction == 0f) headerHeight = it },
            navigationIcon = {
                StageIconButton(
                    iconRes = R.drawable.ic_back,
                    contentDescription = stringResource(R.string.action_back),
                    onClick = onBack,
                )
            },
            topTrailingExpanded = {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = questionsLabel },
                ) {
                    if (info.questions.isNotEmpty()) {
                        info.questions.forEach { q ->
                            GlassPill(contentColor = Color.White) {
                                Text(
                                    text = q,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                        }
                    } else {
                        GlassPill(contentColor = Color.White) {
                            Text(
                                text = stringResource(R.string.case_vocative_hint),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }
                }
            },
            topTrailingCompact =
                if (info.drillCount > 0) {
                    {
                        StageCompactPill(
                            text = "${info.drillCount}",
                            iconRes = R.drawable.ic_play,
                            darkFill = true,
                            onClick = onTrain,
                        )
                    }
                } else {
                    null
                },
            expandedBody =
                if (info.drillCount > 0) {
                    {
                        BannerActionButton(
                            onClick = onTrain,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(painterResource(R.drawable.ic_play), contentDescription = null, Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                stringResource(R.string.case_train, info.drillCount),
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                    }
                } else {
                    null
                },
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }
}

@Composable
private fun UsageCard(
    items: List<String>,
    color: Color,
) {
    KalbukasCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items.forEach { usage ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.padding(top = 8.dp).size(8.dp).background(color, CircleShape))
                    Text(usage, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun EndingsTable(
    endings: List<CaseEnding>,
    color: Color,
) {
    val headers =
        listOf(
            stringResource(R.string.case_column_paradigm),
            stringResource(R.string.case_column_singular),
            stringResource(R.string.case_column_plural),
        )
    val rows =
        endings.map { ending ->
            listOf(
                AnnotatedString(ending.paradigm),
                formatEnding(ending.singular, color),
                formatEnding(ending.plural, color),
            )
        }
    KalbukasTable(
        headers = headers,
        rows = rows,
        accentColor = color,
        columnWeights = listOf(1.15f, 1f, 1f),
    )
}

/** Highlights the ending prefix (before " (") in the case color so suffix patterns stand out immediately. */
private fun formatEnding(
    raw: String,
    color: Color,
): AnnotatedString =
    buildAnnotatedString {
        val split = raw.indexOf(" (")
        if (split > 0) {
            withStyle(SpanStyle(color = color, fontWeight = FontWeight.SemiBold)) {
                append(raw.substring(0, split))
            }
            append(raw.substring(split))
        } else {
            withStyle(SpanStyle(color = color, fontWeight = FontWeight.SemiBold)) {
                append(raw)
            }
        }
    }

private val previewInfo =
    CaseInfo(
        case = GrammaticalCase.LOCATIVE,
        name = "Vietininkas",
        nameRu = "Местный",
        questions = listOf("kur?", "kame?"),
        usageRu = listOf("Где находится предмет или действие: mieste, Vilniuje, kavinėje"),
        endings =
            listOf(
                CaseEnding("-as (miestas)", "-e (mieste)", "-uose (miestuose)"),
                CaseEnding("-ius (skaičius, Vilnius)", "-iuje (skaičiuje, Vilniuje)", "-iuose (skaičiuose)"),
                CaseEnding("-ė (gatvė)", "-ėje (gatvėje)", "-ėse (gatvėse)"),
            ),
        drillCount = 6,
    )

@Preview(name = "Light 360dp", widthDp = 360, showBackground = true)
@Composable
private fun CaseLightPreview() {
    KalbukasTheme(ThemeMode.LIGHT) { CaseScreen(CaseUiState(false, previewInfo), {}, {}) }
}

@Preview(name = "Dark 360dp", widthDp = 360, showBackground = true, backgroundColor = 0xFF1C2124)
@Composable
private fun CaseDarkPreview() {
    KalbukasTheme(ThemeMode.DARK) { CaseScreen(CaseUiState(false, previewInfo), {}, {}) }
}
