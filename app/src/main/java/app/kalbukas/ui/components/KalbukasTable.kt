package app.kalbukas.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kalbukas.R
import app.kalbukas.domain.model.GrammaticalCase
import app.kalbukas.domain.model.ThemeMode
import app.kalbukas.ui.theme.KalbukasTheme
import kotlin.math.ceil

internal enum class TableLayoutMode {
    FIT_GRID,
    STACKED_CARDS,
    SCROLLABLE_MATRIX,
}

internal data class TableLayoutDecision(
    val mode: TableLayoutMode,
    val weights: List<Float>,
)

/**
 * Selects the best mobile-first rendering mode and proportional column weights for a table:
 * - [TableLayoutMode.STACKED_CARDS] for wide prose / Q&A tables with 3+ columns.
 * - [TableLayoutMode.FIT_GRID] for compact 2–4 column tables that fit without awkward word breaks.
 * - [TableLayoutMode.SCROLLABLE_MATRIX] for wide matrices (5+ columns) or large font scales.
 */
internal fun decideTableLayout(
    headers: List<String>,
    rows: List<List<String>>,
    availableWidthDp: Float,
    fontScale: Float = 1f,
): TableLayoutDecision {
    val colCount = maxOf(headers.size, rows.maxOfOrNull { it.size } ?: 0)
    if (colCount == 0) return TableLayoutDecision(TableLayoutMode.FIT_GRID, emptyList())

    val maxLen = IntArray(colCount)
    val maxWord = IntArray(colCount)
    val allRows =
        buildList(rows.size + 1) {
            add(headers)
            addAll(rows)
        }
    for (row in allRows) {
        for (c in 0 until colCount) {
            val text = row.getOrNull(c).orEmpty().trim()
            if (text.length > maxLen[c]) maxLen[c] = text.length
            val longestToken =
                text
                    .split(' ', '/', '—', '–', '\n')
                    .maxOfOrNull { it.length }
                    ?: 0
            if (longestToken > maxWord[c]) maxWord[c] = longestToken
        }
    }

    val rawWeights =
        FloatArray(colCount) { c ->
            (maxLen[c].coerceAtMost(28) * 0.65f + maxWord[c].coerceAtMost(18) * 0.35f).coerceAtLeast(4.5f)
        }
    val weights = normalizeWeights(rawWeights, availableWidthDp, fontScale)

    val mode =
        when {
            colCount >= 3 && (maxLen.sum() >= 70 || maxLen.any { it >= 34 } || maxLen.count { it >= 24 } >= 2) -> {
                TableLayoutMode.STACKED_CARDS
            }

            colCount <= 2 -> {
                TableLayoutMode.FIT_GRID
            }

            colCount <= 4 -> {
                val gapDp = if (colCount >= 4) 6f else 8f
                val minColsSum =
                    (0 until colCount)
                        .sumOf { c ->
                            val wordWidth = maxWord[c] * 7.2f
                            val colWidth = if (colCount == 4) maxOf(wordWidth, maxLen[c] * 5.5f) else wordWidth
                            (maxOf(44f, colWidth + 4f) * fontScale).toDouble()
                        }.toFloat()
                val minGridWidthDp = 24f + gapDp * (colCount - 1) + minColsSum
                if (minGridWidthDp <= availableWidthDp) {
                    TableLayoutMode.FIT_GRID
                } else {
                    TableLayoutMode.SCROLLABLE_MATRIX
                }
            }

            else -> {
                TableLayoutMode.SCROLLABLE_MATRIX
            }
        }
    return TableLayoutDecision(mode = mode, weights = weights)
}

private fun normalizeWeights(
    raw: FloatArray,
    availableWidthDp: Float,
    fontScale: Float,
): List<Float> {
    val n = raw.size
    if (n == 0) return emptyList()
    if (n == 1) return listOf(1f)

    val sum = raw.sum().takeIf { it > 0f } ?: return List(n) { 1f / n }
    val normalized = FloatArray(n) { raw[it] / sum }
    if (availableWidthDp <= 0f) return normalized.toList()

    val minWeight = (44f * fontScale / availableWidthDp).coerceAtMost(1f / n)
    val locked = BooleanArray(n)
    var lockedSum = 0f
    while (true) {
        var changed = false
        val freeSum = (0 until n).filter { !locked[it] }.sumOf { raw[it].toDouble() }.toFloat()
        val remaining = (1f - lockedSum).coerceAtLeast(0f)
        if (freeSum <= 0f) break
        for (i in 0 until n) {
            if (!locked[i]) {
                val share = (raw[i] / freeSum) * remaining
                if (share < minWeight) {
                    normalized[i] = minWeight
                    locked[i] = true
                    lockedSum += minWeight
                    changed = true
                }
            }
        }
        if (!changed) {
            for (i in 0 until n) {
                if (!locked[i]) {
                    normalized[i] = (raw[i] / freeSum) * remaining
                }
            }
            break
        }
    }
    val finalSum = normalized.sum()
    return if (finalSum > 0f) normalized.map { it / finalSum } else List(n) { 1f / n }
}

/** Convenience overload for plain-text tables (used by cheat sheets). */
@Composable
fun KalbukasTable(
    headers: List<String>,
    rows: List<List<String>>,
    modifier: Modifier = Modifier,
    accentColor: Color? = null,
    topBanner: (@Composable () -> Unit)? = null,
    columnWeights: List<Float>? = null,
    forceGrid: Boolean = false,
) {
    val annotatedRows = remember(rows) { rows.map { row -> row.map { AnnotatedString(it) } } }
    KalbukasTable(
        headers = headers,
        rows = annotatedRows,
        modifier = modifier,
        accentColor = accentColor,
        topBanner = topBanner,
        columnWeights = columnWeights,
        forceGrid = forceGrid,
    )
}

/**
 * Mobile-first table component shared across Cheat Sheets and Case Lab.
 * Automatically picks between proportional grid, stacked key-value cards, and sticky-column scrollable matrix.
 */
@JvmName("KalbukasRichTable")
@Composable
fun KalbukasTable(
    headers: List<String>,
    rows: List<List<AnnotatedString>>,
    modifier: Modifier = Modifier,
    accentColor: Color? = null,
    topBanner: (@Composable () -> Unit)? = null,
    columnWeights: List<Float>? = null,
    forceGrid: Boolean = false,
) {
    val colCount = maxOf(headers.size, rows.maxOfOrNull { it.size } ?: 0)
    if (colCount == 0) return

    val plainRows = remember(rows) { rows.map { row -> row.map { it.text } } }
    val density = LocalDensity.current
    val fontScale = density.fontScale

    KalbukasCard(modifier = modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth()) {
            if (topBanner != null) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    topBanner()
                }
            }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val availableWidthDp = maxWidth.value
                val decision =
                    remember(headers, plainRows, availableWidthDp, fontScale, forceGrid, columnWeights) {
                        val computed = decideTableLayout(headers, plainRows, availableWidthDp, fontScale)
                        when {
                            forceGrid -> {
                                TableLayoutDecision(
                                    TableLayoutMode.FIT_GRID,
                                    resolveCustomWeights(columnWeights, computed.weights, colCount),
                                )
                            }

                            columnWeights != null && columnWeights.size == colCount -> {
                                computed.copy(weights = columnWeights)
                            }

                            else -> {
                                computed
                            }
                        }
                    }

                when (decision.mode) {
                    TableLayoutMode.FIT_GRID -> {
                        FitGridTable(
                            headers = headers,
                            rows = rows,
                            colCount = colCount,
                            weights = decision.weights,
                            accentColor = accentColor,
                        )
                    }

                    TableLayoutMode.STACKED_CARDS -> {
                        StackedCardsTable(
                            headers = headers,
                            rows = rows,
                            colCount = colCount,
                            accentColor = accentColor,
                        )
                    }

                    TableLayoutMode.SCROLLABLE_MATRIX -> {
                        ScrollableMatrixTable(
                            headers = headers,
                            rows = rows,
                            colCount = colCount,
                            accentColor = accentColor,
                        )
                    }
                }
            }
        }
    }
}

private fun resolveCustomWeights(
    custom: List<Float>?,
    fallback: List<Float>,
    colCount: Int,
): List<Float> {
    if (custom != null && custom.size == colCount) return custom
    if (fallback.size == colCount) return fallback
    return List(colCount) { 1f / colCount }
}

@Composable
private fun tableHeaderStyle(): TextStyle =
    MaterialTheme.typography.labelMedium.copy(
        fontWeight = FontWeight.SemiBold,
        lineHeight = 16.sp,
        hyphens = Hyphens.Auto,
        lineBreak = LineBreak.Heading,
    )

@Composable
private fun tableCellStyle(): TextStyle =
    MaterialTheme.typography.bodySmall.copy(
        fontSize = 13.sp,
        lineHeight = 18.sp,
        hyphens = Hyphens.Auto,
        lineBreak = LineBreak.Heading,
        fontFeatureSettings = "tnum",
    )

@Composable
private fun FitGridTable(
    headers: List<String>,
    rows: List<List<AnnotatedString>>,
    colCount: Int,
    weights: List<Float>,
    accentColor: Color?,
) {
    val scheme = MaterialTheme.colorScheme
    val headerBg = accentColor?.copy(alpha = 0.12f) ?: scheme.surfaceContainerHigh
    val headerStyle = tableHeaderStyle()
    val cellStyle = tableCellStyle()
    val colGap = if (colCount >= 4) 6.dp else 8.dp
    val dividerColor = scheme.outlineVariant.copy(alpha = 0.6f)

    Column(Modifier.fillMaxWidth()) {
        if (headers.any { it.isNotBlank() }) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(headerBg)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(colGap),
                verticalAlignment = Alignment.Bottom,
            ) {
                for (c in 0 until colCount) {
                    Text(
                        text = headers.getOrNull(c).orEmpty(),
                        style = headerStyle,
                        color = scheme.onSurface,
                        modifier = Modifier.weight(weights[c]),
                    )
                }
            }
        }
        rows.forEachIndexed { index, row ->
            HorizontalDivider(color = dividerColor)
            val rowBg = if (index % 2 == 1) scheme.surfaceContainerLow else scheme.surface
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(rowBg)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(colGap),
                verticalAlignment = Alignment.Top,
            ) {
                for (c in 0 until colCount) {
                    Text(
                        text = row.getOrNull(c) ?: EMPTY_ANNOTATED,
                        style = cellStyle,
                        color = scheme.onSurface,
                        modifier = Modifier.weight(weights[c]),
                    )
                }
            }
        }
    }
}

@Composable
private fun StackedCardsTable(
    headers: List<String>,
    rows: List<List<AnnotatedString>>,
    colCount: Int,
    accentColor: Color?,
) {
    val scheme = MaterialTheme.colorScheme
    val dividerColor = scheme.outlineVariant.copy(alpha = 0.6f)
    val labelStyle =
        MaterialTheme.typography.labelSmall.copy(
            fontWeight = FontWeight.Medium,
            lineHeight = 15.sp,
            hyphens = Hyphens.Auto,
        )
    val titleStyle =
        MaterialTheme.typography.bodyMedium.copy(
            fontWeight = FontWeight.SemiBold,
            lineHeight = 20.sp,
        )
    val valueStyle =
        MaterialTheme.typography.bodySmall.copy(
            fontSize = 13.5.sp,
            lineHeight = 19.sp,
            fontFeatureSettings = "tnum",
        )
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current

    val labelWidthDp =
        remember(headers, labelStyle, density) {
            val maxPx =
                (1 until colCount)
                    .mapNotNull { headers.getOrNull(it)?.takeIf(String::isNotBlank) }
                    .maxOfOrNull { textMeasurer.measure(it, style = labelStyle).size.width }
                    ?: 0
            with(density) { (maxPx.toDp() + 4.dp).coerceIn(56.dp, 92.dp) }
        }
    val headerAccent = accentColor?.copy(alpha = 0.08f)

    Column(Modifier.fillMaxWidth()) {
        if (headerAccent != null) {
            HorizontalDivider(color = dividerColor)
        }
        rows.forEachIndexed { index, row ->
            if (index > 0) {
                HorizontalDivider(color = dividerColor)
            }
            val rowBg = if (index % 2 == 1) scheme.surfaceContainerLow else scheme.surface
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(rowBg)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val primary = row.getOrNull(0) ?: EMPTY_ANNOTATED
                if (primary.isNotEmpty()) {
                    Text(
                        text = primary,
                        style = titleStyle,
                        color = scheme.onSurface,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                for (c in 1 until colCount) {
                    val value = row.getOrNull(c) ?: EMPTY_ANNOTATED
                    if (value.isEmpty()) continue
                    val label = headers.getOrNull(c).orEmpty()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        if (label.isNotBlank()) {
                            Text(
                                text = label,
                                style = labelStyle,
                                color = scheme.onSurfaceVariant,
                                modifier = Modifier.width(labelWidthDp).padding(top = 2.dp),
                            )
                        }
                        Text(
                            text = value,
                            style = valueStyle,
                            color = scheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScrollableMatrixTable(
    headers: List<String>,
    rows: List<List<AnnotatedString>>,
    colCount: Int,
    accentColor: Color?,
) {
    val scheme = MaterialTheme.colorScheme
    val headerBg = accentColor?.copy(alpha = 0.12f) ?: scheme.surfaceContainerHigh
    val headerStyle = tableHeaderStyle()
    val cellStyle = tableCellStyle()
    val dividerColor = scheme.outlineVariant.copy(alpha = 0.6f)
    val stickyDividerColor = scheme.outlineVariant
    val scrollState = rememberScrollState()
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current

    val cellPadH = 10.dp
    val cellPadV = 9.dp
    val headerPadV = 10.dp

    val metrics =
        remember(headers, rows, colCount, headerStyle, cellStyle, density) {
            val hPadPx = with(density) { (cellPadH * 2).roundToPx() }
            val vCellPadPx = with(density) { (cellPadV * 2).roundToPx() }
            val vHeaderPadPx = with(density) { (headerPadV * 2).roundToPx() }

            val colWidthsPx =
                IntArray(colCount) { c ->
                    val minDp = if (c == 0) 76.dp else 64.dp
                    val maxDp = if (c == 0) 132.dp else 160.dp
                    val minPx = with(density) { minDp.roundToPx() }
                    val maxPx = with(density) { maxDp.roundToPx() }
                    var widest = 0
                    headers.getOrNull(c)?.takeIf(String::isNotBlank)?.let {
                        val w = textMeasurer.measure(it, style = headerStyle).size.width + hPadPx
                        if (w > widest) widest = w
                    }
                    rows.forEach { row ->
                        row.getOrNull(c)?.takeIf(AnnotatedString::isNotEmpty)?.let {
                            val w = textMeasurer.measure(it, style = cellStyle).size.width + hPadPx
                            if (w > widest) widest = w
                        }
                    }
                    widest.coerceIn(minPx, maxPx)
                }

            val headerHeightPx =
                (0 until colCount).maxOfOrNull { c ->
                    val contentMaxW = (colWidthsPx[c] - hPadPx).coerceAtLeast(1)
                    val h =
                        headers.getOrNull(c)?.let {
                            textMeasurer
                                .measure(
                                    text = it,
                                    style = headerStyle,
                                    constraints = Constraints(maxWidth = contentMaxW),
                                ).size.height
                        } ?: 0
                    h + vHeaderPadPx
                } ?: vHeaderPadPx

            val rowHeightsPx =
                rows.map { row ->
                    (0 until colCount).maxOfOrNull { c ->
                        val contentMaxW = (colWidthsPx[c] - hPadPx).coerceAtLeast(1)
                        val h =
                            row.getOrNull(c)?.let {
                                textMeasurer
                                    .measure(
                                        text = it,
                                        style = cellStyle,
                                        constraints = Constraints(maxWidth = contentMaxW),
                                    ).size.height
                            } ?: 0
                        h + vCellPadPx
                    } ?: vCellPadPx
                }

            with(density) {
                MatrixMetrics(
                    colWidths = colWidthsPx.map { ceil(it.toFloat()).toInt().toDp() },
                    headerHeight = ceil(headerHeightPx.toFloat()).toInt().toDp(),
                    rowHeights = rowHeightsPx.map { ceil(it.toFloat()).toInt().toDp() },
                )
            }
        }

    val fadeColor = scheme.surface
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth()) {
            // Sticky first column
            Column(Modifier.width(metrics.colWidths[0])) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(metrics.headerHeight)
                            .background(headerBg)
                            .padding(horizontal = cellPadH, vertical = headerPadV),
                    contentAlignment = Alignment.BottomStart,
                ) {
                    Text(
                        text = headers.getOrNull(0).orEmpty(),
                        style = headerStyle,
                        color = scheme.onSurface,
                    )
                }
                rows.forEachIndexed { r, row ->
                    HorizontalDivider(color = dividerColor)
                    val rowBg = if (r % 2 == 1) scheme.surfaceContainerLow else scheme.surface
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(metrics.rowHeights[r])
                                .background(rowBg)
                                .padding(horizontal = cellPadH, vertical = cellPadV),
                        contentAlignment = Alignment.TopStart,
                    ) {
                        Text(
                            text = row.getOrNull(0) ?: EMPTY_ANNOTATED,
                            style = cellStyle,
                            fontWeight = FontWeight.Medium,
                            color = scheme.onSurface,
                        )
                    }
                }
            }

            // Vertical sticky separator (deepens slightly once scrolled)
            val separatorColor = if (scrollState.canScrollBackward) stickyDividerColor else dividerColor
            Box(
                Modifier
                    .width(1.dp)
                    .height(
                        metrics.headerHeight +
                            metrics.rowHeights.fold(0.dp) { acc, h -> acc + h } +
                            (rows.size).dp,
                    ).background(separatorColor),
            )

            // Horizontally scrollable remaining columns
            Box(
                modifier =
                    Modifier
                        .weight(1f)
                        .drawWithContent {
                            drawContent()
                            if (scrollState.canScrollForward) {
                                val fadeWidth = 24.dp.toPx()
                                drawRect(
                                    brush =
                                        Brush.horizontalGradient(
                                            colors = listOf(Color.Transparent, fadeColor),
                                            startX = size.width - fadeWidth,
                                            endX = size.width,
                                        ),
                                    topLeft = Offset(size.width - fadeWidth, 0f),
                                    size = Size(fadeWidth, size.height),
                                )
                            }
                        },
            ) {
                Column(Modifier.horizontalScroll(scrollState)) {
                    Row(Modifier.background(headerBg)) {
                        for (c in 1 until colCount) {
                            Box(
                                modifier =
                                    Modifier
                                        .width(metrics.colWidths[c])
                                        .height(metrics.headerHeight)
                                        .padding(horizontal = cellPadH, vertical = headerPadV),
                                contentAlignment = Alignment.BottomStart,
                            ) {
                                Text(
                                    text = headers.getOrNull(c).orEmpty(),
                                    style = headerStyle,
                                    color = scheme.onSurface,
                                )
                            }
                        }
                    }
                    rows.forEachIndexed { r, row ->
                        HorizontalDivider(color = dividerColor)
                        val rowBg = if (r % 2 == 1) scheme.surfaceContainerLow else scheme.surface
                        Row(Modifier.background(rowBg)) {
                            for (c in 1 until colCount) {
                                Box(
                                    modifier =
                                        Modifier
                                            .width(metrics.colWidths[c])
                                            .height(metrics.rowHeights[r])
                                            .padding(horizontal = cellPadH, vertical = cellPadV),
                                    contentAlignment = Alignment.TopStart,
                                ) {
                                    Text(
                                        text = row.getOrNull(c) ?: EMPTY_ANNOTATED,
                                        style = cellStyle,
                                        color = scheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (scrollState.maxValue > 0) {
            HorizontalDivider(color = dividerColor)
            val hintRes =
                when {
                    scrollState.canScrollBackward && scrollState.canScrollForward -> R.string.table_scroll_hint_both
                    scrollState.canScrollForward -> R.string.table_scroll_hint_right
                    else -> R.string.table_scroll_hint_left
                }
            Text(
                text = stringResource(hintRes),
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(scheme.surfaceContainerLow)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
}

private data class MatrixMetrics(
    val colWidths: List<Dp>,
    val headerHeight: Dp,
    val rowHeights: List<Dp>,
)

private val EMPTY_ANNOTATED = AnnotatedString("")

@Preview(name = "Stacked Q&A Light", widthDp = 360, showBackground = true)
@Composable
private fun StackedTableLightPreview() {
    KalbukasTheme(ThemeMode.LIGHT) {
        Box(Modifier.padding(16.dp)) {
            KalbukasTable(
                headers = listOf("Вопрос", "Падеж", "Ответ"),
                rows =
                    listOf(
                        listOf(
                            "Kuo važiuojate į darbą?",
                            "Įnagininkas (Тв.)",
                            "autobusu / troleibusu / automobiliu / dviračiu",
                        ),
                        listOf("Ką darote po darbo?", "po + Kilmininkas", "Po darbo grįžtu namo ir ilsiuosi."),
                        listOf("Kada darbo dienomis keliatės?", "Galininkas (Вин.)", "Keliuosi septintą valandą."),
                    ),
                accentColor = KalbukasTheme.colors.case(GrammaticalCase.INSTRUMENTAL),
                topBanner = { CaseTagPill(GrammaticalCase.INSTRUMENTAL, "Įnagininkas") },
            )
        }
    }
}

@Preview(name = "Fit 3-col Numeric Dark", widthDp = 360, showBackground = true, backgroundColor = 0xFF0A0B0D)
@Composable
private fun NumericFitTableDarkPreview() {
    KalbukasTheme(ThemeMode.DARK) {
        Box(Modifier.padding(16.dp)) {
            KalbukasTable(
                headers = listOf("Число", "Сколько? (Vard.)", "Kainuoja… (Gal.)"),
                rows =
                    listOf(
                        listOf("1", "vienas euras", "vieną eurą"),
                        listOf("2", "du eurai", "du eurus"),
                        listOf("10", "dešimt eurų", "dešimt eurų"),
                        listOf("100", "šimtas eurų", "šimtą eurų"),
                    ),
            )
        }
    }
}

@Preview(name = "Fit 3-col Case Light", widthDp = 360, showBackground = true)
@Composable
private fun FitCaseTableLightPreview() {
    KalbukasTheme(ThemeMode.LIGHT) {
        Box(Modifier.padding(16.dp)) {
            KalbukasTable(
                headers = listOf("Кто?", "Naudininkas (Дат.)", "Пример"),
                rows =
                    listOf(
                        listOf("aš", "man", "Man trisdešimt metų."),
                        listOf("brolis", "broliui", "Mano broliui dvidešimt metų."),
                        listOf("duktė / dukra", "dukteriai / dukrai", "Dukrai penkeri metai."),
                    ),
                accentColor = KalbukasTheme.colors.case(GrammaticalCase.DATIVE),
                topBanner = { CaseTagPill(GrammaticalCase.DATIVE, "Naudininkas") },
            )
        }
    }
}

@Preview(name = "Scrollable Matrix Light", widthDp = 360, showBackground = true)
@Composable
private fun ScrollableMatrixLightPreview() {
    KalbukasTheme(ThemeMode.LIGHT) {
        Box(Modifier.padding(16.dp)) {
            KalbukasTable(
                headers = listOf("Vardininkas", "Kilmininkas", "Naudininkas", "Galininkas", "Įnagininkas"),
                rows =
                    listOf(
                        listOf("vanduo (вода)", "vandens", "vandeniui", "vandenį", "vandeniu"),
                        listOf("sesuo (сестра)", "sesers", "seseriai", "seserį", "seserimi"),
                        listOf("šuo (собака)", "šuns", "šuniui", "šunį", "šunimi"),
                        listOf("kambarys", "kambario", "kambariui", "kambarį", "kambariu"),
                    ),
                accentColor = KalbukasTheme.colors.case(GrammaticalCase.GENITIVE),
                topBanner = { CaseTagPill(GrammaticalCase.GENITIVE, "Kilmininkas") },
            )
        }
    }
}
