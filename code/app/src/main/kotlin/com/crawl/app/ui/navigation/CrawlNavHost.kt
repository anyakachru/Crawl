package com.crawl.app.ui.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.crawl.app.data.dealsForBar
import com.crawl.app.ui.screens.BarDetailsScreen
import com.crawl.app.ui.screens.BrowseScreen
import com.crawl.app.ui.screens.CameraScreen
import com.crawl.app.ui.screens.MapScreen
import com.crawl.app.ui.screens.CrawlPlannerScreen
import com.crawl.app.ui.screens.CrawlSummaryScreen
import com.crawl.app.ui.screens.HomeScreen
import com.crawl.app.ui.screens.NotificationScreen
import com.crawl.app.ui.screens.ProfileScreen
import com.crawl.app.ui.screens.SavedCrawlsScreen
import com.crawl.app.ui.state.BarsViewModel
import com.crawl.app.ui.state.DealsViewModel
import androidx.compose.material3.Text

@Composable
fun CrawlNavHost(
    navController: NavHostController,
    barsViewModel: BarsViewModel,
    modifier: Modifier = Modifier
) {
    val openBar: (String) -> Unit = { id -> navController.navigate(Routes.barDetails(id)) }

    val bars by barsViewModel.bars.collectAsStateWithLifecycle()
    val favoriteBarIds by barsViewModel.favoriteBarIds.collectAsStateWithLifecycle()
    val crawlBarIds by barsViewModel.crawlBarIds.collectAsStateWithLifecycle()
    val savedCrawls by barsViewModel.savedCrawls.collectAsStateWithLifecycle()

    // Live deals from Firestore (published weekly by the LLM pipeline)
    val dealsViewModel: DealsViewModel = viewModel()
    val liveDeals by dealsViewModel.liveDeals.collectAsStateWithLifecycle()

    NavHost(
        navController = navController,
        startDestination = Routes.HOME,
        modifier = modifier,
    ) {
        composable(Routes.HOME) {
            HomeScreen(
                onBarClick = openBar,
                onCrawlClick = { id ->
                    barsViewModel.loadCrawl(id)
                    navController.navigate(Routes.crawlPlanner(id))
                },
                onBrowseClick = { navController.navigate(Routes.BROWSE) },
                onStartCrawlClick = { navController.navigate(Routes.CRAWL_PLANNER) },
                featuredBars = bars.filter { it.isFeatured },
            )
        }

        composable(Routes.BROWSE) {
            BrowseScreen(
                bars = bars,
                onBarClick = openBar,
                liveDeals = liveDeals,
                favoriteBarIds = favoriteBarIds,
            )
        }

        composable(Routes.MAP) {
            MapScreen(
                bars = bars,
                onBarClick = openBar,
                showGoogleMap = barsViewModel.isUsingLiveData,
            )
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
            androidx.compose.runtime.LaunchedEffect(crawlId) {
                if (!crawlId.isNullOrBlank()) {
                    barsViewModel.loadCrawl(crawlId)
                }
            }
            val activeCrawl = androidx.compose.runtime.remember(crawlId, savedCrawls) {
                if (crawlId.isNullOrBlank()) null
                else savedCrawls.find { it.id == crawlId } ?: com.crawl.app.data.MockData.savedCrawls().find { it.id == crawlId }
            }
            CrawlPlannerScreen(
                bars = bars,
                crawlBarIds = crawlBarIds,
                activeCrawl = activeCrawl,
                onAddBar = { barId: String -> barsViewModel.addToCrawl(barId) },
                onRemoveBar = { barId: String -> barsViewModel.removeFromCrawl(barId) },
                onMoveStop = { from: Int, to: Int -> barsViewModel.moveCrawlStop(from, to) },
                onSaveCrawl = { name: String, existingId: String? -> barsViewModel.saveCrawl(name, existingCrawlId = existingId) },
                onViewSummaryClicked = {
                    navController.navigate(
                        Routes.crawlSummary(crawlId ?: activeCrawl?.id ?: "current")
                    )
                }
            )
        }

        composable(Routes.PROFILE) {
            ProfileScreen(
                savedCrawls = savedCrawls,
                onSavedCrawlClick = { crawlId ->
                    barsViewModel.loadCrawl(crawlId)
                    navController.navigate(Routes.crawlPlanner(crawlId))
                },
                onSeeAllSavedCrawlsClick = {
                    navController.navigate(Routes.SAVED_CRAWLS)
                },
                onNotificationsClick = { navController.navigate(Routes.NOTIFICATIONS) },
                onCameraClick = { navController.navigate(Routes.CAMERA) },
            )
        }

        composable(Routes.SAVED_CRAWLS) {
            SavedCrawlsScreen(
                savedCrawls = savedCrawls,
                bars = bars,
                onCrawlClick = { crawlId ->
                    barsViewModel.loadCrawl(crawlId)
                    navController.navigate(Routes.crawlPlanner(crawlId))
                },
                onBack = { navController.popBackStack() }
            )
        }

        composable(
            route = "${Routes.BAR_DETAILS}/{${Routes.ARG_BAR_ID}}",
            arguments = listOf(navArgument(Routes.ARG_BAR_ID) { type = NavType.StringType }),
        ) { entry ->
            val barId = entry.arguments?.getString(Routes.ARG_BAR_ID).orEmpty()
            val bar = bars.find { it.id == barId }

            // Photos are fetched only when a details page opens (Places charges per photo).
            val photoUrls by produceState(initialValue = emptyList<String>(), barId) {
                value = barsViewModel.loadPhotoUrls(barId)
            }

            if (bar == null) {
                Text(
                    text = "Sorry, we couldn't find that bar.",
                    modifier = Modifier.fillMaxSize().wrapContentSize(),
                )
            } else {
                BarDetailsScreen(
                    bar = bar,
                    isFavorite = bar.id in favoriteBarIds,
                    photoUrls = photoUrls,
                    deals = dealsForBar(bar, liveDeals),
                    onBack = { navController.popBackStack() },
                    onToggleFavorite = { barsViewModel.toggleFavorite(bar.id) },
                    onReportCrowd = { level -> barsViewModel.reportCrowd(bar.id, level) },
                    onAddToCrawl = { barsViewModel.addToCrawl(bar.id) },
                    onOpenPlanner = { navController.navigate(Routes.CRAWL_PLANNER) },
                )
            }
        }

        composable(
            route = "${Routes.CRAWL_SUMMARY}/{${Routes.ARG_CRAWL_ID}}",
            arguments = listOf(navArgument(Routes.ARG_CRAWL_ID) { type = NavType.StringType }),
        ) { entry ->
            CrawlSummaryScreen(
                bars = bars,
                crawlBarIds = crawlBarIds,
                onBackToPlannerClicked = {
                    navController.popBackStack()
                }
            )
        }

        composable(Routes.CAMERA) {
            CameraScreen(
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.NOTIFICATIONS) {
            NotificationScreen(
                onBack = { navController.popBackStack() }
            )
        }
    }
}