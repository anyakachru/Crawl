package com.crawl.app.ui.components

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.rememberNavController
import com.crawl.app.data.hasLocationPermission
import com.crawl.app.ui.navigation.CrawlBottomBar
import com.crawl.app.ui.navigation.CrawlNavHost
import com.crawl.app.ui.state.BarsViewModel

// AI usage: I had AI help me build out some of these features (asking for
// location on launch) and help me debug what was already here.
@Composable
fun CrawlApp(
    isDarkTheme: Boolean = true,
    onDarkThemeChange: (Boolean) -> Unit = {}
) {
    val navController = rememberNavController()

    // One shared BarsViewModel for every screen, so favorites and crowd
    // reports stay in sync across Home, Map, Bar Details, and Profile.
    val barsViewModel: BarsViewModel = viewModel()

    // Ask for location once, so the bar list shows bars near the user and the
    // Map can show where you are. If they say no, the app shows downtown Madison bars.
    AskForLocationPermission(onGranted = barsViewModel::refreshBars)

    Scaffold(
        bottomBar = { CrawlBottomBar(navController) },
    ) { innerPadding ->
        // Lets any bar image in the app show the bar's real photo (see BarImagePlaceholder).
        CompositionLocalProvider(LocalBarPhotoLoader provides barsViewModel::loadCoverPhotoUrl) {
            CrawlNavHost(
                navController = navController,
                barsViewModel = barsViewModel,
                isDarkTheme = isDarkTheme,
                onDarkThemeChange = onDarkThemeChange,
                modifier = Modifier.padding(innerPadding)
            )
        }
    }
}

/*
 * Asks the user for their location once, when the app opens.
 *  - Already allowed -> nothing happens (the bar list already used it).
 *  - User taps Allow -> onGranted() runs, so the bar list reloads nearby.
 *    (MapScreen checks the permission itself for the blue dot / "Track my crawl".)
 *  - User taps Don't allow -> nothing happens; the app shows downtown Madison bars.
 */
@Composable
private fun AskForLocationPermission(onGranted: () -> Unit) {
    val context = LocalContext.current
    val currentOnGranted = rememberUpdatedState(onGranted)

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { answers ->
        // "Approximate" or "Precise": either one is enough to find nearby bars
        if (answers.values.any { it }) currentOnGranted.value()
    }

    LaunchedEffect(Unit) {
        if (!hasLocationPermission(context)) {
            launcher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
        }
    }
}