package app.kalbukas

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalbukas.platform.audio.LocalSoundEffects
import app.kalbukas.platform.audio.SoundEffects
import app.kalbukas.ui.main.MainViewModel
import app.kalbukas.ui.main.StartupError
import app.kalbukas.ui.main.StartupLoading
import app.kalbukas.ui.main.StartupState
import app.kalbukas.ui.navigation.KalbukasApp
import app.kalbukas.ui.onboarding.OnboardingScreen
import app.kalbukas.ui.theme.KalbukasTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var soundEffects: SoundEffects
    private val viewModel: MainViewModel by viewModels()

    override fun onStart() {
        super.onStart()
        viewModel.onAppForegrounded()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        splash.setKeepOnScreenCondition {
            viewModel.startup.value == StartupState.Loading ||
                (viewModel.startup.value == StartupState.Ready && viewModel.userSettings.value == null)
        }
        enableEdgeToEdge()
        setContent {
            val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
            val userSettings by viewModel.userSettings.collectAsStateWithLifecycle()
            val speakingText by viewModel.speakingText.collectAsStateWithLifecycle()
            val startup by viewModel.startup.collectAsStateWithLifecycle()
            val updateState by viewModel.updateState.collectAsStateWithLifecycle()
            val dismissedUpdateTag by viewModel.dismissedUpdateTag.collectAsStateWithLifecycle()
            val streakCelebration by viewModel.streakCelebration.collectAsStateWithLifecycle()
            KalbukasTheme(themeMode) {
                CompositionLocalProvider(LocalSoundEffects provides soundEffects) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        when (val s = startup) {
                            StartupState.Loading -> {
                                StartupLoading()
                            }

                            StartupState.Ready -> {
                                val currentSettings = userSettings
                                when {
                                    currentSettings == null -> {
                                        StartupLoading()
                                    }

                                    currentSettings.needsOnboarding -> {
                                        OnboardingScreen(
                                            initialSettings = currentSettings,
                                            speakingText = speakingText,
                                            onPlaySample = viewModel::playOnboardingSample,
                                            onStopAudio = viewModel::stopOnboardingAudio,
                                            onFinish = viewModel::completeOnboarding,
                                        )
                                    }

                                    else -> {
                                        KalbukasApp(
                                            updateState = updateState,
                                            dismissedUpdateTag = dismissedUpdateTag,
                                            onDownloadUpdate = viewModel::downloadUpdate,
                                            onRetryUpdateCheck = viewModel::checkForUpdatesManual,
                                            onDismissUpdateBanner = viewModel::dismissUpdateBanner,
                                            streakCelebration = streakCelebration,
                                            onDismissStreakCelebration = viewModel::dismissStreakCelebration,
                                        )
                                    }
                                }
                            }

                            is StartupState.Failed -> {
                                StartupError(s.reason, onRetry = viewModel::sync)
                            }
                        }
                    }
                }
            }
        }
    }
}
