package app.kalbukas.ui.streak

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kalbukas.R
import app.kalbukas.domain.engine.random.SplitMix64
import app.kalbukas.domain.model.StreakCelebration
import app.kalbukas.domain.model.StreakWeekDay
import app.kalbukas.domain.model.ThemeMode
import app.kalbukas.domain.model.WeekDayStatus
import app.kalbukas.ui.components.KalbukasCard
import app.kalbukas.ui.components.rememberKalbukasHaptics
import app.kalbukas.ui.theme.KalbukasButtonDefaults
import app.kalbukas.ui.theme.KalbukasMotion
import app.kalbukas.ui.theme.KalbukasTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Full-screen motivating celebration shown once per local day when the user completes their first training.
 * Styled in Kalbukas's warm Modern design language using theme tokens only.
 */
@Composable
fun StreakCelebrationOverlay(
    celebration: StreakCelebration,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onContinue)
    val haptics = rememberKalbukasHaptics()
    val scheme = MaterialTheme.colorScheme
    val baltic = KalbukasTheme.colors
    val weekdayLabels = stringArrayResource(R.array.weekday_short_labels)

    val flameScale = remember { Animatable(0.45f) }
    val countAnim = remember { Animatable(maxOf(0, celebration.streakDays - 1).toFloat()) }
    val contentReveal = remember { Animatable(0f) }
    val todayPop = remember { Animatable(0.3f) }
    val sparks = remember { Animatable(0f) }

    val pulseTransition = rememberInfiniteTransition(label = "streak-halo")
    val haloScale by pulseTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(tween(1400), RepeatMode.Reverse),
        label = "streak-halo-scale",
    )

    LaunchedEffect(celebration.streakDays) {
        haptics.confirm()
        launch { flameScale.animateTo(1f, KalbukasMotion.snappySpring()) }
        launch { sparks.animateTo(1f, tween(950, easing = LinearEasing)) }
        launch {
            delay(120)
            countAnim.animateTo(
                celebration.streakDays.toFloat(),
                tween(KalbukasMotion.MEDIUM_MS + 140, easing = KalbukasMotion.EmphasizedDecel),
            )
        }
        launch {
            delay(140)
            contentReveal.animateTo(1f, tween(KalbukasMotion.LONG_MS, easing = KalbukasMotion.EmphasizedDecel))
        }
        launch {
            delay(260)
            todayPop.animateTo(1f, KalbukasMotion.snappySpring())
        }
    }

    val subtitle =
        when {
            celebration.streakDays <= 1 -> {
                stringResource(R.string.streak_splash_day_one)
            }

            celebration.hoursLeftToday > 0 -> {
                pluralStringResource(
                    R.plurals.streak_splash_hours_left,
                    celebration.hoursLeftToday,
                    celebration.hoursLeftToday,
                )
            }

            else -> {
                stringResource(R.string.streak_splash_last_hour)
            }
        }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = scheme.background,
    ) {
        Box(Modifier.fillMaxSize()) {
            StreakSparksBurst(progress = sparks.value, modifier = Modifier.fillMaxSize())
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .systemBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.weight(1f))

                // Hero flame emblem with soft yellow aura
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(132.dp),
                ) {
                    Box(
                        modifier =
                            Modifier
                                .size(124.dp)
                                .scale(haloScale)
                                .clip(CircleShape)
                                .background(baltic.pillYellowBg.copy(alpha = 0.28f)),
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier =
                            Modifier
                                .size(92.dp)
                                .scale(flameScale.value)
                                .clip(CircleShape)
                                .background(baltic.streak),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_flame),
                            contentDescription = null,
                            tint = baltic.pillOrangeFg,
                            modifier = Modifier.size(50.dp),
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                Text(
                    text = countAnim.value.roundToInt().toString(),
                    style =
                        MaterialTheme.typography.displayLarge.copy(
                            fontSize = 64.sp,
                            lineHeight = 68.sp,
                            fontWeight = FontWeight.ExtraBold,
                        ),
                    color = baltic.streak,
                    modifier = Modifier.scale(flameScale.value),
                )
                Text(
                    text = pluralStringResource(R.plurals.streak_splash_days_label, celebration.streakDays),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = scheme.onBackground,
                    modifier = Modifier.semantics { heading() },
                )

                if (celebration.isNewRecord) {
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        shape = CircleShape,
                        color = baltic.pillYellowBg,
                        contentColor = baltic.pillYellowFg,
                        border = BorderStroke(1.dp, baltic.pillYellowFg.copy(alpha = 0.14f)),
                        modifier = Modifier.alpha(contentReveal.value),
                    ) {
                        Text(
                            text = stringResource(R.string.streak_splash_new_record),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        )
                    }
                }

                Spacer(Modifier.height(28.dp))

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .alpha(contentReveal.value)
                            .graphicsLayer { translationY = (1f - contentReveal.value) * 28f },
                ) {
                    KalbukasCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 18.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            celebration.weekDays.forEach { day ->
                                val label = weekdayLabels.getOrElse(day.dayOfWeek - 1) { "" }
                                val isToday = day.status == WeekDayStatus.TODAY_DONE
                                Column(
                                    modifier = Modifier.weight(1f),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isToday) baltic.streak else scheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                    WeekDayBadge(
                                        status = day.status,
                                        popScale = if (isToday) todayPop.value else 1f,
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyLarge,
                        color = scheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                }

                Spacer(Modifier.weight(1.2f))

                Button(
                    onClick = {
                        haptics.tap()
                        onContinue()
                    },
                    shape = CircleShape,
                    colors = KalbukasButtonDefaults.inkPillColors(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                ) {
                    Text(
                        text = stringResource(R.string.streak_splash_continue),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun WeekDayBadge(
    status: WeekDayStatus,
    popScale: Float,
) {
    val scheme = MaterialTheme.colorScheme
    val baltic = KalbukasTheme.colors
    val bg =
        when (status) {
            WeekDayStatus.DONE, WeekDayStatus.TODAY_DONE -> baltic.streak
            WeekDayStatus.FROZEN -> scheme.tertiary
            WeekDayStatus.MISSED -> scheme.surfaceContainerHighest
            WeekDayStatus.UPCOMING -> scheme.surfaceContainerLow
        }
    val ringMod =
        when (status) {
            WeekDayStatus.TODAY_DONE -> {
                Modifier.border(2.5.dp, baltic.pillYellowBg, CircleShape)
            }

            WeekDayStatus.UPCOMING -> {
                Modifier.border(1.dp, scheme.outlineVariant.copy(alpha = 0.5f), CircleShape)
            }

            else -> {
                Modifier
            }
        }
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            Modifier
                .size(36.dp)
                .scale(popScale)
                .clip(CircleShape)
                .background(bg)
                .then(ringMod),
    ) {
        if (status == WeekDayStatus.DONE || status == WeekDayStatus.TODAY_DONE || status == WeekDayStatus.FROZEN) {
            Icon(
                painter = painterResource(R.drawable.ic_check),
                contentDescription = null,
                tint = if (status == WeekDayStatus.FROZEN) scheme.onTertiary else baltic.pillOrangeFg,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun StreakSparksBurst(
    progress: Float,
    modifier: Modifier = Modifier,
) {
    if (progress <= 0f || progress >= 1f) return
    val baltic = KalbukasTheme.colors
    val colors = listOf(baltic.pillYellowBg, baltic.streak, MaterialTheme.colorScheme.primary, baltic.success)
    val sparks =
        remember {
            val rng = SplitMix64(1337L)
            List(18) { i ->
                val angle = (i / 18f) * (2f * Math.PI.toFloat()) + (rng.nextDouble().toFloat() - 0.5f) * 0.3f
                val dist = 0.18f + rng.nextDouble().toFloat() * 0.24f
                Triple(angle, dist, 4f + rng.nextDouble().toFloat() * 5f)
            }
        }
    val alpha = (1f - progress).coerceIn(0f, 1f)
    Canvas(modifier) {
        val origin = Offset(size.width / 2f, size.height * 0.32f)
        val scale = size.minDimension
        sparks.forEachIndexed { idx, (angle, dist, radius) ->
            val r = dist * scale * progress
            val x = origin.x + cos(angle) * r
            val y = origin.y + sin(angle) * r
            drawCircle(
                color = colors[idx % colors.size].copy(alpha = alpha),
                radius = radius.dp.toPx() * (1f - progress * 0.35f),
                center = Offset(x, y),
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun StreakCelebrationLightPreview() {
    KalbukasTheme(ThemeMode.LIGHT) {
        StreakCelebrationOverlay(
            celebration =
                StreakCelebration(
                    streakDays = 14,
                    longestStreak = 14,
                    hoursLeftToday = 9,
                    isNewRecord = true,
                    weekDays =
                        listOf(
                            StreakWeekDay("2026-12-14", 1, WeekDayStatus.DONE),
                            StreakWeekDay("2026-12-15", 2, WeekDayStatus.DONE),
                            StreakWeekDay("2026-12-16", 3, WeekDayStatus.FROZEN),
                            StreakWeekDay("2026-12-17", 4, WeekDayStatus.DONE),
                            StreakWeekDay("2026-12-18", 5, WeekDayStatus.TODAY_DONE),
                            StreakWeekDay("2026-12-19", 6, WeekDayStatus.UPCOMING),
                            StreakWeekDay("2026-12-20", 7, WeekDayStatus.UPCOMING),
                        ),
                ),
            onContinue = {},
        )
    }
}
