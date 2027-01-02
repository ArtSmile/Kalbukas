package app.kalbukas.ui.profile

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.kalbukas.R
import app.kalbukas.domain.model.AchievementStatus
import app.kalbukas.domain.model.DailyQuest
import app.kalbukas.domain.model.QuestBoard
import app.kalbukas.domain.model.QuestDifficulty
import app.kalbukas.domain.model.selectClosestAchievements
import app.kalbukas.ui.components.KalbukasCard
import app.kalbukas.ui.components.TintedPill
import app.kalbukas.ui.theme.KalbukasMotion
import app.kalbukas.ui.theme.KalbukasTheme

@Composable
internal fun DailyQuestsSection(
    board: QuestBoard,
    onClaim: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val baltic = KalbukasTheme.colors
    KalbukasCard(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        AnimatedContent(
            targetState = board.isAllDone,
            transitionSpec = {
                (
                    fadeIn(tween(KalbukasMotion.MEDIUM_MS)) togetherWith
                        fadeOut(tween(KalbukasMotion.FAST_MS))
                ).using(SizeTransform(clip = false))
            },
            label = "daily-quests-compact",
        ) { allDone ->
            if (allDone) {
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(36.dp).background(baltic.successContainer, CircleShape),
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_check),
                            contentDescription = null,
                            tint = baltic.success,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            stringResource(R.string.quests_all_done_title),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.semantics { heading() },
                        )
                        Text(
                            stringResource(R.string.quests_all_done_subtitle, board.allThreeBonus),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                    TintedPill(
                        text = "${board.quests.size}/${board.quests.size}",
                        containerColor = baltic.successContainer,
                        contentColor = baltic.onSuccessContainer,
                    )
                }
            } else {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(R.string.quests_title),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f).semantics { heading() },
                        )
                        TintedPill(
                            text = "${board.quests.count { it.completed }}/${board.quests.size}",
                            containerColor =
                                if (board.quests.all { it.completed }) {
                                    baltic.successContainer
                                } else {
                                    scheme.primaryContainer
                                },
                            contentColor =
                                if (board.quests.all { it.completed }) {
                                    baltic.onSuccessContainer
                                } else {
                                    scheme.onPrimaryContainer
                                },
                        )
                    }
                    board.quests.forEach { quest ->
                        QuestRow(quest, onClaim = { onClaim(quest.slot) })
                    }
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = scheme.primaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            stringResource(R.string.quest_all_bonus, board.allThreeBonus),
                            style = MaterialTheme.typography.labelMedium,
                            color = scheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuestRow(
    quest: DailyQuest,
    onClaim: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val baltic = KalbukasTheme.colors
    val targetProgress = (quest.progress.toFloat() / quest.target.coerceAtLeast(1)).coerceIn(0f, 1f)
    val progress by animateFloatAsState(targetProgress, KalbukasMotion.gentleSpring(), label = "quest-${quest.slot}")

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(quest.titleRu, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Text(
                    "${quest.progress} / ${quest.target} · " +
                        stringResource(
                            when (quest.difficulty) {
                                QuestDifficulty.EASY -> R.string.quest_difficulty_easy
                                QuestDifficulty.MEDIUM -> R.string.quest_difficulty_medium
                                QuestDifficulty.HARD -> R.string.quest_difficulty_hard
                            },
                        ),
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                )
            }
            AnimatedContent(
                targetState =
                    when {
                        quest.claimed -> 2
                        quest.claimable -> 1
                        else -> 0
                    },
                transitionSpec = {
                    fadeIn(tween(KalbukasMotion.SHORT_MS)) togetherWith
                        fadeOut(tween(KalbukasMotion.FAST_MS))
                },
                label = "quest-cta-${quest.slot}",
            ) { state ->
                when (state) {
                    2 -> {
                        TintedPill(
                            text = stringResource(R.string.quest_claimed),
                            containerColor = baltic.successContainer,
                            contentColor = baltic.onSuccessContainer,
                        )
                    }

                    1 -> {
                        Button(onClick = onClaim, modifier = Modifier.heightIn(min = 40.dp)) {
                            Text(
                                stringResource(R.string.quest_claim, quest.rewardGintarai),
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }

                    else -> {
                        TintedPill(text = "+${quest.rewardGintarai}")
                    }
                }
            }
        }
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
            color = if (quest.completed) baltic.success else scheme.primary,
            trackColor = scheme.surfaceContainerHighest,
            strokeCap = StrokeCap.Round,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
    }
}

@Composable
internal fun AchievementsPreviewSection(
    achievements: List<AchievementStatus>,
    onShowAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val baltic = KalbukasTheme.colors
    val unlocked = achievements.count { it.tierReached > 0 }
    val closest = selectClosestAchievements(achievements, limit = 3)
    KalbukasCard(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.achievements_title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                TintedPill(
                    text = "$unlocked/${achievements.size}",
                    containerColor =
                        if (achievements.isNotEmpty() && unlocked == achievements.size) {
                            baltic.successContainer
                        } else {
                            scheme.primaryContainer
                        },
                    contentColor =
                        if (achievements.isNotEmpty() && unlocked == achievements.size) {
                            baltic.onSuccessContainer
                        } else {
                            scheme.onPrimaryContainer
                        },
                )
            }
            closest.forEach { status ->
                AchievementPreviewRow(status)
            }
            TextButton(
                onClick = onShowAll,
                modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp),
            ) {
                Text(
                    stringResource(R.string.profile_achievements_show_all),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun AchievementPreviewRow(status: AchievementStatus) {
    val scheme = MaterialTheme.colorScheme
    val baltic = KalbukasTheme.colors
    val def = status.definition
    val target = status.nextTarget ?: def.tiers.lastOrNull() ?: 1
    val targetProgress = (status.value.toFloat() / target.coerceAtLeast(1)).coerceIn(0f, 1f)
    val progress by animateFloatAsState(
        targetProgress,
        KalbukasMotion.gentleSpring(),
        label = "ach-preview-${def.id}",
    )
    val reward = def.rewardGintarai.getOrNull(status.tierReached) ?: def.rewardGintarai.lastOrNull() ?: 0
    val tierSuffix =
        when (status.tierReached) {
            1 -> " · " + stringResource(R.string.achievements_tier_1)
            2 -> " · " + stringResource(R.string.achievements_tier_2)
            3 -> " · " + stringResource(R.string.achievements_tier_3)
            else -> ""
        }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(def.titleRu, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Text(
                    "${status.value} / $target$tierSuffix",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                )
            }
            if (status.isMaxed) {
                TintedPill(
                    text = stringResource(R.string.achievements_tier_3),
                    containerColor = baltic.successContainer,
                    contentColor = baltic.onSuccessContainer,
                )
            } else {
                TintedPill(text = "+$reward")
            }
        }
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
            color = if (status.isMaxed) baltic.success else scheme.primary,
            trackColor = scheme.surfaceContainerHighest,
            strokeCap = StrokeCap.Round,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
    }
}

@Composable
internal fun ProfileEntry(
    @DrawableRes icon: Int,
    title: String,
    trailing: String? = null,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(onClick = onClick)
                .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f).padding(start = 16.dp))
        if (trailing != null) {
            Text(
                trailing,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 8.dp),
            )
        }
        Icon(
            painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
