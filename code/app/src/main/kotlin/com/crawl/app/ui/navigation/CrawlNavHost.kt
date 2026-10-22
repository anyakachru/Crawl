package com.crawl.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.crawl.app.ui.screens.BarDetailsScreen
import com.crawl.app.ui.screens.BrowseScreen
import com.crawl.app.ui.screens.CrawlPlannerScreen
import com.crawl.app.ui.screens.CrawlSummaryScreen
import com.crawl.app.ui.screens.HomeScreen
import com.crawl.app.ui.screens.MapScreen
import com.crawl.app.ui.screens.ProfileScreen

@Composable
fun CrawlNavHost(
    navController: NavHostController,
    modifier: Modifier = Modifier
) {
    val openBar: (String) -> Unit = { id -> navController.navigate(Routes.barDetails(id)) }

    NavHost(
        navController = navController,
        startDestination = Routes.HOME,
        modifier = modifier,
    ) {
        composable(Routes.HOME) {
            HomeScreen(
                onBarClick = openBar,
                onCrawlClick = { id -> navController.navigate(Routes.crawlPlanner(id)) },
                onBrowseClick = { navController.navigate(Routes.BROWSE) },
                onStartCrawlClick = { navController.navigate(Routes.CRAWL_PLANNER) },
            )
        }

        composable(Routes.BROWSE) {
            BrowseScreen(onBarClick = openBar)
        }

        composable(Routes.MAP) {
            // TODO (Kamron): replace with MapScreen(onBarClick = openBar)
            MapScreen(onBarClick = openBar)
        }

        composable(
            route = "${Routes.CRAWL_PLANNER}?${Routes.ARG_CRAWL_ID}={${Routes.ARG_CRAWL_ID}}",
            arguments = listOf(
                navArgument(Routes.ARG_CRAWL_ID) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                }
            ),
        ) { entry ->
            val crawlId = entry.arguments?.getString(Routes.ARG_CRAWL_ID)
            // TODO (Anya): replace with CrawlPlannerScreen(crawlId = crawlId, ...)
            CrawlPlannerScreen(
                crawlId = crawlId,
                onViewSummaryClick = { id -> navController.navigate(Routes.crawlSummary(id)) }
            )
        }

        composable(Routes.PROFILE) {
            ProfileScreen(
                onSavedCrawlClick = { crawlId -> navController.navigate(Routes.crawlPlanner(crawlId)) },
                onFavoriteBarClick = openBar
            )
        }

        composable(
            route = "${Routes.BAR_DETAILS}/{${Routes.ARG_BAR_ID}}",
            arguments = listOf(navArgument(Routes.ARG_BAR_ID) { type = NavType.StringType }),
        ) { entry ->
            val barId = entry.arguments?.getString(Routes.ARG_BAR_ID).orEmpty()
            // TODO (Kamron): replace with BarDetailsScreen(barId = barId, onBack = { navController.popBackStack() })
            BarDetailsScreen(
                barId = barId,
                onBack = { navController.popBackStack() }
            )
        }

        composable(
            route = "${Routes.CRAWL_SUMMARY}/{${Routes.ARG_CRAWL_ID}}",
            arguments = listOf(navArgument(Routes.ARG_CRAWL_ID) { type = NavType.StringType }),
        ) { entry ->
            val crawlId = entry.arguments?.getString(Routes.ARG_CRAWL_ID).orEmpty()
            // TODO (Anya): replace with CrawlSummaryScreen(crawlId = crawlId, onBack = { navController.popBackStack() })
            CrawlSummaryScreen(
                crawlId = crawlId,
                onBack = { navController.popBackStack() }
            )
        }
    }
}