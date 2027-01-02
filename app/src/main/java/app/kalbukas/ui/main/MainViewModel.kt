package app.kalbukas.ui.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalbukas.di.IoDispatcher
import app.kalbukas.domain.model.AnswerStrictness
import app.kalbukas.domain.model.LocalCalendar
import app.kalbukas.domain.model.StreakCelebration
import app.kalbukas.domain.model.ThemeMode
import app.kalbukas.domain.model.UserSettings
import app.kalbukas.domain.repository.GamificationRepository
import app.kalbukas.domain.repository.LeagueRepository
import app.kalbukas.domain.repository.SettingsRepository
import app.kalbukas.domain.update.AppUpdateManager
import app.kalbukas.domain.update.ReleaseInfo
import app.kalbukas.domain.update.UpdateState
import app.kalbukas.domain.usecase.SyncContentUseCase
import app.kalbukas.platform.audio.ClipIndex
import app.kalbukas.platform.audio.SpeechOutput
import app.kalbukas.platform.notifications.ReminderScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

sealed interface StartupState {
    data object Loading : StartupState

    data object Ready : StartupState

    data class Failed(val reason: String) : StartupState
}

/** Imports bundled curriculum before the first screen is shown (SPEC.md ADR-6). */
@HiltViewModel
class MainViewModel
    @Inject
    constructor(
        private val syncContent: SyncContentUseCase,
        private val gamification: GamificationRepository,
        private val league: LeagueRepository,
        private val reminders: ReminderScheduler,
        private val settings: SettingsRepository,
        private val appUpdateManager: AppUpdateManager,
        private val speech: SpeechOutput,
        private val clipIndex: ClipIndex,
        @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
        private val clock: Clock,
    ) : ViewModel() {
        private var lastRefreshedDate: LocalDate? = null
        private val _startup = MutableStateFlow<StartupState>(StartupState.Loading)
        val startup: StateFlow<StartupState> = _startup.asStateFlow()

        val userSettings: StateFlow<UserSettings?> =
            settings.settings
                .stateIn(viewModelScope, SharingStarted.Eagerly, null)

        val themeMode: StateFlow<ThemeMode> =
            settings.settings
                .map { it.themeMode }
                .stateIn(viewModelScope, SharingStarted.Eagerly, ThemeMode.SYSTEM)

        val speakingText: StateFlow<String?> = speech.speaking
        val updateState: StateFlow<UpdateState> = appUpdateManager.state
        val dismissedUpdateTag: StateFlow<String?> = appUpdateManager.dismissedTag
        val streakCelebration: StateFlow<StreakCelebration?> = gamification.streakCelebration

        init {
            sync()
        }

        fun dismissStreakCelebration() = gamification.dismissStreakCelebration()

        fun playOnboardingSample(
            text: String,
            speed: Float,
        ) = speech.speak(text, speed)

        fun stopOnboardingAudio() = speech.stop()

        fun downloadUpdate(release: ReleaseInfo) {
            viewModelScope.launch { appUpdateManager.downloadUpdate(release) }
        }

        fun checkForUpdatesManual() {
            viewModelScope.launch { appUpdateManager.checkForUpdates(manual = true) }
        }

        fun dismissUpdateBanner(tagName: String) {
            appUpdateManager.dismissBanner(tagName)
        }

        fun completeOnboarding(
            answerStrictness: AnswerStrictness,
            showStress: Boolean,
            notificationsEnabled: Boolean,
            reminderMinuteOfDay: Int,
            ttsSpeed: Float,
        ) {
            speech.stop()
            viewModelScope.launch {
                settings.update {
                    it.copy(
                        answerStrictness = answerStrictness,
                        showStress = showStress,
                        notificationsEnabled = notificationsEnabled,
                        reminderMinuteOfDay = reminderMinuteOfDay,
                        ttsSpeed = ttsSpeed,
                        onboardingDone = true,
                        onboardingVersion = UserSettings.CURRENT_ONBOARDING_VERSION,
                    )
                }
                val s = settings.settings.first()
                reminders.schedule(s.notificationsEnabled, s.reminderMinuteOfDay)
            }
        }

        fun onAppForegrounded() {
            if (_startup.value != StartupState.Ready) return
            val now = clock.instant()
            val today = LocalCalendar.localDate(now, clock.zone)
            val previous = lastRefreshedDate
            if (previous != null && previous != today) {
                lastRefreshedDate = today
                viewModelScope.launch {
                    gamification.refreshDaily(now)
                    league.sync(now)
                }
            }
        }

        fun sync() {
            _startup.value = StartupState.Loading
            viewModelScope.launch {
                _startup.value =
                    try {
                        syncContent()
                        withContext(ioDispatcher) { clipIndex.warmUp() }
                        val now = clock.instant()
                        gamification.refreshDaily(now)
                        lastRefreshedDate = LocalCalendar.localDate(now, clock.zone)
                        league.sync(now)
                        val s = settings.settings.first()
                        reminders.schedule(s.notificationsEnabled, s.reminderMinuteOfDay)
                        viewModelScope.launch { appUpdateManager.checkForUpdates(manual = false) }
                        StartupState.Ready
                    } catch (e: CancellationException) {
                        throw e
                    } catch (
                        @Suppress("TooGenericExceptionCaught") e: Exception,
                    ) {
                        StartupState.Failed(e.message ?: e::class.java.simpleName)
                    }
            }
        }
    }
