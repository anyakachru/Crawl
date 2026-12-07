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
import androidx.compose.runtime.remember
import com.crawl.app.data.BarCategory
import com.crawl.app.data.metersFromBar
import com.crawl.app.data.rememberCurrentLocation
import com.crawl.app.ui.screens.BuildCrawlScreen
import com.crawl.app.data.dealsForBar
import com.crawl.app.data.socialsForBar
import com.crawl.app.ui.screens.BarDetailsScreen
import com.crawl.app.ui.screens.BrowseScreen
import com.crawl.app.ui.screens.CameraScreen
import com.crawl.app.ui.screens.MapScreen
import com.crawl.app.ui.screens.PastCrawlScreen
import com.crawl.app.ui.screens.CrawlPlannerScreen
import com.crawl.app.ui.screens.CrawlSummaryScreen
import com.crawl.app.ui.screens.HomeScreen
import com.crawl.app.ui.screens.FriendsScreen
import com.crawl.app.ui.screens.NotificationScreen
import com.crawl.app.ui.screens.ProfileScreen
import com.crawl.app.ui.screens.SavedCrawlsScreen
import com.crawl.app.ui.state.BarsViewModel
import com.crawl.app.ui.state.CrawlProgress
import androidx.navigation.NavGraph.Companion.findStartDestination
import com.crawl.app.ui.state.DealsViewModel
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import com.crawl.app.data.MockData
import com.crawl.app.ui.screens.LoginScreen
import com.crawl.app.ui.state.AuthViewModel
import com.crawl.app.ui.state.CrawlViewModel

// AI usage: I had AI help me build out some of these features (wiring the
// map's preview card actions and Track my crawl into the screen) and help me
// debug what was already here.
@Composable
fun CrawlNavHost(
    navController: NavHostController,
    barsViewModel: BarsViewModel,
    isDarkTheme: Boolean = true,
    onDarkThemeChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
    authViewModel: AuthViewModel = viewModel(),
) {
    val openBar: (String) -> Unit = { id -> navController.navigate(Routes.barDetails(id)) }

    val bars by barsViewModel.bars.collectAsStateWithLifecycle()
    val favoriteBarIds by barsViewModel.favoriteBarIds.collectAsStateWithLifecycle()
    val crawlBarIds by barsViewModel.crawlBarIds.collectAsStateWithLifecycle()
    val savedCrawls by barsViewModel.savedCrawls.collectAsStateWithLifecycle()
    val shareCheckIns by barsViewModel.shareCheckIns.collectAsStateWithLifecycle()
    val crawlStatus by barsViewModel.crawlStatus.collectAsStateWithLifecycle()
    val crawlHistory by barsViewModel.crawlHistory.collectAsStateWithLifecycle()

    val currentUser by authViewModel.currentUser.collectAsStateWithLifecycle()
    val startDestination = if (currentUser == null) Routes.LOGIN else Routes.HOME

    // Live deals from Firestore (published weekly by the LLM pipeline)
    val dealsViewModel: DealsViewModel = viewModel()
    val liveDeals by dealsViewModel.liveDeals.collectAsStateWithLifecycle()
    val barSocials by dealsViewModel.barSocials.collectAsStateWithLifecycle()

    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier,
    ) {
        composable(Routes.HOME) {
            HomeScreen(
                onBarClick = openBar,
                onCrawlClick = { id ->
                    barsViewModel.loadCrawl(id)
                    navController.navigate(Routes.crawlPlanner(id))
                },
                onStartCrawlClick = { navController.navigate(Routes.CRAWL_PLANNER) },
                onBuildCrawlClick = { navController.navigate(Routes.BUILD_CRAWL) },
                onOpenCamera = { navController.navigate(Routes.CAMERA) },
                onNotificationsClick = { navController.navigate(Routes.NOTIFICATIONS) },
                savedCrawls = savedCrawls,
                onSavedCrawlClick = { crawlId ->
                    barsViewModel.loadCrawl(crawlId)
                    navController.navigate(Routes.crawlPlanner(crawlId))
                },
                onSeeAllSavedCrawlsClick = {
                    navController.navigate(Routes.SAVED_CRAWLS)
                },
                loadPhotoUrl = barsViewModel::loadCoverPhotoUrl,
            )
        }

        composable(Routes.BUILD_CRAWL) {
            // Bars with a deal today count as "Happy Hour" even if we never tagged them.
            val barsWithDealsToday = remember(bars, liveDeals) {
                bars.filter { dealsForBar(it, liveDeals).isNotEmpty() }.map { it.id }.toSet()
            }
            BuildCrawlScreen(
                bars = bars,
                onBack = { navController.popBackStack() },
                onBarClick = openBar,
                onUseCrawl = { barIds ->
                    barsViewModel.replaceCrawl(barIds)
                    navController.navigate(Routes.CRAWL_PLANNER) {
                        popUpTo(Routes.HOME) // Back from the planner goes Home, not to the builder
                    }
                },
                vibesOf = { bar ->
                    bar.categories.toSet() + if (bar.id in barsWithDealsToday) setOf(BarCategory.HAPPY_HOUR) else emptySet()
                },
                hasCurrentCrawl = crawlBarIds.isNotEmpty(),
                loadPhotoUrl = barsViewModel::loadCoverPhotoUrl,
            )
        }

        composable(Routes.BROWSE) {
            BrowseScreen(
                bars = bars,
                onBarClick = openBar,
                liveDeals = liveDeals,
                favoriteBarIds = favoriteBarIds,
                onToggleFavorite = barsViewModel::toggleFavorite,
            )
        }

        composable(Routes.MAP) {
            MapScreen(
                bars = bars,
                onBarClick = openBar,
                showGoogleMap = barsViewModel.isUsingLiveData,
                crawlBars = crawlBarIds.mapNotNull { id -> bars.find { it.id == id } ?: com.crawl.app.data.MockData.getBar(id) },
                onOpenPlanner = { navController.navigate(Routes.CRAWL_PLANNER) },
                onAddToCrawl = barsViewModel::addToCrawl,
                onRemoveFromCrawl = barsViewModel::removeFromCrawl,
                loadPhotoUrl = barsViewModel::loadCoverPhotoUrl,
                favoriteBarIds = favoriteBarIds,
                onToggleFavorite = barsViewModel::toggleFavorite,
                isDarkTheme = isDarkTheme,
                crawlStatus = crawlStatus,
                onStartCrawl = barsViewModel::requestStartCrawl,
                onConfirmStart = barsViewModel::startCrawl,
                onNextStop = barsViewModel::nextStop,
                onEndCrawl = barsViewModel::endCrawl,
                onBackToHome = {
                    barsViewModel.dismissCompletedCrawl()
                    navController.navigate(Routes.HOME) {
                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                    }
                },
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
            val context = LocalContext.current
            val crawlViewModel: CrawlViewModel = viewModel()
            val crawlMemories by crawlViewModel.crawlMemories.collectAsStateWithLifecycle()

            androidx.compose.runtime.LaunchedEffect(crawlId) {
                if (!crawlId.isNullOrBlank()) {
                    barsViewModel.loadCrawl(crawlId)
                }
            }
            val activeCrawl = androidx.compose.runtime.remember(crawlId, savedCrawls) {
                if (crawlId.isNullOrBlank()) null
                else savedCrawls.find { it.id == crawlId } ?: MockData.getCrawl(crawlId)
            }

            LaunchedEffect(activeCrawl?.id, currentUser?.uid) {
                val activeId = activeCrawl?.id
                if (!activeId.isNullOrBlank()) {
                    crawlViewModel.loadMemories(context, activeId)
                } else {
                    crawlViewModel.clearMemories()
                }
            }

            CrawlPlannerScreen(
                bars = bars,
                crawlBarIds = crawlBarIds,
                activeCrawl = activeCrawl,
                crawlMemories = crawlMemories,
                onAddBar = { barId: String -> barsViewModel.addToCrawl(barId) },
                onRemoveBar = { barId: String -> barsViewModel.removeFromCrawl(barId) },
                onMoveStop = { from: Int, to: Int -> barsViewModel.moveCrawlStop(from, to) },
                onSaveCrawl = { name: String, existingId: String? -> barsViewModel.saveCrawl(name, existingCrawlId = existingId) },
                isCrawlStarted = crawlStatus == CrawlProgress.HeadingToFirstStop || crawlStatus is CrawlProgress.Active,
                onStartCrawl = {
                    // Map checks GPS: starts at the first bar, otherwise shows directions to it.
                    if (crawlStatus !is CrawlProgress.Active && crawlStatus != CrawlProgress.HeadingToFirstStop) {
                        barsViewModel.requestStartCrawl()
                    }
                    navController.navigate(Routes.MAP) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                onViewSummaryClicked = {
                    navController.navigate(
                        Routes.crawlSummary(crawlId ?: activeCrawl?.id ?: "current")
                    )
                },
                onAddPhotoClicked = { targetCrawlId ->
                    navController.navigate(Routes.camera(targetCrawlId))
                },
                onClearCrawl = {
                    barsViewModel.clearCrawl()
                    navController.navigate(Routes.CRAWL_PLANNER)
                }
            )
        }

        composable(Routes.PROFILE) {
            ProfileScreen(
                onNotificationsClick = { navController.navigate(Routes.NOTIFICATIONS) },
                onFriendsClick = { navController.navigate(Routes.FRIENDS) },
                onCameraClick = { navController.navigate(Routes.CAMERA) },
                onLoginClick = { navController.navigate(Routes.LOGIN) },
                favoriteBars = bars.filter { it.id in favoriteBarIds },
                crawlHistory = crawlHistory,
                onCrawlHistoryClick = { crawlId -> navController.navigate(Routes.pastCrawl(crawlId)) },
                loadPhotoUrl = barsViewModel::loadCoverPhotoUrl,
                isDarkTheme = isDarkTheme,
                onDarkThemeChange = onDarkThemeChange,
                shareCheckIns = shareCheckIns == true,
                onShareCheckInsChange = barsViewModel::setShareCheckIns,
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
                onDeleteCrawl = barsViewModel::deleteCrawl,
                onBack = { navController.popBackStack() },
                loadPhotoUrl = barsViewModel::loadCoverPhotoUrl,
            )
        }

        composable(
            route = "${Routes.PAST_CRAWL}/{${Routes.ARG_CRAWL_ID}}",
            arguments = listOf(navArgument(Routes.ARG_CRAWL_ID) { type = NavType.StringType }),
        ) { entry ->
            val crawlId = entry.arguments?.getString(Routes.ARG_CRAWL_ID).orEmpty()
            val crawl = crawlHistory.find { it.id == crawlId }
            if (crawl == null) {
                Text(
                    text = "Sorry, we couldn't find that crawl.",
                    modifier = Modifier.fillMaxSize().wrapContentSize(),
                )
            } else {
                PastCrawlScreen(
                    crawl = crawl,
                    bars = bars,
                    loadPhotoUrl = barsViewModel::loadCoverPhotoUrl,
                    onBarClick = openBar,
                    onBack = { navController.popBackStack() },
                )
            }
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
                // Live GPS while this screen is open, so Report Crowd only works at the bar.
                val here = rememberCurrentLocation(enabled = true)
                BarDetailsScreen(
                    bar = bar,
                    metersAway = here?.let { metersFromBar(it.latitude, it.longitude, bar) },
                    isFavorite = bar.id in favoriteBarIds,
                    photoUrls = photoUrls,
                    deals = dealsForBar(bar, liveDeals),
                    socials = socialsForBar(bar, barSocials),
                    onBack = { navController.popBackStack() },
                    onToggleFavorite = { barsViewModel.toggleFavorite(bar.id) },
                    onReportCrowd = { level ->
                        here?.let { barsViewModel.reportCrowd(bar.id, level, it.latitude, it.longitude) }
                    },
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

        composable(
            route = "${Routes.CAMERA}?${Routes.ARG_CRAWL_ID}={${Routes.ARG_CRAWL_ID}}",
            arguments = listOf(
                navArgument(Routes.ARG_CRAWL_ID) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                }
            ),
        ) { entry ->
            val crawlId = entry.arguments?.getString(Routes.ARG_CRAWL_ID)
            val context = LocalContext.current
            val crawlViewModel: CrawlViewModel = viewModel()
            CameraScreen(
                crawlId = crawlId,
                onBack = { navController.popBackStack() },
                onSaveMemoryPhoto = { tempUri, onComplete ->
                    if (!crawlId.isNullOrBlank()) {
                        crawlViewModel.saveMemoryPhoto(context, crawlId, tempUri, onComplete)
                    } else {
                        onComplete(false)
                    }
                }
            )
        }

        composable(Routes.NOTIFICATIONS) {
            NotificationScreen(
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.FRIENDS) {
            FriendsScreen(
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.LOGIN) {
            LoginScreen(
                onLoginSuccess = {
                    if (!navController.popBackStack()) {
                        navController.navigate(Routes.HOME) {
                            popUpTo(Routes.LOGIN) { inclusive = true }
                        }
                    }
                },
                onContinueAsGuest = {
                    if (!navController.popBackStack()) {
                        navController.navigate(Routes.HOME) {
                            popUpTo(Routes.LOGIN) { inclusive = true }
                        }
                    }
                }
            )
        }
    }
}