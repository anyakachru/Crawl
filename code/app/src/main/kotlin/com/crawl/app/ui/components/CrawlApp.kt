package com.crawl.app.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.rememberNavController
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

    RequestLocationOnLaunch()

    Scaffold(
        bottomBar = { CrawlBottomBar(navController) },
    ) { innerPadding ->
        CrawlNavHost(
            navController = navController,
            barsViewModel = barsViewModel,
            isDarkTheme = isDarkTheme,
            onDarkThemeChange = onDarkThemeChange,
            modifier = Modifier.padding(innerPadding)
        )
    }
}

/**
 * Asks for location once when the app opens, so the Map can show where you
 * are (and "Track my crawl" works) without prompting again later.
 * If the user says no, the app still works; the map just has no blue dot.
 */
@Composable
private fun RequestLocationOnLaunch() {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { /* MapScreen checks the permission itself when it's shown */ }

    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            launcher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
        }
    }
}
