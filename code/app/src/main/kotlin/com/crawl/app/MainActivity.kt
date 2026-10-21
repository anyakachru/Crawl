package com.crawl.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.crawl.app.data.MockData
import com.crawl.app.ui.screens.BrowseScreen
import com.crawl.app.ui.screens.HomeScreen
import com.crawl.app.ui.screens.ProfileScreen

/*
 * MainActivity — app entry point, NavHost, and bottom navigation (AC-01, AC-02).
 *
 * Routes:
 *   Bottom tabs:  home, browse, map, crawl_planner, profile
 *   Detail pages: bar_details/{barId}, crawl_summary/{crawlId}
 *   crawl_planner also accepts an optional ?crawlId=... to open an existing crawl.
 *
 * Screens not built yet use PlaceholderScreen. When a teammate finishes their
 * screen, replace the PlaceholderScreen call in the matching composable(...)
 * block below with their real composable.
 *
 * Requires in app/build.gradle(.kts):
 *   implementation("androidx.navigation:navigation-compose:<version>")
 *   implementation("androidx.compose.material:material-icons-core")  // usually included already
 */

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            // TODO: swap MaterialTheme for the theme in Theme.kt (e.g. CrawlTheme { ... })
            MaterialTheme {
                CrawlApp()
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Routes
// ---------------------------------------------------------------------------

object Routes {
    const val HOME = "home"
    const val BROWSE = "browse"
    const val MAP = "map"
    const val CRAWL_PLANNER = "crawl_planner"
    const val PROFILE = "profile"
    const val BAR_DETAILS = "bar_details"
    const val CRAWL_SUMMARY = "crawl_summary"

    const val ARG_BAR_ID = "barId"
    const val ARG_CRAWL_ID = "crawlId"

    fun barDetails(barId: String) = "$BAR_DETAILS/$barId"
    fun crawlSummary(crawlId: String) = "$CRAWL_SUMMARY/$crawlId"
    fun crawlPlanner(crawlId: String? = null) =
        if (crawlId == null) CRAWL_PLANNER else "$CRAWL_PLANNER?$ARG_CRAWL_ID=$crawlId"
}

private data class BottomTab(val route: String, val label: String, val icon: ImageVector)

private val bottomTabs = listOf(
    BottomTab(Routes.HOME, "Home", Icons.Filled.Home),
    BottomTab(Routes.BROWSE, "Browse", Icons.Filled.Search),
    BottomTab(Routes.MAP, "Map", Icons.Filled.Place),
    BottomTab(Routes.CRAWL_PLANNER, "Crawl", Icons.AutoMirrored.Filled.List),
    BottomTab(Routes.PROFILE, "Profile", Icons.Filled.Person),
)

// ---------------------------------------------------------------------------
// App shell
// ---------------------------------------------------------------------------

@Composable
fun CrawlApp() {
    val navController = rememberNavController()

    Scaffold(
        bottomBar = { CrawlBottomBar(navController) },
    ) { innerPadding ->
        CrawlNavHost(navController, Modifier.padding(innerPadding))
    }
}

@Composable
private fun CrawlBottomBar(navController: NavHostController) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    NavigationBar {
        bottomTabs.forEach { tab ->
            // Match on route prefix so "crawl_planner?crawlId=..." still highlights the Crawl tab.
            val selected = currentDestination?.hierarchy?.any {
                it.route?.substringBefore("?") == tab.route
            } == true

            NavigationBarItem(
                selected = selected,
                onClick = {
                    navController.navigate(tab.route) {
                        // Standard bottom-nav behavior: one copy of each tab, state restored.
                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                icon = { Icon(tab.icon, contentDescription = tab.label) },
                label = { Text(tab.label) },
            )
        }
    }
}

@Composable
private fun CrawlNavHost(navController: NavHostController, modifier: Modifier = Modifier) {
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
            PlaceholderScreen(
                title = "Map",
                note = "Kamron — AC-07",
                actionLabel = "Open ${MockData.bars.first().name}",
                onAction = { openBar(MockData.bars.first().id) },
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
            val crawl = crawlId?.let { MockData.getCrawl(it) }
            // TODO (Anya): replace with CrawlPlannerScreen(crawlId = crawlId, ...)
            PlaceholderScreen(
                title = "Crawl Planner",
                note = "Anya — AC-10\n" + (crawl?.name ?: "New crawl"),
                actionLabel = "View a past crawl summary",
                onAction = { navController.navigate(Routes.crawlSummary("c4")) },
            )
        }

        composable(Routes.PROFILE) {
            // TODO (Nishka): replace with ProfileScreen(onBarClick = openBar, ...)
            ProfileScreen(
                onSavedCrawlClick = { crawlId ->
                    // navigation can be connected later
                },
                onFavoriteBarClick = { barId ->
                    // navigation can be connected later
                }
            )
        }

        composable(
            route = "${Routes.BAR_DETAILS}/{${Routes.ARG_BAR_ID}}",
            arguments = listOf(navArgument(Routes.ARG_BAR_ID) { type = NavType.StringType }),
        ) { entry ->
            val barId = entry.arguments?.getString(Routes.ARG_BAR_ID).orEmpty()
            val bar = MockData.getBar(barId)
            // TODO (Kamron): replace with BarDetailsScreen(barId = barId, onBack = { navController.popBackStack() })
            PlaceholderScreen(
                title = bar?.name ?: "Bar not found",
                note = "Bar Details — Kamron, AC-08",
                actionLabel = "Back",
                onAction = { navController.popBackStack() },
            )
        }

        composable(
            route = "${Routes.CRAWL_SUMMARY}/{${Routes.ARG_CRAWL_ID}}",
            arguments = listOf(navArgument(Routes.ARG_CRAWL_ID) { type = NavType.StringType }),
        ) { entry ->
            val crawlId = entry.arguments?.getString(Routes.ARG_CRAWL_ID).orEmpty()
            val crawl = MockData.getCrawl(crawlId)
            // TODO (Anya): replace with CrawlSummaryScreen(crawlId = crawlId, onBack = { navController.popBackStack() })
            PlaceholderScreen(
                title = "Crawl Summary",
                note = "Anya — AC-11\n" + (crawl?.let { "${it.name} · \$${it.totalCost} total" } ?: "Crawl not found"),
                actionLabel = "Back",
                onAction = { navController.popBackStack() },
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Temporary placeholder until each teammate's screen is merged
// ---------------------------------------------------------------------------

@Composable
private fun PlaceholderScreen(
    title: String,
    note: String,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(
            note,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (actionLabel != null) {
            Button(onClick = onAction) { Text(actionLabel) }
        }
    }
}