package app.kalbukas.ui.story

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalbukas.domain.audio.ClipKey
import app.kalbukas.domain.audio.StoryVoices
import app.kalbukas.domain.model.CaseInfo
import app.kalbukas.domain.model.GrammaticalCase
import app.kalbukas.domain.model.NewCard
import app.kalbukas.domain.model.Story
import app.kalbukas.domain.model.StoryLine
import app.kalbukas.domain.model.StoryToken
import app.kalbukas.domain.repository.CurriculumRepository
import app.kalbukas.domain.repository.LessonRepository
import app.kalbukas.domain.repository.ReviewRepository
import app.kalbukas.domain.repository.SettingsRepository
import app.kalbukas.domain.repository.StoryRepository
import app.kalbukas.platform.audio.SpeechOutput
import app.kalbukas.platform.audio.VoiceSource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Clock
import javax.inject.Inject

/** A tapped word: line and token index. */
data class SelectedWord(val lineIndex: Int, val tokenIndex: Int)

data class StoryUiState(
    val loading: Boolean = true,
    val story: Story? = null,
    val playingAll: Boolean = false,
    val activeLineId: String? = null,
    val showAllTranslations: Boolean = false,
    val openTranslations: Set<String> = emptySet(),
    val selected: SelectedWord? = null,
    val deckIds: Set<String> = emptySet(),
    val cases: Map<GrammaticalCase, CaseInfo> = emptyMap(),
    val answers: Map<String, Int> = emptyMap(),
    val checked: Boolean = false,
    /** XP given for this reading; null until the story is finished. */
    val finishedXp: Int? = null,
    val showStress: Boolean = false,
    val stressMarks: Map<String, String> = emptyMap(),
) {
    val selectedToken: StoryToken?
        get() =
            selected?.let {
                story
                    ?.lines
                    ?.getOrNull(it.lineIndex)
                    ?.tokens
                    ?.getOrNull(it.tokenIndex)
            }

    val correctCount: Int
        get() = story?.questions?.count { answers[it.id] == it.correctIndex } ?: 0

    val allAnswered: Boolean
        get() = story?.questions?.all { it.id in answers } ?: false
}

/** Interactive story (SPEC.md §3.5, Comprehensible Input): line audio, word details, deck, questions. */
@HiltViewModel
class StoryViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val stories: StoryRepository,
        private val review: ReviewRepository,
        private val curriculum: CurriculumRepository,
        private val settingsRepository: SettingsRepository,
        private val lessons: LessonRepository,
        private val speech: SpeechOutput,
        private val clock: Clock,
    ) : ViewModel() {
        private val storyId: String = checkNotNull(savedStateHandle.get<String>(STORY_ID_ARG))
        private val mutableState = MutableStateFlow(StoryUiState())
        val state: StateFlow<StoryUiState> = mutableState.asStateFlow()
        val speaking: StateFlow<String?> = speech.speaking

        private var speed = 1f
        private var playJob: Job? = null

        init {
            viewModelScope.launch {
                val settings = settingsRepository.settings.first()
                speed = settings.ttsSpeed
                val story = stories.getStory(storyId)
                mutableState.update {
                    it.copy(
                        loading = false,
                        story = story,
                        showStress = settings.showStress,
                        stressMarks = lessons.stressMarks(),
                    )
                }
            }
            viewModelScope.launch {
                review.observeDeckIds().collect { ids -> mutableState.update { it.copy(deckIds = ids) } }
            }
            viewModelScope.launch {
                curriculum.observeCases().collect { cases ->
                    mutableState.update { it.copy(cases = cases.associateBy { c -> c.case }) }
                }
            }
        }

        fun speak(text: String) = speakWithVoice(text, ClipKey.DEFAULT_VOICE, activeLineId = null)

        fun playLine(line: StoryLine) =
            speakWithVoice(line.lt, StoryVoices.voiceForSpeaker(line.speaker), activeLineId = line.id)

        /** Plays a merged speaker block sequentially with a brief pause between sentences. */
        fun playLines(lines: List<StoryLine>) {
            when (lines.size) {
                0 -> {
                    return
                }

                1 -> {
                    playLine(lines.first())
                }

                else -> {
                    stopAll()
                    playJob =
                        viewModelScope.launch {
                            try {
                                for ((idx, line) in lines.withIndex()) {
                                    mutableState.update { it.copy(activeLineId = line.id) }
                                    if (!speakAndWait(line.lt, StoryVoices.voiceForSpeaker(line.speaker))) break
                                    if (idx < lines.lastIndex) delay(PAUSE_BETWEEN_BLOCK_SENTENCES_MS)
                                }
                            } finally {
                                mutableState.update { it.copy(activeLineId = null) }
                            }
                        }
                }
            }
        }

        private fun speakWithVoice(
            text: String,
            voice: String,
            activeLineId: String?,
        ) {
            stopAll()
            if (activeLineId != null) {
                mutableState.update { it.copy(activeLineId = activeLineId) }
                playJob =
                    viewModelScope.launch {
                        try {
                            speakAndWait(text, voice)
                        } finally {
                            mutableState.update { current ->
                                if (current.activeLineId == activeLineId) {
                                    current.copy(activeLineId = null)
                                } else {
                                    current
                                }
                            }
                        }
                    }
            } else {
                speech.speak(text, speed, voice)
            }
        }

        /** Reads the story line by line; the screen highlights the line being spoken. */
        fun playAll() {
            val lines = state.value.story?.lines ?: return
            stopAll()
            mutableState.update { it.copy(playingAll = true) }
            playJob =
                viewModelScope.launch {
                    try {
                        for (line in lines) {
                            mutableState.update { it.copy(activeLineId = line.id) }
                            if (!speakAndWait(line.lt, StoryVoices.voiceForSpeaker(line.speaker))) break
                            delay(PAUSE_BETWEEN_LINES_MS)
                        }
                    } finally {
                        mutableState.update { it.copy(playingAll = false, activeLineId = null) }
                    }
                }
        }

        fun stopAll() {
            playJob?.cancel()
            playJob = null
            speech.stop()
            mutableState.update { it.copy(playingAll = false, activeLineId = null) }
        }

        private suspend fun speakAndWait(
            text: String,
            voice: String,
        ): Boolean {
            if (speech.sourceFor(text, voice) == VoiceSource.NONE) return false
            speech.speak(text, speed, voice)
            withTimeoutOrNull(START_TIMEOUT_MS) { speech.speaking.first { it == text } } ?: return false
            withTimeoutOrNull(LINE_TIMEOUT_MS) { speech.speaking.first { it != text } }
            return true
        }

        fun toggleAllTranslations() = mutableState.update { it.copy(showAllTranslations = !it.showAllTranslations) }

        fun toggleTranslation(lineId: String) =
            mutableState.update {
                val open = it.openTranslations
                it.copy(openTranslations = if (lineId in open) open - lineId else open + lineId)
            }

        fun selectWord(
            lineIndex: Int,
            tokenIndex: Int,
        ) {
            mutableState.update { it.copy(selected = SelectedWord(lineIndex, tokenIndex)) }
            state.value.selectedToken?.let { speak(it.text) }
        }

        fun dismissWord() = mutableState.update { it.copy(selected = null) }

        /** Adds the tapped word to the review deck with its story line as context (SPEC.md §3.5). */
        fun addSelectedToDeck() {
            val current = state.value
            val selected = current.selected ?: return
            val line = current.story?.lines?.getOrNull(selected.lineIndex) ?: return
            val token = current.selectedToken ?: return
            val id = token.cardId ?: return
            val card =
                NewCard(
                    id = id,
                    vocabId = token.vocabRef,
                    userLemma = if (token.vocabRef == null) token.lemma else null,
                    userRu = if (token.vocabRef == null) token.ru else null,
                    contextLt = line.lt,
                    contextRu = line.ru,
                    highlight = listOf(token.text),
                )
            viewModelScope.launch { review.addCards(listOf(card), clock.instant()) }
        }

        fun answer(
            questionId: String,
            option: Int,
        ) {
            if (state.value.checked) return
            mutableState.update { it.copy(answers = it.answers + (questionId to option)) }
        }

        fun check() {
            if (state.value.allAnswered) mutableState.update { it.copy(checked = true) }
        }

        fun finish() {
            val current = state.value
            if (!current.checked || current.finishedXp != null) return
            mutableState.update { it.copy(finishedXp = 0) }
            viewModelScope.launch {
                val xp = stories.recordCompletion(storyId, current.correctCount, clock.instant())
                mutableState.update { it.copy(finishedXp = xp) }
            }
        }

        override fun onCleared() {
            speech.stop()
        }

        companion object {
            const val STORY_ID_ARG = "storyId"
            private const val START_TIMEOUT_MS = 2_000L
            private const val LINE_TIMEOUT_MS = 20_000L
            private const val PAUSE_BETWEEN_LINES_MS = 350L
            private const val PAUSE_BETWEEN_BLOCK_SENTENCES_MS = 220L
        }
    }
