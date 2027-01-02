package app.kalbukas.ui.learn

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.kalbukas.R
import app.kalbukas.domain.model.LessonStatus
import app.kalbukas.domain.model.PathLesson
import app.kalbukas.domain.model.PathUnit
import app.kalbukas.ui.components.BannerActionButton
import app.kalbukas.ui.components.KalbukasCard
import app.kalbukas.ui.components.TintedPill
import app.kalbukas.ui.theme.KalbukasMotion
import app.kalbukas.ui.theme.KalbukasTextStyles
import app.kalbukas.ui.theme.KalbukasTheme
import app.kalbukas.ui.theme.bannerWaveAccents

internal data class LearnHeroModel(
    val targetUnit: PathUnit,
    val targetLesson: PathLesson,
    val completedRegular: Int,
    val totalRegular: Int,
    val hasAnyCompleted: Boolean,
)

internal fun resolveLearnHeroModel(units: List<PathUnit>): LearnHeroModel? {
    if (units.isEmpty()) return null
    val regularUnits = units.filter { !it.unit.standalone }.ifEmpty { units }
    val completedRegular = regularUnits.sumOf { it.completedCount }
    val totalRegular = regularUnits.sumOf { it.lessons.size }
    val hasAnyCompleted = units.any { it.completedCount > 0 }

    val targetPair =
        regularUnits
            .asSequence()
            .flatMap { u -> u.lessons.asSequence().map { u to it } }
            .firstOrNull { (_, l) -> l.status == LessonStatus.AVAILABLE && !l.isFutureJump }
            ?: regularUnits
                .asSequence()
                .flatMap { u -> u.lessons.asSequence().map { u to it } }
                .firstOrNull { (_, l) -> l.status != LessonStatus.COMPLETED }
            ?: units
                .asSequence()
                .flatMap { u -> u.lessons.asSequence().map { u to it } }
                .firstOrNull { (_, l) -> l.status != LessonStatus.COMPLETED }
            ?: regularUnits
                .asSequence()
                .flatMap { u -> u.lessons.asSequence().map { u to it } }
                .lastOrNull()
            ?: return null

    return LearnHeroModel(
        targetUnit = targetPair.first,
        targetLesson = targetPair.second,
        completedRegular = completedRegular,
        totalRegular = totalRegular,
        hasAnyCompleted = hasAnyCompleted,
    )
}

@Composable
internal fun LearnHeroStage(
    model: LearnHeroModel,
    todayXp: Int,
    dailyGoalXp: Int,
    streakDays: Int,
    onLaunch: () -> Unit,
) {
    val tokens = KalbukasTheme.colors
    val contentColor = tokens.onStreakCard
    val goalReached = model.hasAnyCompleted && dailyGoalXp > 0 && todayXp >= dailyGoalXp
    val remainingXp = (dailyGoalXp - todayXp).coerceAtLeast(0)
    val xpPillText =
        when {
            !model.hasAnyCompleted -> stringResource(R.string.learn_hero_xp_goal, dailyGoalXp)
            goalReached -> stringResource(R.string.learn_hero_xp_done, todayXp)
            else -> stringResource(R.string.learn_hero_xp_today, todayXp, dailyGoalXp)
        }
    val streakPillText =
        if (streakDays > 0) {
            stringResource(R.string.learn_hero_streak_days, streakDays)
        } else {
            stringResource(R.string.learn_hero_streak_start)
        }
    val headlineText =
        when {
            !model.hasAnyCompleted -> stringResource(R.string.learn_hero_start_title)
            goalReached -> stringResource(R.string.learn_hero_done_title)
            else -> stringResource(R.string.learn_hero_continue_title)
        }
    val subtitleText =
        when {
            !model.hasAnyCompleted -> stringResource(R.string.learn_hero_start_body)
            goalReached -> stringResource(R.string.learn_hero_done_body)
            else -> stringResource(R.string.learn_hero_continue_body, remainingXp)
        }
    val nextKicker =
        if (model.hasAnyCompleted) {
            stringResource(R.string.learn_hero_next_kicker, model.targetUnit.unit.order)
        } else {
            stringResource(R.string.learn_hero_start_kicker, model.targetUnit.unit.order)
        }
    val ctaText =
        when {
            !model.hasAnyCompleted -> stringResource(R.string.learn_hero_cta_start)
            goalReached -> stringResource(R.string.learn_hero_cta_more)
            else -> stringResource(R.string.learn_hero_cta_continue)
        }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp),
        color = tokens.streakCardBg,
        contentColor = contentColor,
        shadowElevation = 0.dp,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .bannerWaveAccents(
                        color1 = tokens.pillYellowBg.copy(alpha = 0.28f),
                        color2 = tokens.darkCardBg.copy(alpha = 0.14f),
                        color3 = Color.White.copy(alpha = 0.08f),
                    ).statusBarsPadding()
                    .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(13.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TintedPill(
                    text = xpPillText,
                    containerColor = tokens.darkCardBg,
                    contentColor = tokens.darkCardFg,
                    borderColor = Color.Transparent,
                    uppercase = false,
                )
                TintedPill(
                    text = streakPillText,
                    iconRes = if (streakDays > 0) R.drawable.ic_flame else null,
                    iconTint = tokens.streakCardBg,
                    containerColor = tokens.darkCardFg,
                    contentColor = tokens.darkCardBg,
                    borderColor = Color.Transparent,
                    uppercase = false,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    text = headlineText,
                    style = MaterialTheme.typography.headlineMedium,
                    color = contentColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = contentColor.copy(alpha = 0.92f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = tokens.darkCardBg.copy(alpha = 0.18f),
                border = BorderStroke(1.dp, contentColor.copy(alpha = 0.22f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier =
                            Modifier
                                .size(28.dp)
                                .background(tokens.pillYellowBg, CircleShape),
                    ) {
                        Text(
                            text =
                                model.targetLesson.lesson.order
                                    .toString(),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = tokens.pillYellowFg,
                            maxLines = 1,
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(1.dp),
                    ) {
                        Text(
                            text = nextKicker.uppercase(),
                            style = KalbukasTextStyles.kickerUppercase,
                            color = contentColor.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text =
                                stringResource(
                                    R.string.learn_hero_next_lesson,
                                    model.targetLesson.lesson.titleRu,
                                    model.targetLesson.lesson.title,
                                ),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = contentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = stringResource(R.string.learn_hero_duration),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = tokens.pillYellowBg,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }

            BannerActionButton(
                onClick = onLaunch,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    painterResource(R.drawable.ic_play),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = ctaText,
                    style = MaterialTheme.typography.titleSmall,
                )
            }
        }
    }
}

@Composable
internal fun MistakesBannerSlot(
    openMistakes: Int,
    onOpenMistakes: () -> Unit,
) {
    var displayedCount by remember { mutableIntStateOf(openMistakes.coerceAtLeast(1)) }
    if (openMistakes > 0) {
        displayedCount = openMistakes
    }
    AnimatedVisibility(
        visible = openMistakes > 0,
        enter =
            expandVertically(KalbukasMotion.gentleSpring()) +
                fadeIn(tween(KalbukasMotion.SHORT_MS)),
        exit =
            shrinkVertically(KalbukasMotion.gentleSpring()) +
                fadeOut(tween(KalbukasMotion.FAST_MS)),
    ) {
        MistakesBanner(count = displayedCount, onClick = onOpenMistakes)
    }
}

@Composable
internal fun UnlockSelectionBanner(onCancel: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    KalbukasCard(
        containerColor = scheme.primaryContainer,
        borderColor = scheme.primary.copy(alpha = 0.45f),
        borderWidth = 1.5.dp,
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.learn_unlock_banner_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = scheme.onPrimaryContainer,
                )
                Text(
                    text = stringResource(R.string.learn_unlock_banner_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onPrimaryContainer.copy(alpha = 0.86f),
                )
            }
            TextButton(onClick = onCancel) {
                Text(
                    text = stringResource(R.string.learn_unlock_banner_cancel),
                    fontWeight = FontWeight.Bold,
                    color = scheme.primary,
                )
            }
        }
    }
}

@Composable
private fun MistakesBanner(
    count: Int,
    onClick: () -> Unit,
) {
    val tokens = KalbukasTheme.colors
    KalbukasCard(
        onClick = onClick,
        containerColor = tokens.mistakesContainer,
        borderColor = tokens.pillOrangeBg.copy(alpha = 0.55f),
        borderWidth = 1.5.dp,
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(42.dp).background(tokens.pillOrangeBg, CircleShape),
            ) {
                Icon(
                    painterResource(R.drawable.ic_mistakes),
                    contentDescription = null,
                    tint = tokens.pillOrangeFg,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = pluralStringResource(R.plurals.learn_mistakes_banner_title, count, count),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = tokens.onMistakesContainer,
                )
                Text(
                    text = stringResource(R.string.learn_mistakes_banner_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.onMistakesContainer.copy(alpha = 0.86f),
                )
            }
            Surface(
                shape = CircleShape,
                color = tokens.pillOrangeBg,
            ) {
                Text(
                    text = stringResource(R.string.learn_mistakes_banner_cta),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = tokens.pillOrangeFg,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
    }
}
