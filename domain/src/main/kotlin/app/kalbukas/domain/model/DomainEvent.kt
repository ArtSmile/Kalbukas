package app.kalbukas.domain.model

import java.time.Instant

/** Domain events published after successful DB writes (SPEC.md §5.5, project-rules.md §1.3). */
sealed interface DomainEvent {
    val at: Instant

    data class LessonCompleted(
        val lessonId: String,
        val perfect: Boolean,
        val maxCombo: Int,
        val shadowingCount: Int,
        override val at: Instant,
    ) : DomainEvent

    data class MistakesFixed(
        val count: Int,
        override val at: Instant,
    ) : DomainEvent

    data class DrillAnswered(
        val correctCount: Int,
        val maxCombo: Int,
        override val at: Instant,
    ) : DomainEvent

    data class CardReviewed(
        val count: Int,
        override val at: Instant,
    ) : DomainEvent

    data class StoryCompleted(
        val storyId: String,
        override val at: Instant,
    ) : DomainEvent

    data class DuelFinished(
        val botProfileId: String,
        val won: Boolean,
        override val at: Instant,
    ) : DomainEvent

    data class XpGained(
        val amount: Int,
        val source: XpSource,
        override val at: Instant,
    ) : DomainEvent

    data class LeagueFinalized(
        val tier: Int,
        val rank: Int,
        val outcome: LeagueOutcome,
        override val at: Instant,
    ) : DomainEvent
}
