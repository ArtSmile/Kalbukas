package app.kalbukas.ui.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import app.kalbukas.R
import kotlin.reflect.KClass

enum class TopLevelDestination(
    val route: Any,
    val routeClass: KClass<*>,
    @param:StringRes val label: Int,
    @param:DrawableRes val icon: Int,
) {
    LEARN(LearnRoute, LearnRoute::class, R.string.tab_learn, R.drawable.ic_tab_learn),
    REVIEW(ReviewRoute, ReviewRoute::class, R.string.tab_review, R.drawable.ic_tab_review),
    STORIES(StoriesRoute, StoriesRoute::class, R.string.tab_stories, R.drawable.ic_tab_stories),
    LEAGUE(LeagueRoute, LeagueRoute::class, R.string.tab_league, R.drawable.ic_tab_league),
    PROFILE(ProfileRoute, ProfileRoute::class, R.string.tab_profile, R.drawable.ic_tab_profile),
}
