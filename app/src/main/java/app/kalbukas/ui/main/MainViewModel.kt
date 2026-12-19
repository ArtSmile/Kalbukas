package app.kalbukas.ui.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalbukas.domain.model.ThemeMode
import app.kalbukas.domain.model.UserSettings
import app.kalbukas.domain.repository.GamificationRepository
import app.kalbukas.domain.repository.LeagueRepository
import app.kalbukas.domain.repository.SettingsRepository
import app.kalbukas.domain.usecase.SyncContentUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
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
        private val clock: Clock,
        settings: SettingsRepository,
    ) : ViewModel() {
        private val _startup = MutableStateFlow<StartupState>(StartupState.Loading)
        val startup: StateFlow<StartupState> = _startup.asStateFlow()

        val themeMode: StateFlow<ThemeMode> =
            settings.settings
                .map { it.themeMode }
                .stateIn(viewModelScope, SharingStarted.Eagerly, ThemeMode.SYSTEM)

        val colorTheme: StateFlow<String> =
            settings.settings
                .map { it.colorTheme }
                .stateIn(viewModelScope, SharingStarted.Eagerly, UserSettings.DEFAULT_COLOR_THEME)

        init {
            sync()
        }

        fun sync() {
            _startup.value = StartupState.Loading
            viewModelScope.launch {
                _startup.value =
                    try {
                        syncContent()
                        val now = clock.instant()
                        gamification.refreshDaily(now)
                        league.sync(now)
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
