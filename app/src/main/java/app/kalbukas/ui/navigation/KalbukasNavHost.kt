package app.kalbukas.ui.navigation

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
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
import app.kalbukas.ui.league.LeagueScreenRoute
import app.kalbukas.ui.placeholder.StubScreen
import app.kalbukas.ui.profile.ProfileScreenRoute
import app.kalbukas.ui.review.ReviewScreenRoute
import app.kalbukas.ui.stories.StoriesScreenRoute
import app.kalbukas.ui.about.AboutRoute as AboutScreenRoute
import app.kalbukas.ui.caselab.CaseRoute as CaseScreenRoute
import app.kalbukas.ui.cheatsheet.CheatSheetRoute as CheatSheetScreenRoute
import app.kalbukas.ui.learn.LearnRoute as LearnScreenRoute
import app.kalbukas.ui.lesson.LessonRoute as LessonScreenRoute
import app.kalbukas.ui.review.ReviewSessionRoute as ReviewSessionScreenRoute
import app.kalbukas.ui.settings.SettingsRoute as SettingsScreenRoute
import app.kalbukas.ui.story.StoryRoute as StoryScreenRoute

@Composable
fun KalbukasApp(navController: NavHostController = rememberNavController()) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val showBottomBar = TopLevelDestination.entries.any { currentDestination.isOn(it) }
    val snackbarHostState = remember { SnackbarHostState() }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    TopLevelDestination.entries.forEach { destination ->
                        NavigationBarItem(
                            selected = currentDestination.isOn(destination),
                            onClick = { navController.navigateToTab(destination) },
                            icon = { Icon(painterResource(destination.icon), contentDescription = null) },
                            label = { Text(stringResource(destination.label)) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = LearnRoute,
            modifier = Modifier.padding(padding).consumeWindowInsets(padding),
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
                LeagueScreenRoute(onOpenDuel = { navController.navigate(DuelRoute) })
            }
            composable<ProfileRoute> {
                ProfileScreenRoute(
                    onOpenAchievements = { navController.navigate(AchievementsRoute) },
                    onOpenShop = { navController.navigate(ShopRoute) },
                    onOpenSettings = { navController.navigate(SettingsRoute) },
                    onOpenAbout = { navController.navigate(AboutRoute) },
                )
            }
            composable<LessonRoute> { LessonScreenRoute(onClose = { navController.popBackStack() }) }
            composable<MistakesRoute> { LessonScreenRoute(onClose = { navController.popBackStack() }) }
            composable<CheatSheetRoute> { CheatSheetScreenRoute(onBack = { navController.popBackStack() }) }
            composable<StoryRoute> { StoryScreenRoute(onBack = { navController.popBackStack() }) }
            composable<CaseRoute> {
                CaseScreenRoute(
                    onBack = { navController.popBackStack() },
                    onTrain = { navController.navigate(CaseDrillRoute(it)) },
                )
            }
            composable<CaseDrillRoute> { LessonScreenRoute(onClose = { navController.popBackStack() }) }
            composable<ReviewSessionRoute> { ReviewSessionScreenRoute(onClose = { navController.popBackStack() }) }
            stub<DuelRoute>(navController, R.string.stub_duel, R.string.stub_duel_body)
            stub<AchievementsRoute>(navController, R.string.profile_achievements, R.string.stub_achievements_body)
            stub<ShopRoute>(navController, R.string.profile_shop, R.string.stub_shop_body)
            composable<SettingsRoute> { SettingsScreenRoute(onBack = { navController.popBackStack() }) }
            composable<AboutRoute> { AboutScreenRoute(onBack = { navController.popBackStack() }) }
        }
    }
}

private inline fun <reified T : Any> androidx.navigation.NavGraphBuilder.stub(
    navController: NavHostController,
    title: Int,
    body: Int,
    noinline detail: (androidx.navigation.NavBackStackEntry) -> String? = { null },
) {
    composable<T> { entry ->
        StubScreen(
            title = stringResource(title),
            body = stringResource(body),
            detail = detail(entry),
            onBack = { navController.popBackStack() },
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
