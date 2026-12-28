package app.kalbukas.ui.lesson

import app.kalbukas.domain.engine.answer.LtNormalizer
import app.kalbukas.domain.engine.answer.VerdictKind
import app.kalbukas.domain.engine.lesson.Grade
import app.kalbukas.domain.engine.lesson.SessionMode
import app.kalbukas.domain.engine.lesson.SessionSummary
import app.kalbukas.domain.model.CheatSheet
import app.kalbukas.domain.model.CheatSheetPage
import app.kalbukas.domain.model.DailyQuest
import app.kalbukas.domain.model.Exercise
import app.kalbukas.domain.model.LessonVocab
import app.kalbukas.platform.speech.SpeakingMode

/** Step inside a lesson session: prep theory → prep vocabulary → exercises. */
enum class LessonStage { THEORY, VOCAB, PRACTICE }

/**
 * The exercise on screen with its seeded shuffles already applied, so tiles and options keep their order across
 * recompositions and configuration changes (CLAUDE.md, rule 6).
 */
data class CurrentExercise(
    val exercise: Exercise,
    val attempt: Int,
    /** Word-bank and listen-assemble tiles. */
    val tiles: List<String> = emptyList(),
    /** Display order of cloze options, dialogue options or the right column of match pairs. */
    val order: List<Int> = emptyList(),
    /** Display order of the left column of match pairs. */
    val leftOrder: List<Int> = emptyList(),
) {
    val key: String get() = "${exercise.id}#$attempt"
}

/** What the panel under the exercise says after a check. */
data class Feedback(
    val grade: Grade,
    val verdict: VerdictKind? = null,
    val expected: String? = null,
    val diacriticsOnly: Boolean = false,
    val explanation: String? = null,
    /** Lithuanian text to play as the model answer (always one that has a clip). */
    val audioText: String? = null,
    /** Wrong pairs of a match exercise, as "left — right" of the correct pairs. */
    val pairsToRemember: List<String> = emptyList(),
)

data class FinishedUi(
    val summary: SessionSummary,
    /** New words this lesson put into the review deck. */
    val newCards: Int = 0,
    val leagueRank: Int? = null,
    val leagueTierName: String? = null,
    val quests: List<DailyQuest> = emptyList(),
)

data class LessonUiState(
    val loading: Boolean = true,
    val mode: SessionMode = SessionMode.LESSON,
    val title: String = "",
    val notFound: Boolean = false,
    val noMistakes: Boolean = false,
    val current: CurrentExercise? = null,
    val progress: Float = 0f,
    val hearts: Int? = null,
    val combo: Int = 0,
    val feedback: Feedback? = null,
    val finished: FinishedUi? = null,
    /** Set when the challenge mode ran out of hearts: minutes until the next heart. */
    val outOfHeartsMinutes: Long? = null,
    val prefs: LessonPrefs = LessonPrefs(),
    val speakingMode: SpeakingMode? = null,
    val stage: LessonStage = LessonStage.PRACTICE,
    val cheatSheet: CheatSheet? = null,
    val prepTheoryPages: List<CheatSheetPage> = emptyList(),
    val initialTheoryPage: Int = 0,
    val newVocab: List<LessonVocab> = emptyList(),
    val exerciseCount: Int = 0,
)

data class LessonPrefs(
    val showStress: Boolean = false,
    val stressMarks: Map<String, String> = emptyMap(),
    val autoplay: Boolean = true,
    val speakingEnabled: Boolean = true,
    val speed: Float = 1f,
    val slowSpeed: Float = 0.7f,
) {
    /** The Lithuanian text with stress marks when the setting is on and the dictionary knows the word. */
    fun display(lt: String): String = if (showStress) stressMarks[lt] ?: lt else lt
}

/** Words of a Lithuanian sentence for tiles: split on spaces, punctuation trimmed from the edges. */
fun sentenceWords(text: String): List<String> =
    text
        .split(' ')
        .map { it.trim('.', ',', '!', '?', ';', ':', '"', '«', '»', '„', '“', '—', '–') }
        .filter { it.isNotBlank() }

/** Words compared case- and punctuation-insensitively, for picking distractors that are really different. */
internal fun wordKey(word: String): String = LtNormalizer.normalize(word)
