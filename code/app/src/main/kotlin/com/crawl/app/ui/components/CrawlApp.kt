package com.crawl.app.ui.components

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.rememberNavController
import com.crawl.app.data.hasLocationPermission
import com.crawl.app.data.rememberCurrentLocation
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
    AskForLocationPermission(onGranted = { barsViewModel.refreshBars() })

    // Automatic check-ins (BarPresence.kt): ask once, then feed GPS to the
    // view model while the app is on screen. Never runs in the background.
    val shareCheckIns by barsViewModel.shareCheckIns.collectAsState()
    if (shareCheckIns == null) {
        CheckInConsentDialog(onAnswer = barsViewModel::setShareCheckIns)
    }
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val appOnScreen = lifecycleState.isAtLeast(Lifecycle.State.STARTED)
    // Used to reload bars when the user is far from them; check-ins only happen if sharing is on.
    val location = rememberCurrentLocation(enabled = appOnScreen)
    LaunchedEffect(location) {
        location?.let { barsViewModel.onUserLocation(it.latitude, it.longitude) }
    }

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
/*
 * Asked once on first launch. The answer is saved, and the user can change it
 * any time with the "Share Bar Check-ins" switch on the Profile screen.
 * Keep this text in line with what the Terms of Service / Privacy Policy say.
 */
@Composable
private fun CheckInConsentDialog(onAnswer: (Boolean) -> Unit) {
    AlertDialog(
        onDismissRequest = { }, // must pick one
        title = { Text("Help show how busy bars are?") },
        text = {
            Text(
                "While Crawl is open, it can notice when you're at a bar and anonymously " +
                    "add you to that bar's crowd count. Only the bar is shared, never your " +
                    "exact location, and you're removed when you leave. You can turn this " +
                    "off any time in Profile settings."
            )
        },
        confirmButton = { TextButton(onClick = { onAnswer(true) }) { Text("Share") } },
        dismissButton = { TextButton(onClick = { onAnswer(false) }) { Text("No thanks") } },
    )
}
