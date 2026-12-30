package app.kalbukas.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.core.view.WindowCompat
import app.kalbukas.ui.theme.KalbukasMotion
import app.kalbukas.ui.theme.KalbukasTextStyles
import app.kalbukas.ui.theme.KalbukasTheme
import app.kalbukas.ui.theme.bannerWaveAccents
import kotlin.math.roundToInt

/** Surface tone for edge-to-edge Stage headers. */
sealed interface StageTone {
    data object Cobalt : StageTone

    data object Obsidian : StageTone

    data class Custom(val containerColor: Color) : StageTone
}

val STAGE_COLLAPSE_RANGE: Dp = 112.dp
val STAGE_COMPACT_BAR_HEIGHT: Dp = 60.dp

private const val ID_NAV = "nav"
private const val ID_TOP_EXPANDED = "topExpanded"
private const val ID_TOP_PERSISTENT = "topPersistent"
private const val ID_TOP_COMPACT = "topCompact"
private const val ID_TITLE = "title"
private const val ID_TITLE_COMPACT = "titleCompact"
private const val ID_SUBTITLE = "subtitle"
private const val ID_TITLE_TRAILING = "titleTrailing"
private const val ID_BODY = "body"

/** Switches Android status bar icons to light over dark/colored Stage headers and restores theme default on dispose. */
@Composable
fun StatusBarAppearanceEffect(lightIcons: Boolean) {
    val view = LocalView.current
    val isDarkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
    DisposableEffect(view, lightIcons, isDarkTheme) {
        val activity = if (view.isInEditMode) null else view.context.findActivity()
        val controller = activity?.let { WindowCompat.getInsetsController(it.window, view) }
        if (controller != null) {
            controller.isAppearanceLightStatusBars = !lightIcons
        }
        onDispose {
            if (controller != null) {
                controller.isAppearanceLightStatusBars = !isDarkTheme
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

@Composable
fun rememberStageCollapseFraction(
    listState: LazyListState,
    collapseRange: Dp = STAGE_COLLAPSE_RANGE,
): State<Float> {
    val density = LocalDensity.current
    val rangePx = remember(density, collapseRange) { with(density) { collapseRange.toPx().coerceAtLeast(1f) } }
    return remember(listState, rangePx) {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) {
                1f
            } else {
                (listState.firstVisibleItemScrollOffset / rangePx).coerceIn(0f, 1f)
            }
        }
    }
}

@Composable
fun rememberStageCollapseFraction(
    scrollState: ScrollState,
    collapseRange: Dp = STAGE_COLLAPSE_RANGE,
): State<Float> {
    val density = LocalDensity.current
    val rangePx = remember(density, collapseRange) { with(density) { collapseRange.toPx().coerceAtLeast(1f) } }
    return remember(scrollState, rangePx) {
        derivedStateOf {
            (scrollState.value / rangePx).coerceIn(0f, 1f)
        }
    }
}

/** 48dp touch-target circular button placed on top of a colored Stage header. */
@Composable
fun StageIconButton(
    @DrawableRes iconRes: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    darkFill: Boolean = false,
    activeFill: Boolean = false,
) {
    val tokens = KalbukasTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = KalbukasMotion.snappySpring(),
        label = "stage-icon-scale",
    )
    val bg =
        when {
            activeFill -> Color.White
            darkFill -> tokens.bannerActionBg
            else -> Color.White.copy(alpha = 0.15f)
        }
    val fg =
        when {
            activeFill -> tokens.unitBanner
            darkFill -> tokens.bannerActionFg
            else -> Color.White
        }
    val border =
        if (!activeFill && !darkFill) {
            BorderStroke(1.dp, Color.White.copy(alpha = 0.28f))
        } else {
            null
        }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(48.dp),
    ) {
        Surface(
            onClick = onClick,
            interactionSource = interactionSource,
            shape = CircleShape,
            color = bg,
            contentColor = fg,
            border = border,
            modifier =
                Modifier
                    .size(38.dp)
                    .scale(scale)
                    .semantics {
                        this.contentDescription = contentDescription
                        role = Role.Button
                    },
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
    }
}

/** Compact pill badge or clickable action button living inside a Stage header's trailing slot. */
@Composable
fun StageCompactPill(
    text: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    @DrawableRes iconRes: Int? = null,
    amber: Boolean = false,
    darkFill: Boolean = false,
) {
    val tokens = KalbukasTheme.colors
    val bg =
        when {
            amber -> tokens.pillYellowBg
            darkFill -> tokens.bannerActionBg
            else -> Color.White.copy(alpha = 0.16f)
        }
    val fg =
        when {
            amber -> tokens.pillYellowFg
            darkFill -> tokens.bannerActionFg
            else -> Color.White
        }
    val border =
        if (!amber && !darkFill) {
            BorderStroke(1.dp, Color.White.copy(alpha = 0.28f))
        } else {
            null
        }
    val pillContent: @Composable () -> Unit = {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (iconRes != null) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(5.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = fg,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    if (onClick != null) {
        val interactionSource = remember { MutableInteractionSource() }
        val pressed by interactionSource.collectIsPressedAsState()
        val scale by animateFloatAsState(
            targetValue = if (pressed) 0.95f else 1f,
            animationSpec = KalbukasMotion.snappySpring(),
            label = "stage-pill-scale",
        )
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier.height(48.dp),
        ) {
            Surface(
                onClick = onClick,
                interactionSource = interactionSource,
                shape = CircleShape,
                color = bg,
                contentColor = fg,
                border = border,
                modifier = Modifier.scale(scale),
                content = pillContent,
            )
        }
    } else {
        Surface(
            modifier = modifier,
            shape = CircleShape,
            color = bg,
            contentColor = fg,
            border = border,
            content = pillContent,
        )
    }
}

/**
 * Edge-to-edge full-bleed Stage header with single-pass 1:1 scroll-driven compaction.
 * Renders the exact same title node throughout expansion and collapse so no text jumps or duplicates occur.
 */
@Composable
fun KalbukasStageHeader(
    title: String,
    collapseFraction: Float,
    modifier: Modifier = Modifier,
    tone: StageTone = StageTone.Cobalt,
    compactOnly: Boolean = false,
    subtitle: String? = null,
    progressRail: Float? = null,
    onExpandedHeightMeasured: (Dp) -> Unit = {},
    navigationIcon: (@Composable () -> Unit)? = null,
    topTrailingExpanded: (@Composable () -> Unit)? = null,
    topTrailingPersistent: (@Composable () -> Unit)? = null,
    topTrailingCompact: (@Composable () -> Unit)? = null,
    titleTrailing: (@Composable () -> Unit)? = null,
    expandedBody: (@Composable () -> Unit)? = null,
) {
    StatusBarAppearanceEffect(lightIcons = true)

    val tokens = KalbukasTheme.colors
    val containerColor =
        when (tone) {
            StageTone.Cobalt -> tokens.unitBanner
            StageTone.Obsidian -> tokens.obsidianStage
            is StageTone.Custom -> tone.containerColor
        }
    val t = if (compactOnly) 1f else collapseFraction.coerceIn(0f, 1f)
    val bottomCorner = lerp(28.dp, 18.dp, t)
    val waveAlpha = 1f - 0.82f * t
    val fadeOutAlpha = (1f - t / 0.52f).coerceIn(0f, 1f)
    val compactInAlpha = ((t - 0.48f) / 0.52f).coerceIn(0f, 1f)
    val density = LocalDensity.current
    val statusBarTopPx =
        with(density) {
            WindowInsets.statusBars
                .asPaddingValues()
                .calculateTopPadding()
                .roundToPx()
        }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(bottomStart = bottomCorner, bottomEnd = bottomCorner),
        color = containerColor,
        contentColor = Color.White,
        shadowElevation = 0.dp,
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .bannerWaveAccents(
                        color1 = Color.White.copy(alpha = 0.07f * waveAlpha),
                        color2 = tokens.bannerAccent.copy(alpha = 0.14f * waveAlpha),
                        color3 = tokens.cvPurple.copy(alpha = 0.12f * waveAlpha),
                    ),
        ) {
            Layout(
                modifier = Modifier.fillMaxWidth().statusBarsPadding(),
                content = {
                    if (navigationIcon != null) {
                        Box(Modifier.layoutId(ID_NAV)) { navigationIcon() }
                    }
                    if (topTrailingExpanded != null && !compactOnly) {
                        Box(Modifier.layoutId(ID_TOP_EXPANDED)) { topTrailingExpanded() }
                    }
                    if (topTrailingPersistent != null) {
                        Box(Modifier.layoutId(ID_TOP_PERSISTENT)) { topTrailingPersistent() }
                    }
                    if (topTrailingCompact != null) {
                        Box(Modifier.layoutId(ID_TOP_COMPACT)) { topTrailingCompact() }
                    }
                    Text(
                        text = title,
                        style =
                            if (compactOnly) {
                                KalbukasTextStyles.compactStageTitle
                            } else {
                                MaterialTheme.typography.headlineMedium
                            },
                        color = Color.White,
                        maxLines = if (compactOnly) 1 else 2,
                        softWrap = !compactOnly,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.layoutId(ID_TITLE).semantics { heading() },
                    )
                    if (!compactOnly) {
                        Text(
                            text = title,
                            style = KalbukasTextStyles.compactStageTitle,
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.layoutId(ID_TITLE_COMPACT).clearAndSetSemantics {},
                        )
                    }
                    if (!subtitle.isNullOrBlank() && !compactOnly) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.85f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.layoutId(ID_SUBTITLE),
                        )
                    }
                    if (titleTrailing != null && !compactOnly) {
                        Box(Modifier.layoutId(ID_TITLE_TRAILING)) { titleTrailing() }
                    }
                    if (expandedBody != null && !compactOnly) {
                        Box(Modifier.layoutId(ID_BODY)) { expandedBody() }
                    }
                },
            ) { measurables, constraints ->
                val w = constraints.maxWidth
                val padH = 16.dp.roundToPx()
                val navPadStart = 6.dp.roundToPx()
                val topPad0 = 4.dp.roundToPx()
                val bottomPad0 = 16.dp.roundToPx()
                val gap8 = 8.dp.roundToPx()
                val gap10 = 10.dp.roundToPx()
                val gap12 = 12.dp.roundToPx()
                val innerW = (w - padH * 2).coerceAtLeast(1)

                val byId = measurables.associateBy { it.layoutId }
                val relaxed = Constraints()

                val nav = byId[ID_NAV]?.measure(relaxed)
                val topExp = byId[ID_TOP_EXPANDED]?.measure(relaxed)
                val topPers = byId[ID_TOP_PERSISTENT]?.measure(relaxed)
                val topComp = byId[ID_TOP_COMPACT]?.measure(relaxed)
                val trailing = byId[ID_TITLE_TRAILING]?.measure(relaxed)
                val body = byId[ID_BODY]?.measure(Constraints(maxWidth = innerW))

                val hasNav = nav != null
                val compactInnerH = STAGE_COMPACT_BAR_HEIGHT.roundToPx()
                val compactRightPad = 10.dp.roundToPx()
                val compactRightW = topPers?.width ?: topComp?.width ?: 0
                val navX = navPadStart
                val navEndX = if (nav != null) navX + nav.width + 2.dp.roundToPx() else padH
                val compactTitleX = navEndX
                val rightEndEdge = w - if (topPers != null || topComp != null) compactRightPad else padH
                val compactTitleAvailW =
                    (rightEndEdge - compactRightW - (if (compactRightW > 0) gap8 else 0) - compactTitleX)
                        .coerceAtLeast(60)

                val topTrailingW0 = topPers?.width ?: topExp?.width ?: 0
                val titleMaxW0 =
                    if (compactOnly) {
                        compactTitleAvailW
                    } else if (hasNav) {
                        (innerW - (trailing?.width?.plus(gap12) ?: 0)).coerceAtLeast(60)
                    } else {
                        (innerW - topTrailingW0 - if (topTrailingW0 > 0) gap10 else 0).coerceAtLeast(60)
                    }
                val titlePlaceable = byId.getValue(ID_TITLE).measure(Constraints(maxWidth = titleMaxW0))
                val compactTitlePlaceable =
                    if (compactOnly) {
                        null
                    } else {
                        byId.getValue(ID_TITLE_COMPACT).measure(Constraints(maxWidth = compactTitleAvailW))
                    }
                val subtitlePlaceable = byId[ID_SUBTITLE]?.measure(Constraints(maxWidth = titleMaxW0))

                // Expanded height (t = 0)
                val expandedInnerH: Int
                val titleX0 = padH
                val titleY0: Int
                val subY0: Int
                val topRowH0: Int
                val bodyY0: Int
                val navY0: Int
                val topRightH0 = topPers?.height ?: topExp?.height ?: 0
                if (hasNav) {
                    val navH = nav.height
                    topRowH0 = maxOf(navH, topRightH0)
                    navY0 = topPad0 + (topRowH0 - navH) / 2
                    val titleRowTop = topPad0 + topRowH0 + 2.dp.roundToPx()
                    val titleBlockH =
                        titlePlaceable.height +
                            (subtitlePlaceable?.let { 3.dp.roundToPx() + it.height } ?: 0)
                    val titleRowH = maxOf(titleBlockH, trailing?.height ?: 0)
                    titleY0 = titleRowTop + (titleRowH - titleBlockH) / 2
                    subY0 = titleY0 + titlePlaceable.height + 3.dp.roundToPx()
                    bodyY0 = titleRowTop + titleRowH + gap12
                    expandedInnerH =
                        if (body != null) {
                            bodyY0 + body.height + bottomPad0
                        } else {
                            titleRowTop + titleRowH + bottomPad0
                        }
                } else {
                    val titleBlockH =
                        titlePlaceable.height +
                            (subtitlePlaceable?.let { 3.dp.roundToPx() + it.height } ?: 0)
                    topRowH0 = maxOf(titleBlockH, topRightH0)
                    navY0 = 0
                    val rootTopPad0 = 12.dp.roundToPx()
                    titleY0 = rootTopPad0 + (topRowH0 - titleBlockH) / 2
                    subY0 = titleY0 + titlePlaceable.height + 3.dp.roundToPx()
                    bodyY0 = rootTopPad0 + topRowH0 + gap12
                    expandedInnerH =
                        if (body != null) {
                            bodyY0 + body.height + bottomPad0
                        } else {
                            rootTopPad0 + topRowH0 + bottomPad0
                        }
                }

                // Compact height (t = 1)
                val fixedCompactScale =
                    KalbukasTextStyles.COMPACT_STAGE_TITLE_SP / KalbukasTextStyles.EXPANDED_STAGE_TITLE_SP
                val isSingleLineExpanded =
                    compactTitlePlaceable != null &&
                        titlePlaceable.height <= (compactTitlePlaceable.height / fixedCompactScale * 1.25f).roundToInt()
                val fitsCompactWithoutEllipsis =
                    (titlePlaceable.width * fixedCompactScale) <= compactTitleAvailW + 1f
                val canPureScale = !compactOnly && isSingleLineExpanded && fitsCompactWithoutEllipsis
                val navY1 = (compactInnerH - (nav?.height ?: 0)) / 2

                val totalExpandedDp = with(density) { (statusBarTopPx + expandedInnerH).toDp() }
                onExpandedHeightMeasured(totalExpandedDp)

                val layoutH = lerpInt(expandedInnerH, compactInnerH, t)

                layout(w, layoutH) {
                    if (nav != null) {
                        nav.placeRelative(x = navX, y = lerpInt(navY0, navY1, t))
                    }
                    if (topExp != null) {
                        val yExp = topPad0 + (topRowH0 - topExp.height) / 2
                        topExp.placeRelativeWithLayer(
                            x = w - padH - topExp.width,
                            y = yExp,
                        ) {
                            alpha = fadeOutAlpha
                            translationY = -8.dp.toPx() * t
                        }
                    }
                    if (topPers != null) {
                        val persY0 =
                            if (hasNav) {
                                topPad0 + (topRowH0 - topPers.height) / 2
                            } else {
                                12.dp.roundToPx() + (topRowH0 - topPers.height) / 2
                            }
                        val persY1 = (compactInnerH - topPers.height) / 2
                        val persX0 = w - padH - topPers.width
                        val persX1 = w - compactRightPad - topPers.width
                        topPers.placeRelative(
                            x = lerpInt(persX0, persX1, t),
                            y = lerpInt(persY0, persY1, t),
                        )
                    }
                    if (topComp != null) {
                        val compY = (compactInnerH - topComp.height) / 2
                        val compScale = lerpFloat(0.9f, 1f, compactInAlpha)
                        topComp.placeRelativeWithLayer(
                            x = w - compactRightPad - topComp.width,
                            y = compY,
                        ) {
                            alpha = compactInAlpha
                            scaleX = compScale
                            scaleY = compScale
                        }
                    }
                    if (compactOnly) {
                        titlePlaceable.placeRelative(
                            x = compactTitleX,
                            y = (compactInnerH - titlePlaceable.height) / 2,
                        )
                    } else if (canPureScale) {
                        val titleY1 = ((compactInnerH - titlePlaceable.height * fixedCompactScale) / 2f).roundToInt()
                        val curScale = lerpFloat(1f, fixedCompactScale, t)
                        titlePlaceable.placeRelativeWithLayer(
                            x = lerpInt(titleX0, compactTitleX, t),
                            y = lerpInt(titleY0, titleY1, t),
                        ) {
                            transformOrigin = TransformOrigin(0f, 0f)
                            scaleX = curScale
                            scaleY = curScale
                        }
                    } else if (compactTitlePlaceable != null) {
                        val titleY1 = (compactInnerH - compactTitlePlaceable.height) / 2
                        val curX = lerpInt(titleX0, compactTitleX, t)
                        val curY = lerpInt(titleY0, titleY1, t)
                        val expAlpha = (1f - ((t - 0.18f) / 0.36f)).coerceIn(0f, 1f)
                        val compAlpha = ((t - 0.34f) / 0.42f).coerceIn(0f, 1f)
                        if (expAlpha > 0.005f) {
                            val expScale = lerpFloat(1f, fixedCompactScale, t)
                            titlePlaceable.placeRelativeWithLayer(x = curX, y = curY) {
                                transformOrigin = TransformOrigin(0f, 0f)
                                scaleX = expScale
                                scaleY = expScale
                                alpha = expAlpha
                            }
                        }
                        if (compAlpha > 0.005f) {
                            val compScale = lerpFloat(1f / fixedCompactScale, 1f, t)
                            compactTitlePlaceable.placeRelativeWithLayer(x = curX, y = curY) {
                                transformOrigin = TransformOrigin(0f, 0f)
                                scaleX = compScale
                                scaleY = compScale
                                alpha = compAlpha
                            }
                        }
                    }
                    if (subtitlePlaceable != null) {
                        subtitlePlaceable.placeRelativeWithLayer(x = padH, y = subY0) {
                            alpha = fadeOutAlpha
                            translationY = -8.dp.toPx() * t
                        }
                    }
                    if (trailing != null) {
                        val trailingY0 =
                            topPad0 + topRowH0 + 2.dp.roundToPx() +
                                (
                                    maxOf(
                                        titlePlaceable.height +
                                            (subtitlePlaceable?.let { 3.dp.roundToPx() + it.height } ?: 0),
                                        trailing.height,
                                    ) - trailing.height
                                ) / 2
                        trailing.placeRelativeWithLayer(
                            x = w - padH - trailing.width,
                            y = trailingY0,
                        ) {
                            alpha = fadeOutAlpha
                            scaleX = lerpFloat(1f, 0.85f, t)
                            scaleY = lerpFloat(1f, 0.85f, t)
                        }
                    }
                    if (body != null) {
                        body.placeRelativeWithLayer(x = padH, y = bodyY0) {
                            alpha = fadeOutAlpha
                            translationY = -10.dp.toPx() * t
                        }
                    }
                }
            }
            if (progressRail != null) {
                val railFraction = progressRail.coerceIn(0f, 1f)
                Box(
                    modifier =
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(3.5.dp)
                            .background(Color.White.copy(alpha = 0.16f * compactInAlpha)),
                ) {
                    if (railFraction > 0f) {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxWidth(railFraction)
                                    .height(3.5.dp)
                                    .background(tokens.bannerAccent.copy(alpha = compactInAlpha)),
                        )
                    }
                }
            }
        }
    }
}

private fun lerpInt(
    start: Int,
    end: Int,
    fraction: Float,
): Int = (start + (end - start) * fraction).roundToInt()

private fun lerpFloat(
    start: Float,
    end: Float,
    fraction: Float,
): Float = start + (end - start) * fraction
