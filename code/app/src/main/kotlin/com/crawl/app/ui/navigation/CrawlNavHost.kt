package com.crawl.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.crawl.app.ui.screens.BrowseScreen
import com.example.crawl.ui.screens.CrawlPlannerScreen
import com.example.crawl.ui.screens.CrawlSummaryScreen
import com.crawl.app.ui.screens.HomeScreen
import com.crawl.app.ui.screens.ProfileScreen
import androidx.compose.material3.Text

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
            Text("Map screen coming soon")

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
                onViewSummaryClicked = {
                    navController.navigate(
                        Routes.crawlSummary(crawlId ?: "current")
                    )
                }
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

                Text("Bar details for $barId coming soon")

        }

        composable(
            route = "${Routes.CRAWL_SUMMARY}/{${Routes.ARG_CRAWL_ID}}",
            arguments = listOf(navArgument(Routes.ARG_CRAWL_ID) { type = NavType.StringType }),
        ) { entry ->
            // TODO (Anya): replace with CrawlSummaryScreen(crawlId = crawlId, onBack = { navController.popBackStack() })
            CrawlSummaryScreen(
                onBackToPlannerClicked = {
                    navController.popBackStack()
                }
            )
        }
    }
}