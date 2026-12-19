package app.kalbukas.ui.caselab

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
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
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import app.kalbukas.ui.components.CaseAvatar
import app.kalbukas.ui.components.PlaceholderContent
import app.kalbukas.ui.components.TintedPill
import app.kalbukas.ui.components.rememberKalbukasHaptics
import app.kalbukas.ui.theme.KalbukasTheme
import app.kalbukas.ui.theme.ModernUi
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
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CaseScreen(
    state: CaseUiState,
    onBack: () -> Unit,
    onTrain: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val info = state.info
    val haptics = rememberKalbukasHaptics()
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(info?.name.orEmpty()) },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            haptics.tap()
                            onBack()
                        },
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_back),
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
            )
        },
        bottomBar = {
            if (info != null && info.drillCount > 0) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.fillMaxWidth().navigationBarsPadding()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
                        Button(
                            onClick = {
                                haptics.tap()
                                onTrain(info.case.code)
                            },
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth().padding(16.dp).heightIn(min = 54.dp),
                        ) {
                            Icon(painterResource(R.drawable.ic_play), contentDescription = null, Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                stringResource(R.string.case_train, info.drillCount),
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                    }
                }
            }
        },
    ) { padding ->
        when {
            state.loading -> {
                Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) { CircularProgressIndicator() }
            }

            info == null -> {
                Box(Modifier.fillMaxSize().padding(padding)) {
                    PlaceholderContent(R.drawable.ic_notes, stringResource(R.string.case_missing), "")
                }
            }

            else -> {
                CaseContent(info, Modifier.padding(padding))
            }
        }
    }
}

@Composable
private fun CaseContent(
    info: CaseInfo,
    modifier: Modifier,
) {
    val color = KalbukasTheme.colors.case(info.case)
    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item(key = "hero") {
            CaseHeroCard(info, color)
        }
        if (info.usageRu.isNotEmpty()) {
            item(key = "usage-title") { SectionTitle(stringResource(R.string.case_usage)) }
            item(key = "usage-card") { UsageCard(info.usageRu, color) }
        }
        if (info.endings.isNotEmpty()) {
            item(key = "endings-title") { SectionTitle(stringResource(R.string.case_endings)) }
            item(key = "endings-table") { EndingsTable(info.endings, color) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CaseHeroCard(
    info: CaseInfo,
    color: Color,
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = color.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                CaseAvatar(info.case, size = 56.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(info.name, style = MaterialTheme.typography.headlineSmall, color = color)
                    Text(
                        info.nameRu,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
            val questionsLabel =
                if (info.questions.isNotEmpty()) {
                    stringResource(R.string.case_questions, info.questions.joinToString(", "))
                } else {
                    stringResource(R.string.case_vocative_hint)
                }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = questionsLabel },
            ) {
                if (info.questions.isNotEmpty()) {
                    info.questions.forEach { q ->
                        TintedPill(
                            text = q,
                            containerColor = color.copy(alpha = 0.16f),
                            contentColor = color,
                            borderColor = color.copy(alpha = 0.4f),
                        )
                    }
                } else {
                    TintedPill(
                        text = stringResource(R.string.case_vocative_hint),
                        containerColor = color.copy(alpha = 0.14f),
                        contentColor = color,
                    )
                }
            }
        }
    }
}

@Composable
private fun UsageCard(
    items: List<String>,
    color: Color,
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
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
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.padding(horizontal = 4.dp).semantics { heading() },
    )
}

@Composable
private fun EndingsTable(
    endings: List<CaseEnding>,
    color: Color,
) {
    val scheme = MaterialTheme.colorScheme
    val modern = KalbukasTheme.isModern
    Surface(
        shape = MaterialTheme.shapes.large,
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outlineVariant),
        shadowElevation = ModernUi.cardElevation(1.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.height(IntrinsicSize.Min)) {
            if (!modern) {
                Box(Modifier.width(6.dp).fillMaxHeight().background(color))
            }
            Column(Modifier.weight(1f)) {
                Box(Modifier.fillMaxWidth().background(color.copy(alpha = 0.12f))) {
                    EndingHeaderRow()
                }
                endings.forEachIndexed { index, ending ->
                    HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.6f))
                    val rowBg = if (index % 2 == 1) scheme.surfaceContainerLow else scheme.surface
                    Box(Modifier.fillMaxWidth().background(rowBg)) {
                        EndingDataRow(ending, color)
                    }
                }
            }
        }
    }
}

@Composable
private fun EndingHeaderRow() {
    val style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(stringResource(R.string.case_column_paradigm), style = style, modifier = Modifier.weight(1.15f))
        Text(stringResource(R.string.case_column_singular), style = style, modifier = Modifier.weight(1f))
        Text(stringResource(R.string.case_column_plural), style = style, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun EndingDataRow(
    ending: CaseEnding,
    color: Color,
) {
    val cellStyle =
        MaterialTheme.typography.bodySmall.copy(
            fontSize = 13.sp,
            lineHeight = 18.sp,
            hyphens = Hyphens.Auto,
            lineBreak = LineBreak.Heading,
        )
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(ending.paradigm, style = cellStyle, modifier = Modifier.weight(1.15f))
        Text(formatEnding(ending.singular, color), style = cellStyle, modifier = Modifier.weight(1f))
        Text(formatEnding(ending.plural, color), style = cellStyle, modifier = Modifier.weight(1f))
    }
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
