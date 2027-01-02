package app.kalbukas.ui.learn

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import app.kalbukas.R
import app.kalbukas.domain.model.PathUnit
import app.kalbukas.ui.components.LevelChip
import app.kalbukas.ui.components.STAGE_COMPACT_BAR_HEIGHT
import app.kalbukas.ui.theme.KalbukasMotion
import app.kalbukas.ui.theme.KalbukasTextStyles
import app.kalbukas.ui.theme.KalbukasTheme
import app.kalbukas.ui.theme.bannerWaveAccents
import kotlin.math.roundToInt

internal data class VisibleItemSnapshot(
    val index: Int,
    val offset: Int,
    val size: Int,
)

internal data class StickyUnitPlacement(
    val unitIndex: Int,
    val collapseFraction: Float,
    val translationYPx: Float,
)

internal fun resolveStickyUnitHeader(
    unitHeaderIndices: IntArray,
    firstVisibleItemIndex: Int,
    visibleItems: List<VisibleItemSnapshot>,
    compactHeightForUnit: (unitIndex: Int) -> Int,
    anchorTopPx: Int = 0,
    maxCollapseRangePx: Int = Int.MAX_VALUE,
): StickyUnitPlacement? {
    if (unitHeaderIndices.isEmpty()) return null
    val k =
        unitHeaderIndices.indexOfLast { headerIdx ->
            headerIdx < firstVisibleItemIndex ||
                visibleItems.firstOrNull { it.index == headerIdx }?.let { it.offset <= anchorTopPx } == true
        }
    if (k < 0) return null

    val compactHeightPx = compactHeightForUnit(k)
    if (compactHeightPx <= 0) return null

    val currentHeader = visibleItems.firstOrNull { it.index == unitHeaderIndices[k] }
    val collapseFraction =
        if (currentHeader == null) {
            1f
        } else {
            val scrolledPastAnchorPx = (anchorTopPx - currentHeader.offset).coerceAtLeast(0)
            val rawRangePx = (currentHeader.size - compactHeightPx + anchorTopPx).coerceAtLeast(1)
            val collapseRangePx = minOf(rawRangePx, maxCollapseRangePx.coerceAtLeast(1))
            (scrolledPastAnchorPx.toFloat() / collapseRangePx.toFloat()).coerceIn(0f, 1f)
        }

    val nextHeader =
        if (k + 1 < unitHeaderIndices.size) {
            visibleItems.firstOrNull { it.index == unitHeaderIndices[k + 1] }
        } else {
            null
        }
    val dockOffset = anchorTopPx * (1f - collapseFraction)
    val pushOffset =
        if (nextHeader != null && nextHeader.offset < compactHeightPx) {
            (nextHeader.offset - compactHeightPx).toFloat()
        } else {
            0f
        }
    val translationY = dockOffset + minOf(0f, pushOffset)

    return StickyUnitPlacement(
        unitIndex = k,
        collapseFraction = collapseFraction,
        translationYPx = translationY,
    )
}

/**
 * Single unified module header that physically compacts 1:1 with scroll (`collapseFraction` 0f -> 1f).
 * Every child is measured strictly once at t-invariant text constraints so no text reflow occurs during scroll.
 */
@Composable
internal fun MorphingUnitHeader(
    pathUnit: PathUnit,
    collapseFraction: Float,
    isTopStage: Boolean,
    onOpenCheatSheet: () -> Unit,
    modifier: Modifier = Modifier,
    compactMistakesCount: Int = 0,
    onOpenMistakes: () -> Unit = {},
    actionsEnabled: Boolean = true,
    onCompactHeightMeasured: (Int) -> Unit = {},
) {
    val unit = pathUnit.unit
    val total = pathUnit.lessons.size
    val t = collapseFraction.coerceIn(0f, 1f)
    val dock = if (isTopStage) 1f else t
    val targetProgress = if (total == 0) 0f else pathUnit.completedCount.toFloat() / total
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(KalbukasMotion.MEDIUM_MS, easing = KalbukasMotion.Emphasized),
        label = "unit-progress-${unit.id}",
    )
    val tokens = KalbukasTheme.colors
    val dark = unit.order % 2 == 0
    val containerColor = if (dark) tokens.darkCardBg else tokens.unitBanner
    val contentColor = if (dark) tokens.darkCardFg else tokens.onUnitBanner
    val border = if (dark && dock < 0.99f) BorderStroke(1.dp, tokens.darkCardBorder) else null
    val progressDesc = pluralStringResource(R.plurals.learn_unit_progress, total, pathUnit.completedCount, total)
    val fullProgressText = stringResource(R.string.learn_unit_progress_short, pathUnit.completedCount, total)
    val shortProgressText = "${pathUnit.completedCount}/$total"
    val suffixProgressText = fullProgressText.removePrefix(shortProgressText)
    val cheatSheetLabel = stringResource(R.string.learn_cheat_sheet)

    val secondaryAlpha = (1f - t / 0.52f).coerceIn(0f, 1f)
    val suffixAlpha = (1f - t * 2.2f).coerceIn(0f, 1f)
    val showMistakeChip = compactMistakesCount > 0
    val mistakeAlpha by animateFloatAsState(
        targetValue = if (showMistakeChip) 1f else 0f,
        animationSpec = tween(KalbukasMotion.SHORT_MS),
        label = "compact-mistake-alpha",
    )
    val btnCompact = t > 0.65f || showMistakeChip
    val btnMorph by animateFloatAsState(
        targetValue = if (btnCompact) 1f else t,
        animationSpec = tween(KalbukasMotion.SHORT_MS),
        label = "cheat-btn-morph",
    )
    val countScale = lerpFloat(1f, 0.84f, t)
    val outerHorizontalPad = lerp(16.dp, 0.dp, dock)
    val outerTopPad = lerp(UNIT_HEADER_VERTICAL_PAD, 0.dp, dock)
    val outerBottomPad = lerp(UNIT_HEADER_VERTICAL_PAD, 0.dp, dock)
    val topCorner = lerp(24.dp, 0.dp, dock)
    val bottomCorner = lerp(if (isTopStage) 28.dp else 24.dp, 18.dp, t)
    val waveAlpha = 1f - 0.82f * t
    val density = LocalDensity.current
    val statusBarTopPx =
        with(density) {
            WindowInsets.statusBars
                .asPaddingValues()
                .calculateTopPadding()
                .roundToPx()
        }
    val pendingCompactH = remember { IntArray(1) { -1 } }

    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(
                    start = outerHorizontalPad,
                    end = outerHorizontalPad,
                    top = outerTopPad,
                    bottom = outerBottomPad,
                ).onPlaced {
                    val h = pendingCompactH[0]
                    if (h > 0) onCompactHeightMeasured(h)
                },
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape =
                RoundedCornerShape(
                    topStart = topCorner,
                    topEnd = topCorner,
                    bottomStart = bottomCorner,
                    bottomEnd = bottomCorner,
                ),
            color = containerColor,
            contentColor = contentColor,
            border = border,
            shadowElevation = 0.dp,
        ) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .bannerWaveAccents(
                            color1 = contentColor.copy(alpha = 0.06f * waveAlpha),
                            color2 = tokens.bannerAccent.copy(alpha = 0.14f * waveAlpha),
                            color3 = tokens.cvPurple.copy(alpha = 0.12f * waveAlpha),
                        ),
            ) {
                Layout(
                    modifier = Modifier.fillMaxWidth(),
                    content = {
                        LevelChip(
                            level = unit.level,
                            modifier = Modifier.layoutId(ID_CHIP),
                        )
                        Text(
                            text =
                                if (unit.standalone) {
                                    stringResource(R.string.learn_unit_exam_badge)
                                } else {
                                    stringResource(R.string.learn_unit_number, unit.order)
                                },
                            style = MaterialTheme.typography.labelLarge,
                            color = contentColor.copy(alpha = 0.9f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.layoutId(ID_UNIT_NUM),
                        )
                        Text(
                            text = unit.titleRu,
                            style = KalbukasTextStyles.unitCardTitle,
                            color = contentColor,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.layoutId(ID_TITLE_RU).semantics { heading() },
                        )
                        Text(
                            text = unit.titleRu,
                            style = KalbukasTextStyles.compactStageTitle,
                            color = contentColor,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.layoutId(ID_TITLE_RU_COMPACT).clearAndSetSemantics {},
                        )
                        Text(
                            text = unit.title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontStyle = FontStyle.Italic,
                            color = contentColor.copy(alpha = 0.84f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.layoutId(ID_TITLE_LT),
                        )
                        Canvas(
                            modifier =
                                Modifier
                                    .layoutId(ID_PROGRESS_BAR)
                                    .semantics { contentDescription = progressDesc },
                        ) {
                            val radius = CornerRadius(size.height / 2f, size.height / 2f)
                            drawRoundRect(
                                color = contentColor.copy(alpha = 0.22f),
                                cornerRadius = radius,
                            )
                            val fillWidth = (size.width * animatedProgress.coerceIn(0f, 1f))
                            if (fillWidth > 0f) {
                                drawRoundRect(
                                    color = tokens.bannerAccent,
                                    size = Size(fillWidth, size.height),
                                    cornerRadius = radius,
                                )
                            }
                        }
                        Text(
                            text = shortProgressText,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = tokens.bannerAccent,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.layoutId(ID_COUNT_SHORT),
                        )
                        Text(
                            text = suffixProgressText,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = tokens.bannerAccent,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.layoutId(ID_COUNT_SUFFIX),
                        )
                        Surface(
                            onClick = onOpenMistakes,
                            enabled = actionsEnabled && showMistakeChip,
                            shape = CircleShape,
                            color = tokens.pillOrangeBg,
                            contentColor = tokens.pillOrangeFg,
                            modifier =
                                Modifier
                                    .layoutId(ID_MISTAKE_CHIP)
                                    .semantics {
                                        if (compactMistakesCount > 0) {
                                            contentDescription = "$compactMistakesCount"
                                        }
                                    },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    painterResource(R.drawable.ic_mistakes),
                                    contentDescription = null,
                                    tint = tokens.pillOrangeFg,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "$compactMistakesCount",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = tokens.pillOrangeFg,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                        Surface(
                            onClick = onOpenCheatSheet,
                            enabled = actionsEnabled,
                            shape = CircleShape,
                            color = contentColor.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, contentColor.copy(alpha = 0.30f)),
                            modifier =
                                Modifier
                                    .layoutId(ID_CHEAT_BTN)
                                    .semantics { contentDescription = cheatSheetLabel },
                        ) {}
                        Icon(
                            painterResource(R.drawable.ic_notes),
                            contentDescription = null,
                            tint = contentColor,
                            modifier = Modifier.layoutId(ID_CHEAT_ICON).size(18.dp),
                        )
                        Text(
                            text = cheatSheetLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = contentColor,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.layoutId(ID_CHEAT_LABEL),
                        )
                    },
                ) { measurables, constraints ->
                    val cardW = constraints.maxWidth
                    val padH = 16.dp.roundToPx()
                    val padTop0 = 12.dp.roundToPx()
                    val padBottom0 = 16.dp.roundToPx()
                    val topInset = lerpInt(0, statusBarTopPx, dock)
                    val fullInnerW = (cardW - padH * 2).coerceAtLeast(1)

                    val byId = measurables.associateBy { it.layoutId }
                    val relaxed = Constraints()

                    val chip = byId.getValue(ID_CHIP).measure(relaxed)
                    val mistakeChip = byId.getValue(ID_MISTAKE_CHIP).measure(relaxed)
                    val cheatIcon = byId.getValue(ID_CHEAT_ICON).measure(relaxed)
                    val cheatLabel = byId.getValue(ID_CHEAT_LABEL).measure(relaxed)
                    val countShort = byId.getValue(ID_COUNT_SHORT).measure(relaxed)
                    val countSuffix = byId.getValue(ID_COUNT_SUFFIX).measure(relaxed)

                    val gap6 = 6.dp.roundToPx()
                    val gap8 = 8.dp.roundToPx()
                    val gap10 = 10.dp.roundToPx()
                    val btnPadH0 = 12.dp.roundToPx()
                    val btnH0 = 36.dp.roundToPx()
                    val btnSize1 = 38.dp.roundToPx()
                    val btnW0 = cheatIcon.width + gap6 + cheatLabel.width + btnPadH0 * 2
                    val btnW = lerpInt(btnW0, btnSize1, btnMorph)
                    val btnH = lerpInt(btnH0, btnSize1, btnMorph)

                    val unitNum =
                        byId.getValue(ID_UNIT_NUM).measure(
                            Constraints(
                                maxWidth = (fullInnerW - chip.width - btnW0 - gap8 * 2).coerceAtLeast(0),
                            ),
                        )
                    val titleRu = byId.getValue(ID_TITLE_RU).measure(Constraints(maxWidth = fullInnerW))
                    val titleLt = byId.getValue(ID_TITLE_LT).measure(Constraints(maxWidth = fullInnerW))

                    val barH0 = 8.dp.roundToPx()
                    val barH1 = 3.5.dp.roundToPx()
                    val countRowH0 = maxOf(barH0, countShort.height, countSuffix.height)

                    // Expanded geometry (t = 0):
                    // Row 1: [A1] Модуль N  |  [Шпаргалка]
                    // Row 2: Title + Subtitle (tightly paired)
                    // Row 3: Progress bar + 2/4 уроков
                    val row1H0 = maxOf(chip.height, unitNum.height, btnH0)
                    val row1Y0 = topInset + padTop0
                    val titleY0 = row1Y0 + row1H0 + 10.dp.roundToPx()
                    val titleLtY0 = titleY0 + titleRu.height + 3.dp.roundToPx()
                    val row3Y0 = titleLtY0 + titleLt.height + 12.dp.roundToPx()
                    val expandedCardH = row3Y0 + countRowH0 + padBottom0

                    val barW0 = (fullInnerW - countShort.width - countSuffix.width - gap10).coerceAtLeast(40)
                    val btnX0 = cardW - padH - btnW0
                    val btnY0 = row1Y0 + (row1H0 - btnH0) / 2

                    // Compact geometry (t = 1)
                    val compactInnerH = STAGE_COMPACT_BAR_HEIGHT.roundToPx()
                    val usableCompactH = compactInnerH - (barH1 / 2)
                    val compactCardH = topInset + compactInnerH
                    val btnX1 = cardW - padH - btnSize1
                    val mistakeReserve = if (showMistakeChip) mistakeChip.width + gap6 else 0
                    val chipX1 = padH
                    val chipY1 = topInset + (usableCompactH - chip.height) / 2
                    val centerX1 = chipX1 + chip.width + gap8
                    val rightLimit1 = btnX1 - mistakeReserve - gap8
                    val centerW1 = (rightLimit1 - centerX1).coerceAtLeast(60)
                    val titleRuCompact = byId.getValue(ID_TITLE_RU_COMPACT).measure(Constraints(maxWidth = centerW1))
                    val fixedCompactScale =
                        KalbukasTextStyles.COMPACT_STAGE_TITLE_SP / KalbukasTextStyles.UNIT_CARD_TITLE_SP
                    val isSingleLineExpanded =
                        titleRu.height <= (titleRuCompact.height / fixedCompactScale * 1.25f).roundToInt()
                    val fitsCompactWithoutEllipsis =
                        (titleRu.width * fixedCompactScale) <= centerW1 + 1f
                    val canPureScale = isSingleLineExpanded && fitsCompactWithoutEllipsis
                    val btnY1 = topInset + (usableCompactH - btnSize1) / 2

                    pendingCompactH[0] = statusBarTopPx + compactInnerH

                    val barW = lerpInt(barW0, cardW, t)
                    val barH = lerpInt(barH0, barH1, t)
                    val cardH = lerpInt(expandedCardH, compactCardH, t)

                    val progressBar = byId.getValue(ID_PROGRESS_BAR).measure(Constraints.fixed(barW, barH))
                    val cheatBtn = byId.getValue(ID_CHEAT_BTN).measure(Constraints.fixed(btnW, btnH))

                    layout(cardW, cardH) {
                        val chipX = lerpInt(padH, chipX1, t)
                        val chipY = lerpInt(row1Y0 + (row1H0 - chip.height) / 2, chipY1, t)
                        chip.placeRelative(chipX, chipY)

                        unitNum.placeRelativeWithLayer(
                            x = chipX + chip.width + gap8,
                            y = lerpInt(row1Y0 + (row1H0 - unitNum.height) / 2, chipY1, t),
                        ) {
                            alpha = secondaryAlpha
                        }

                        if (canPureScale) {
                            val titleY1 =
                                topInset + ((usableCompactH - titleRu.height * fixedCompactScale) / 2f).roundToInt()
                            val curScale = lerpFloat(1f, fixedCompactScale, t)
                            titleRu.placeRelativeWithLayer(
                                x = lerpInt(padH, centerX1, t),
                                y = lerpInt(titleY0, titleY1, t),
                            ) {
                                transformOrigin = TransformOrigin(0f, 0f)
                                scaleX = curScale
                                scaleY = curScale
                            }
                        } else {
                            val titleY1 = topInset + (usableCompactH - titleRuCompact.height) / 2
                            val curX = lerpInt(padH, centerX1, t)
                            val curY = lerpInt(titleY0, titleY1, t)
                            val expAlpha = (1f - ((t - 0.16f) / 0.34f)).coerceIn(0f, 1f)
                            val compAlpha = ((t - 0.32f) / 0.42f).coerceIn(0f, 1f)
                            if (expAlpha > 0.005f) {
                                val expScale = lerpFloat(1f, fixedCompactScale, t)
                                titleRu.placeRelativeWithLayer(x = curX, y = curY) {
                                    transformOrigin = TransformOrigin(0f, 0f)
                                    scaleX = expScale
                                    scaleY = expScale
                                    alpha = expAlpha
                                }
                            }
                            if (compAlpha > 0.005f) {
                                val compScale = lerpFloat(1f / fixedCompactScale, 1f, t)
                                titleRuCompact.placeRelativeWithLayer(x = curX, y = curY) {
                                    transformOrigin = TransformOrigin(0f, 0f)
                                    scaleX = compScale
                                    scaleY = compScale
                                    alpha = compAlpha
                                }
                            }
                        }

                        titleLt.placeRelativeWithLayer(
                            x = padH,
                            y = titleLtY0,
                        ) {
                            alpha = secondaryAlpha
                            translationY = -6.dp.toPx() * t
                        }

                        progressBar.placeRelative(
                            x = lerpInt(padH, 0, t),
                            y = lerpInt(row3Y0 + (countRowH0 - barH0) / 2, cardH - barH1, t),
                        )

                        val countShortX0 = padH + barW0 + gap10
                        val countShortY0 = row3Y0 + (countRowH0 - countShort.height) / 2
                        countShort.placeRelativeWithLayer(x = countShortX0, y = countShortY0) {
                            alpha = secondaryAlpha
                            transformOrigin = TransformOrigin(0f, 0.5f)
                            scaleX = countScale
                            scaleY = countScale
                        }
                        countSuffix.placeRelativeWithLayer(
                            x = countShortX0 + countShort.width,
                            y = row3Y0 + (countRowH0 - countSuffix.height) / 2,
                        ) {
                            alpha = suffixAlpha
                        }

                        val actualBtnX = lerpInt(btnX0, btnX1, btnMorph)
                        val actualBtnY = lerpInt(btnY0, btnY1, t)
                        cheatBtn.placeRelative(x = actualBtnX, y = actualBtnY)
                        val iconOffsetX = lerpInt(btnPadH0, (btnSize1 - cheatIcon.width) / 2, btnMorph)
                        cheatIcon.placeRelative(
                            x = actualBtnX + iconOffsetX,
                            y = actualBtnY + (btnH - cheatIcon.height) / 2,
                        )
                        cheatLabel.placeRelativeWithLayer(
                            x = actualBtnX + btnPadH0 + cheatIcon.width + gap6,
                            y = actualBtnY + (btnH - cheatLabel.height) / 2,
                        ) {
                            alpha = (1f - btnMorph * 2.1f).coerceIn(0f, 1f)
                        }

                        if (mistakeAlpha > 0.01f) {
                            mistakeChip.placeRelativeWithLayer(
                                x = actualBtnX - gap6 - mistakeChip.width,
                                y = topInset + (usableCompactH - mistakeChip.height) / 2,
                            ) {
                                alpha = mistakeAlpha
                                val mScale = lerpFloat(0.88f, 1f, mistakeAlpha)
                                scaleX = mScale
                                scaleY = mScale
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun lerpInt(
    start: Int,
    stop: Int,
    fraction: Float,
): Int = (start + (stop - start) * fraction).roundToInt()

private fun lerpFloat(
    start: Float,
    stop: Float,
    fraction: Float,
): Float = start + (stop - start) * fraction

private const val ID_CHIP = "chip"
private const val ID_UNIT_NUM = "unitNum"
private const val ID_TITLE_RU = "titleRu"
private const val ID_TITLE_RU_COMPACT = "titleRuCompact"
private const val ID_TITLE_LT = "titleLt"
private const val ID_PROGRESS_BAR = "progressBar"
private const val ID_COUNT_SHORT = "countShort"
private const val ID_COUNT_SUFFIX = "countSuffix"
private const val ID_MISTAKE_CHIP = "mistakeChip"
private const val ID_CHEAT_BTN = "cheatBtn"
private const val ID_CHEAT_ICON = "cheatIcon"
private const val ID_CHEAT_LABEL = "cheatLabel"

private val UNIT_HEADER_VERTICAL_PAD = 14.dp
internal val STICKY_DEFAULT_HEIGHT = STAGE_COMPACT_BAR_HEIGHT
