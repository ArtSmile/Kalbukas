package app.kalbukas.ui.profile

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.kalbukas.R
import app.kalbukas.domain.model.ActivityDay
import app.kalbukas.domain.model.StreakState
import app.kalbukas.domain.model.buildMonthCalendarWeeks
import app.kalbukas.domain.model.computeStreakChallenge
import app.kalbukas.ui.components.KalbukasCard
import app.kalbukas.ui.components.TintedPill
import app.kalbukas.ui.theme.KalbukasMotion
import app.kalbukas.ui.theme.KalbukasTheme
import java.time.LocalDate

@Composable
internal fun StreakCalendarCard(
    days: List<ActivityDay>,
    todayDate: String,
    streak: StreakState,
    freezes: Int,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val baltic = KalbukasTheme.colors
    val today = runCatching { LocalDate.parse(todayDate) }.getOrNull() ?: LocalDate.now()
    val weeks = buildMonthCalendarWeeks(today, days)
    val weekdayLabels = stringArrayResource(R.array.weekday_short_labels)
    val monthNames = stringArrayResource(R.array.month_names_nominative)
    val monthTitle = "${monthNames.getOrElse(today.monthValue - 1) { "" }} ${today.year}"

    KalbukasCard(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        stringResource(R.string.profile_calendar_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        monthTitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                StreakDaysBadge(streakDays = streak.current)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                weekdayLabels.forEach { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                weeks.forEach { week ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        week.forEach { cell ->
                            if (cell == null) {
                                Spacer(Modifier.weight(1f).aspectRatio(1.18f))
                            } else {
                                val bg =
                                    when {
                                        cell.xp >= 40 -> baltic.streak
                                        cell.xp > 0 -> baltic.streak.copy(alpha = 0.65f)
                                        cell.frozen -> scheme.tertiary
                                        cell.isFuture -> scheme.surfaceContainerLow
                                        else -> scheme.surfaceContainerHighest
                                    }
                                val fg =
                                    when {
                                        cell.xp > 0 -> baltic.pillOrangeFg
                                        cell.frozen -> scheme.onTertiary
                                        cell.isFuture -> scheme.onSurfaceVariant.copy(alpha = 0.45f)
                                        else -> scheme.onSurfaceVariant
                                    }
                                val borderMod =
                                    when {
                                        cell.isToday -> {
                                            Modifier.border(2.dp, scheme.onBackground, RoundedCornerShape(8.dp))
                                        }

                                        cell.isFuture -> {
                                            Modifier.border(
                                                1.dp,
                                                scheme.outlineVariant.copy(alpha = 0.45f),
                                                RoundedCornerShape(8.dp),
                                            )
                                        }

                                        else -> {
                                            Modifier
                                        }
                                    }
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier =
                                        Modifier
                                            .weight(1f)
                                            .aspectRatio(1.18f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(bg)
                                            .then(borderMod),
                                ) {
                                    Text(
                                        text = cell.dayOfMonth.toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight =
                                            if (cell.isToday ||
                                                cell.xp > 0
                                            ) {
                                                FontWeight.Bold
                                            } else {
                                                FontWeight.Medium
                                            },
                                        color = fg,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.profile_calendar_footer_meta, streak.longest, freezes),
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(Modifier.size(9.dp).background(baltic.streak, RoundedCornerShape(2.dp)))
                    Box(Modifier.size(9.dp).background(scheme.tertiary, RoundedCornerShape(2.dp)))
                    Text(
                        stringResource(R.string.profile_calendar_legend),
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
internal fun StreakChallengeCard(
    streakDays: Int,
    modifier: Modifier = Modifier,
) {
    val baltic = KalbukasTheme.colors
    Surface(
        shape = MaterialTheme.shapes.large,
        color = baltic.streakCardBg,
        contentColor = baltic.onStreakCard,
        border = BorderStroke(1.dp, baltic.onStreakCard.copy(alpha = 0.16f)),
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        Box(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            Spacer(
                modifier =
                    Modifier
                        .matchParentSize()
                        .drawWithCache {
                            val w = size.width
                            val h = size.height
                            val topWave =
                                Path().apply {
                                    moveTo(w * (190f / 340f), 0f)
                                    cubicTo(
                                        w * (240f / 340f),
                                        h * (68f / 160f),
                                        w * (292f / 340f),
                                        h * (30f / 160f),
                                        w,
                                        h * (74f / 160f),
                                    )
                                    lineTo(w, 0f)
                                    close()
                                }
                            val bottomWave =
                                Path().apply {
                                    moveTo(0f, h * (124f / 160f))
                                    cubicTo(
                                        w * (115f / 340f),
                                        h * (92f / 160f),
                                        w * (225f / 340f),
                                        h * (165f / 160f),
                                        w,
                                        h * (120f / 160f),
                                    )
                                    lineTo(w, h)
                                    lineTo(0f, h)
                                    close()
                                }
                            val topColor = baltic.pillYellowBg.copy(alpha = 0.28f)
                            val bottomColor = baltic.darkCardBg.copy(alpha = 0.14f)
                            onDrawBehind {
                                drawPath(topWave, color = topColor)
                                drawPath(bottomWave, color = bottomColor)
                            }
                        },
            )
            Box(Modifier.padding(16.dp)) {
                StreakChallengeBlock(streakDays = streakDays)
            }
        }
    }
}

@Composable
private fun StreakChallengeBlock(streakDays: Int) {
    val baltic = KalbukasTheme.colors
    val challenge = computeStreakChallenge(streakDays)
    val seg1 by animateFloatAsState(
        targetValue = challenge.firstSegmentProgress,
        animationSpec = KalbukasMotion.gentleSpring(),
        label = "streak-challenge-seg1",
    )
    val seg2 by animateFloatAsState(
        targetValue = challenge.secondSegmentProgress,
        animationSpec = KalbukasMotion.gentleSpring(),
        label = "streak-challenge-seg2",
    )
    val progressText =
        if (challenge.allCompleted) {
            stringResource(R.string.profile_streak_challenge_done, challenge.currentDays)
        } else {
            stringResource(
                R.string.profile_streak_challenge_progress,
                challenge.currentDays,
                challenge.activeTarget,
            )
        }
    val left = (challenge.activeTarget - challenge.currentDays).coerceAtLeast(0)
    val subtitleText =
        when {
            challenge.currentDays == 0 -> {
                stringResource(R.string.profile_streak_challenge_start)
            }

            challenge.allCompleted -> {
                stringResource(R.string.profile_streak_challenge_all_done)
            }

            challenge.currentDays == challenge.firstMilestone -> {
                stringResource(
                    R.string.profile_streak_challenge_reached,
                    challenge.firstMilestone,
                    challenge.secondMilestone,
                )
            }

            else -> {
                pluralStringResource(R.plurals.profile_streak_challenge_left, left, left, challenge.activeTarget)
            }
        }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f).padding(end = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                TintedPill(
                    text = stringResource(R.string.profile_streak_challenge_title),
                    containerColor = baltic.darkCardBg,
                    contentColor = baltic.darkCardFg,
                    borderColor = Color.Transparent,
                    uppercase = true,
                )
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = challenge.currentDays.toString(),
                        style =
                            MaterialTheme.typography.displaySmall.copy(
                                fontFeatureSettings = "lnum, tnum",
                            ),
                        color = baltic.onStreakCard,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.alignByBaseline(),
                    )
                    Text(
                        text = pluralStringResource(R.plurals.streak_splash_days_label, challenge.currentDays),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = baltic.onStreakCard.copy(alpha = 0.92f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.alignByBaseline(),
                    )
                }
            }
            TintedPill(
                text = progressText,
                containerColor = baltic.darkCardFg,
                contentColor = baltic.darkCardBg,
                borderColor = Color.Transparent,
                uppercase = false,
            )
        }
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ChallengeSegmentBar(progress = seg1, modifier = Modifier.weight(1f))
            MilestoneCalendarBadge(
                days = challenge.firstMilestone,
                reached = challenge.currentDays >= challenge.firstMilestone,
                active = challenge.activeTarget == challenge.firstMilestone,
            )
            ChallengeSegmentBar(progress = seg2, modifier = Modifier.weight(1f))
            MilestoneCalendarBadge(
                days = challenge.secondMilestone,
                reached = challenge.currentDays >= challenge.secondMilestone,
                active = challenge.activeTarget == challenge.secondMilestone,
            )
        }
        Text(
            text = subtitleText,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = baltic.onStreakCard.copy(alpha = 0.92f),
        )
    }
}

@Composable
private fun ChallengeSegmentBar(
    progress: Float,
    modifier: Modifier = Modifier,
) {
    val baltic = KalbukasTheme.colors
    Box(
        modifier =
            modifier
                .height(14.dp)
                .clip(CircleShape)
                .background(baltic.darkCardBg.copy(alpha = 0.22f)),
    ) {
        if (progress > 0f) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth(progress.coerceIn(0f, 1f))
                        .height(14.dp)
                        .clip(CircleShape)
                        .background(baltic.pillYellowBg),
            )
        }
    }
}

@Composable
private fun MilestoneCalendarBadge(
    days: Int,
    reached: Boolean,
    active: Boolean,
) {
    val baltic = KalbukasTheme.colors
    val containerColor =
        when {
            reached -> baltic.pillYellowBg
            active -> baltic.darkCardFg
            else -> baltic.onStreakCard.copy(alpha = 0.18f)
        }
    val borderColor =
        when {
            reached -> baltic.darkCardBg
            active -> baltic.darkCardFg
            else -> baltic.onStreakCard.copy(alpha = 0.45f)
        }
    val stripColor =
        if (reached || active) baltic.darkCardBg else baltic.darkCardBg.copy(alpha = 0.28f)
    val textColor =
        if (reached || active) baltic.darkCardBg else baltic.onStreakCard
    val shape = RoundedCornerShape(12.dp)

    Surface(
        shape = shape,
        color = containerColor,
        border = BorderStroke(if (reached || active) 2.dp else 1.5.dp, borderColor),
        modifier = Modifier.size(38.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .background(stripColor),
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                Text(
                    text = days.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = textColor,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun StreakDaysBadge(streakDays: Int) {
    val scheme = MaterialTheme.colorScheme
    val baltic = KalbukasTheme.colors
    val active = streakDays >= 2
    val container = if (active) baltic.pillYellowBg else scheme.surfaceContainerHighest
    val content = if (active) baltic.pillYellowFg else scheme.onSurfaceVariant
    val border = if (active) BorderStroke(1.dp, baltic.pillYellowFg.copy(alpha = 0.14f)) else null
    Surface(
        shape = CircleShape,
        color = container,
        contentColor = content,
        border = border,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (active) {
                Icon(
                    painterResource(R.drawable.ic_flame),
                    contentDescription = null,
                    tint = baltic.pillYellowFg,
                    modifier = Modifier.size(15.dp),
                )
            }
            Text(
                text = pluralStringResource(R.plurals.profile_streak_badge, streakDays, streakDays),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}
