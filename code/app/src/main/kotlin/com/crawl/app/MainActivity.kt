package com.crawl.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.crawl.app.ui.components.CrawlApp
import com.crawl.app.ui.theme.CrawlTheme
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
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
import com.crawl.app.ui.screens.ProfileScreen
import com.crawl.app.ui.state.ThemeViewModel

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
            val themeViewModel: ThemeViewModel = viewModel()
            val isDarkTheme by themeViewModel.isDarkTheme.collectAsStateWithLifecycle()

            CrawlTheme(darkTheme = isDarkTheme) {
                CrawlApp(
                    isDarkTheme = isDarkTheme,
                    onDarkThemeChange = { themeViewModel.setDarkTheme(it) }
                )
            }
        }
    }
}
