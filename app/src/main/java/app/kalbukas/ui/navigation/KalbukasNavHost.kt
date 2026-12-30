package app.kalbukas.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import app.kalbukas.R
import app.kalbukas.domain.model.StreakCelebration
import app.kalbukas.domain.update.ReleaseInfo
import app.kalbukas.domain.update.UpdateState
import app.kalbukas.ui.components.KalbukasFloatingNavBar
import app.kalbukas.ui.components.LocalBottomBarPadding
import app.kalbukas.ui.league.LeagueScreenRoute
import app.kalbukas.ui.placeholder.StubScreen
import app.kalbukas.ui.profile.ProfileScreenRoute
import app.kalbukas.ui.review.ReviewScreenRoute
import app.kalbukas.ui.stories.StoriesScreenRoute
import app.kalbukas.ui.streak.StreakCelebrationOverlay
import app.kalbukas.ui.theme.KalbukasMotion
import app.kalbukas.ui.update.UpdateAvailableBanner
import app.kalbukas.ui.update.UpdateDetailsDialog
import app.kalbukas.ui.update.rememberApkInstallLauncher
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import app.kalbukas.ui.about.AboutRoute as AboutScreenRoute
import app.kalbukas.ui.achievements.AchievementsRoute as AchievementsScreenRoute
import app.kalbukas.ui.caselab.CaseRoute as CaseScreenRoute
import app.kalbukas.ui.cheatsheet.CheatSheetRoute as CheatSheetScreenRoute
import app.kalbukas.ui.duel.DuelRoute as DuelScreenRoute
import app.kalbukas.ui.learn.LearnRoute as LearnScreenRoute
import app.kalbukas.ui.lesson.LessonRoute as LessonScreenRoute
import app.kalbukas.ui.review.ReviewSessionRoute as ReviewSessionScreenRoute
import app.kalbukas.ui.settings.SettingsRoute as SettingsScreenRoute
import app.kalbukas.ui.shop.ShopRoute as ShopScreenRoute
import app.kalbukas.ui.story.StoryRoute as StoryScreenRoute

@Composable
fun KalbukasApp(
    updateState: UpdateState = UpdateState.Idle,
    dismissedUpdateTag: String? = null,
    onDownloadUpdate: (ReleaseInfo) -> Unit = {},
    onRetryUpdateCheck: () -> Unit = {},
    onDismissUpdateBanner: (String) -> Unit = {},
    streakCelebration: StreakCelebration? = null,
    onDismissStreakCelebration: () -> Unit = {},
    navController: NavHostController = rememberNavController(),
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val showBottomBar = TopLevelDestination.entries.any { currentDestination.isOn(it) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val installErrorFmt = stringResource(R.string.update_err_install)
    var manualDialogOpen by remember { mutableStateOf(false) }
    var autoInstallAfterDownload by remember { mutableStateOf(false) }
    var leagueScrollSignal by remember { mutableIntStateOf(0) }
    val installLauncher =
        rememberApkInstallLauncher { reason ->
            scope.launch {
                snackbarHostState.showSnackbar(String.format(Locale.ROOT, installErrorFmt, reason))
            }
        }

    LaunchedEffect(updateState, autoInstallAfterDownload) {
        if (autoInstallAfterDownload && updateState is UpdateState.ReadyToInstall) {
            autoInstallAfterDownload = false
            manualDialogOpen = false
            onDismissUpdateBanner(updateState.release.tagName)
            installLauncher(File(updateState.filePath))
        } else if (updateState is UpdateState.Error) {
            autoInstallAfterDownload = false
        }
    }

    val activeReleaseTag =
        when (updateState) {
            is UpdateState.Available -> updateState.release.tagName
            is UpdateState.Downloading -> updateState.release.tagName
            is UpdateState.ReadyToInstall -> updateState.release.tagName
            else -> null
        }
    val shouldAutoPromptModal =
        showBottomBar &&
            streakCelebration == null &&
            activeReleaseTag != null &&
            activeReleaseTag != dismissedUpdateTag &&
            (updateState is UpdateState.Available || updateState is UpdateState.ReadyToInstall)
    val isUpdateModalVisible = manualDialogOpen || shouldAutoPromptModal
    val showDownloadBanner =
        showBottomBar &&
            !isUpdateModalVisible &&
            activeReleaseTag != null &&
            activeReleaseTag != dismissedUpdateTag &&
            updateState is UpdateState.Downloading
    var shownCelebration by remember { mutableStateOf(streakCelebration) }
    if (streakCelebration != null) {
        shownCelebration = streakCelebration
    }

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.systemBars.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
            bottomBar = {
                if (showBottomBar) {
                    KalbukasFloatingNavBar(
                        isSelected = { currentDestination.isOn(it) },
                        onSelect = { navController.navigateToTab(it) },
                    )
                }
            },
        ) { padding ->
            val layoutDirection = LocalLayoutDirection.current
            val bottomBarPadding = if (showBottomBar) padding.calculateBottomPadding() else 0.dp
            val contentModifier =
                if (showBottomBar) {
                    Modifier.padding(
                        start = padding.calculateStartPadding(layoutDirection),
                        top = padding.calculateTopPadding(),
                        end = padding.calculateEndPadding(layoutDirection),
                    )
                } else {
                    Modifier.padding(padding).consumeWindowInsets(padding)
                }
            CompositionLocalProvider(LocalBottomBarPadding provides bottomBarPadding) {
                Column(contentModifier) {
                    AnimatedVisibility(
                        visible = showDownloadBanner,
                        enter =
                            expandVertically(tween(KalbukasMotion.SHORT_MS)) +
                                fadeIn(tween(KalbukasMotion.SHORT_MS)),
                        exit =
                            shrinkVertically(tween(KalbukasMotion.FAST_MS)) +
                                fadeOut(tween(KalbukasMotion.FAST_MS)),
                    ) {
                        UpdateAvailableBanner(
                            state = updateState,
                            onActionClick = { manualDialogOpen = true },
                            onDismiss = {
                                if (activeReleaseTag != null) onDismissUpdateBanner(activeReleaseTag)
                            },
                            modifier = Modifier.statusBarsPadding(),
                        )
                    }
                    NavHost(
                        navController = navController,
                        startDestination = LearnRoute,
                        enterTransition = { fadeIn(tween(KalbukasMotion.SHORT_MS)) },
                        exitTransition = { fadeOut(tween(KalbukasMotion.FAST_MS)) },
                        popEnterTransition = { fadeIn(tween(KalbukasMotion.SHORT_MS)) },
                        popExitTransition = { fadeOut(tween(KalbukasMotion.FAST_MS)) },
                        modifier = Modifier.weight(1f),
                    ) {
                        composable<LearnRoute> {
                            LearnScreenRoute(
                                snackbarHostState = snackbarHostState,
                                onOpenLesson = { navController.navigate(LessonRoute(it)) },
                                onOpenCheatSheet = { navController.navigate(CheatSheetRoute(it)) },
                                onOpenMistakes = { navController.navigate(MistakesRoute) },
                            )
                        }
                        composable<ReviewRoute> {
                            ReviewScreenRoute(
                                onStartReview = { navController.navigate(ReviewSessionRoute) },
                                onOpenCase = { navController.navigate(CaseRoute(it)) },
                                onMixedDrill = { navController.navigate(CaseDrillRoute(CaseDrillRoute.MIXED)) },
                            )
                        }
                        composable<StoriesRoute> {
                            StoriesScreenRoute(onOpenStory = { navController.navigate(StoryRoute(it)) })
                        }
                        composable<LeagueRoute> {
                            LeagueScreenRoute(
                                scrollToUserSignal = leagueScrollSignal,
                                onOpenDuel = { navController.navigate(DuelRoute) },
                            )
                        }
                        composable<ProfileRoute> {
                            ProfileScreenRoute(
                                onOpenLeague = {
                                    leagueScrollSignal++
                                    navController.navigateToTab(TopLevelDestination.LEAGUE)
                                },
                                onOpenCards = { navController.navigate(ReviewSessionRoute) },
                                onOpenDuels = { navController.navigate(DuelRoute) },
                                onOpenAchievements = { navController.navigate(AchievementsRoute) },
                                onOpenShop = { navController.navigate(ShopRoute) },
                                onOpenSettings = { navController.navigate(SettingsRoute) },
                                onOpenAbout = { navController.navigate(AboutRoute) },
                            )
                        }
                        composable<LessonRoute> { LessonScreenRoute(onClose = { navController.popBackStack() }) }
                        composable<MistakesRoute> { LessonScreenRoute(onClose = { navController.popBackStack() }) }
                        composable<CheatSheetRoute> {
                            CheatSheetScreenRoute(onBack = { navController.popBackStack() })
                        }
                        composable<StoryRoute> { StoryScreenRoute(onBack = { navController.popBackStack() }) }
                        composable<CaseRoute> {
                            CaseScreenRoute(
                                onBack = { navController.popBackStack() },
                                onTrain = { navController.navigate(CaseDrillRoute(it)) },
                            )
                        }
                        composable<CaseDrillRoute> { LessonScreenRoute(onClose = { navController.popBackStack() }) }
                        composable<ReviewSessionRoute> {
                            ReviewSessionScreenRoute(onClose = { navController.popBackStack() })
                        }
                        composable<DuelRoute> { DuelScreenRoute(onBack = { navController.popBackStack() }) }
                        composable<AchievementsRoute> {
                            AchievementsScreenRoute(onBack = { navController.popBackStack() })
                        }
                        composable<ShopRoute> { ShopScreenRoute(onBack = { navController.popBackStack() }) }
                        composable<SettingsRoute> { SettingsScreenRoute(onBack = { navController.popBackStack() }) }
                        composable<AboutRoute> { AboutScreenRoute(onBack = { navController.popBackStack() }) }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = streakCelebration != null,
            enter = fadeIn(tween(KalbukasMotion.MEDIUM_MS)),
            exit = fadeOut(tween(KalbukasMotion.SHORT_MS)),
        ) {
            shownCelebration?.let { celebration ->
                StreakCelebrationOverlay(
                    celebration = celebration,
                    onContinue = onDismissStreakCelebration,
                )
            }
        }
    }

    if (isUpdateModalVisible) {
        UpdateDetailsDialog(
            state = updateState,
            onDownload = { release ->
                manualDialogOpen = true
                autoInstallAfterDownload = true
                onDownloadUpdate(release)
            },
            onInstall = { file ->
                manualDialogOpen = false
                if (activeReleaseTag != null) onDismissUpdateBanner(activeReleaseTag)
                installLauncher(file)
            },
            onRetry = onRetryUpdateCheck,
            onDismiss = {
                manualDialogOpen = false
                if (activeReleaseTag != null) onDismissUpdateBanner(activeReleaseTag)
            },
        )
    }
}

private fun NavDestination?.isOn(destination: TopLevelDestination): Boolean =
    this?.hierarchy?.any { it.hasRoute(destination.routeClass) } == true

private fun NavHostController.navigateToTab(destination: TopLevelDestination) {
    navigate(destination.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
