package app.kalbukas.ui.caselab

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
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
import app.kalbukas.ui.components.PlaceholderContent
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
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(info?.name.orEmpty()) },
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
        bottomBar = {
            if (info != null && info.drillCount > 0) {
                Button(
                    onClick = { onTrain(info.case.code) },
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(16.dp)
                            .heightIn(min = 54.dp),
                ) {
                    Text(
                        stringResource(R.string.case_train, info.drillCount),
                        style = MaterialTheme.typography.titleMedium,
                    )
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
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(56.dp).background(color, CircleShape), contentAlignment = Alignment.Center) {
                    Text(
                        info.name.take(1),
                        color = MaterialTheme.colorScheme.surface,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Column(Modifier.padding(start = 16.dp)) {
                    Text(info.name, style = MaterialTheme.typography.headlineSmall, color = color)
                    Text(info.nameRu, style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(R.string.case_questions, info.questions.joinToString(", ")),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (info.usageRu.isNotEmpty()) {
            item { SectionTitle(stringResource(R.string.case_usage)) }
            items(info.usageRu) { usage ->
                Row {
                    Box(Modifier.padding(top = 8.dp).size(8.dp).background(color, CircleShape))
                    Text(usage, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 12.dp))
                }
            }
        }
        if (info.endings.isNotEmpty()) {
            item { SectionTitle(stringResource(R.string.case_endings)) }
            item { EndingsTable(info.endings, color) }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
}

@Composable
private fun EndingsTable(
    endings: List<CaseEnding>,
    color: Color,
) {
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.height(IntrinsicSize.Min)) {
            Box(Modifier.width(6.dp).fillMaxHeight().background(color))
            Column(Modifier.padding(vertical = 8.dp)) {
                EndingRow(
                    stringResource(R.string.case_column_paradigm),
                    stringResource(R.string.case_column_singular),
                    stringResource(R.string.case_column_plural),
                    header = true,
                )
                endings.forEach { ending ->
                    HorizontalDivider()
                    EndingRow(ending.paradigm, ending.singular, ending.plural, header = false)
                }
            }
        }
    }
}

@Composable
private fun EndingRow(
    paradigm: String,
    singular: String,
    plural: String,
    header: Boolean,
) {
    val style = if (header) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodyMedium
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
        Text(paradigm, style = style, modifier = Modifier.weight(1.1f))
        Text(
            singular,
            style = style,
            fontWeight = if (header) null else FontWeight.Medium,
            modifier = Modifier.weight(1f),
        )
        Text(plural, style = style, modifier = Modifier.weight(1f))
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
                CaseEnding("-ė (gatvė)", "-ėje (gatvėje)", "-ėse (gatvėse)"),
            ),
        drillCount = 6,
    )

@Preview(name = "Light", showBackground = true)
@Composable
private fun CaseLightPreview() {
    KalbukasTheme(ThemeMode.LIGHT) { CaseScreen(CaseUiState(false, previewInfo), {}, {}) }
}

@Preview(name = "Dark", showBackground = true, backgroundColor = 0xFF1C2124)
@Composable
private fun CaseDarkPreview() {
    KalbukasTheme(ThemeMode.DARK) { CaseScreen(CaseUiState(false, previewInfo), {}, {}) }
}
