package com.crawl.app.ui.screens

import android.Manifest
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.crawl.app.ui.state.MapScreenViewModel
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.crawl.app.data.Bar
import com.crawl.app.data.distanceMeters
import com.crawl.app.data.hasLocationPermission
import com.crawl.app.data.rememberCurrentLocation
import com.crawl.app.ui.state.CompletedCrawl
import com.crawl.app.ui.state.CrawlProgress
import com.crawl.app.data.MockData
import com.crawl.app.data.WalkingRoute
import com.crawl.app.data.WalkingRouteClient
import com.crawl.app.ui.components.BarImagePlaceholder
import com.crawl.app.ui.components.CrowdBadge
import com.crawl.app.ui.components.RatingRow
import com.crawl.app.ui.components.crowdPinColor
import com.crawl.app.ui.components.crowdPinLabel
import com.crawl.app.ui.components.priceString
import com.cs407.crawl.BuildConfig
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.android.gms.maps.model.MapStyleOptions
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.MarkerComposable
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberCameraPositionState
import kotlinx.coroutines.launch

/*
 * MapScreen  (AC-07, AC-16, issues #43 and #44)
 *
 * Shows a pin for every bar: a dot colored by crowd level. The bar's name
 * only shows when you zoom in close (or on the pin you tapped). Tapping a pin
 * opens a preview card with a photo and an "Add to crawl" button; tapping the
 * card opens Bar Details. Tapping empty map space closes the card.
 *
 * The Google map is styled so Google's own places (stadiums, stores, bus
 * stops...) are hidden. Only streets, water, and our bars are shown. The map's
 * colors follow the app's light/dark toggle.
 *
 * Adding bars only plans a crawl. "Start crawl" (here or on the Crawl
 * Planner) checks GPS: if you're at the first bar the crawl starts, otherwise
 * the map shows walking directions to it and starts the crawl when you arrive.
 *
 * "My Crawl" mode (shown once the crawl has stops) hides every other bar,
 * numbers the stops in order, draws the real walking path between them
 * (Google Routes API, see WalkingRoutes.kt), and shows your location.
 * Location permission is asked for once at app launch (CrawlApp.kt).
 *
 * With a MAPS_API_KEY we draw a real Google Map. Without one, we draw a
 * simple stand-in map (StandInMap below) so the screen still works.
 *
 * AI usage: I had AI help me build out some of these map features (pins,
 * zoom buttons, preview card, Track my crawl) and help me debug the code
 * that was already here.
 */

private val MADISON_CENTER = LatLng(43.0745, -89.3940)

/** How close (meters) you need to be to the first bar for the crawl to start. */
private const val ARRIVAL_RADIUS_METERS = 50.0

/** Directions to the first bar are only re-fetched after you move this far (Routes is billed per call). */
private const val DIRECTIONS_REFRESH_METERS = 100.0

/** Pin outline color in dark mode (light mode uses white). */
private val PIN_OUTLINE_DARK = Color(0xFF4A4A4A)

/** Pins are plain dots; bar names only appear once you've zoomed in this close. */
private const val LABEL_MIN_ZOOM = 17.5f

/**
 * Hides Google's points of interest (e.g. Kohl Center, shops, parks' labels),
 * transit, and neighborhood names. Streets and water stay so you can find your way.
 * Used by both the light and dark map styles below.
 */
private const val HIDE_CLUTTER_RULES = """
  { "featureType": "poi", "stylers": [ { "visibility": "off" } ] },
  { "featureType": "transit", "stylers": [ { "visibility": "off" } ] },
  { "featureType": "administrative.neighborhood", "stylers": [ { "visibility": "off" } ] },
  { "featureType": "administrative.land_parcel", "stylers": [ { "visibility": "off" } ] },
  { "featureType": "road", "elementType": "labels.icon", "stylers": [ { "visibility": "off" } ] }
"""

/** Light mode: Google's normal colors, minus the clutter. */
private const val LIGHT_MAP_STYLE = "[$HIDE_CLUTTER_RULES]"

/**
 * Dark mode: the app's dark palette (espresso / walnut / taupe, see Color.kt)
 * so the map matches the rest of the app, minus the clutter.
 */
private const val DARK_MAP_STYLE = """[
  { "elementType": "geometry", "stylers": [ { "color": "#24201e" } ] },
  { "elementType": "labels.text.fill", "stylers": [ { "color": "#a39b8b" } ] },
  { "elementType": "labels.text.stroke", "stylers": [ { "color": "#161413" } ] },
  { "featureType": "landscape.man_made", "elementType": "geometry", "stylers": [ { "color": "#2c2724" } ] },
  { "featureType": "road", "elementType": "geometry", "stylers": [ { "color": "#3a3431" } ] },
  { "featureType": "road", "elementType": "geometry.stroke", "stylers": [ { "color": "#161413" } ] },
  { "featureType": "road.arterial", "elementType": "geometry", "stylers": [ { "color": "#453e3a" } ] },
  { "featureType": "road.highway", "elementType": "geometry", "stylers": [ { "color": "#5a4f48" } ] },
  { "featureType": "road", "elementType": "labels.text.fill", "stylers": [ { "color": "#a39b8b" } ] },
  { "featureType": "water", "elementType": "geometry", "stylers": [ { "color": "#1e3a4c" } ] },
  { "featureType": "water", "elementType": "labels.text.fill", "stylers": [ { "color": "#6f8796" } ] },
  $HIDE_CLUTTER_RULES
]"""

@Composable
fun MapScreen(
    bars: List<Bar>,
    onBarClick: (barId: String) -> Unit,
    showGoogleMap: Boolean,
    modifier: Modifier = Modifier,
    crawlBars: List<Bar> = emptyList(),
    onOpenPlanner: () -> Unit = {},
    onAddToCrawl: (barId: String) -> Unit = {},
    onRemoveFromCrawl: (barId: String) -> Unit = {},
    loadPhotoUrl: suspend (barId: String) -> String? = { null },
    favoriteBarIds: Set<String> = emptySet(),
    onToggleFavorite: (barId: String) -> Unit = {},
    isDarkTheme: Boolean = true,
    crawlStatus: CrawlProgress = CrawlProgress.Planning,
    onStartCrawl: () -> Unit = {},
    onConfirmStart: () -> Unit = {},
    onNextStop: () -> Unit = {},
    onEndCrawl: () -> Unit = {},
    onBackToHome: () -> Unit = {},
    mapScreenViewModel: MapScreenViewModel = viewModel(),
) {
    val context = LocalContext.current
    val uiState by mapScreenViewModel.uiState.collectAsState()
    val selectedBarId = uiState.selectedBarId
    val myCrawlMode = uiState.myCrawlMode
    val directionsFrom = uiState.directionsFrom

    val crawlStarted = (crawlStatus == CrawlProgress.HeadingToFirstStop || crawlStatus is CrawlProgress.Active) &&
        crawlBars.isNotEmpty()
    // A started crawl (from here or the Planner) always shows the crawl view.
    val showingCrawl = (myCrawlMode || crawlStarted) && crawlBars.isNotEmpty()
    val headingToFirstStop = crawlStatus == CrawlProgress.HeadingToFirstStop && crawlBars.isNotEmpty()
    val activeStop = (crawlStatus as? CrawlProgress.Active)?.currentStop

    // Location is requested once at app launch (CrawlApp.kt). If it was denied,
    // "Start crawl" offers to ask again.
    var locationGranted by remember { mutableStateOf(hasLocationPermission(context)) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { answers -> locationGranted = answers.values.any { it } || hasLocationPermission(context) }

    // Where the map opens: you (if location is allowed), otherwise the closest bar
    val whereYouAre = rememberCurrentLocation(enabled = locationGranted)

    // --- Live GPS, only while a crawl is started ---
    val myLocation = rememberCurrentLocation(enabled = crawlStarted && locationGranted)
    val firstBar = crawlBars.firstOrNull()

    // Start the crawl once you're at the first bar.
    LaunchedEffect(headingToFirstStop, myLocation, firstBar?.id) {
        val here = myLocation ?: return@LaunchedEffect
        val bar = firstBar ?: return@LaunchedEffect
        if (headingToFirstStop &&
            distanceMeters(here.latitude, here.longitude, bar.latitude, bar.longitude) <= ARRIVAL_RADIUS_METERS
        ) {
            onConfirmStart()
        }
    }

    // Walking directions from you to the first bar (re-fetched only after you move ~100 m).
    LaunchedEffect(headingToFirstStop, myLocation) {
        val here = myLocation
        if (!headingToFirstStop || here == null) return@LaunchedEffect
        val last = directionsFrom
        if (last == null ||
            distanceMeters(last.latitude, last.longitude, here.latitude, here.longitude) > DIRECTIONS_REFRESH_METERS
        ) {
            mapScreenViewModel.setDirectionsFrom(here)
        }
    }
    LaunchedEffect(headingToFirstStop) { if (!headingToFirstStop) mapScreenViewModel.setDirectionsFrom(null) }

    // --- Walking route through the crawl stops ---
    val routeClient = remember { WalkingRouteClient(context, BuildConfig.MAPS_API_KEY) }
    val stopPoints = crawlBars.map { LatLng(it.latitude, it.longitude) }
    val routeState by produceState<RouteState>(RouteState.Idle, showingCrawl, showGoogleMap, stopPoints) {
        value = when {
            !showingCrawl || !showGoogleMap -> RouteState.Idle
            stopPoints.size < 2 -> RouteState.Idle
            else -> {
                value = RouteState.Loading
                routeClient.walkingRoute(stopPoints)?.let { RouteState.Ready(it) } ?: RouteState.Failed
            }
        }
    }

    val directionsState by produceState<RouteState>(RouteState.Idle, headingToFirstStop, directionsFrom, firstBar?.id, showGoogleMap) {
        val from = directionsFrom
        val bar = firstBar
        value = when {
            !headingToFirstStop || !showGoogleMap || from == null || bar == null -> RouteState.Idle
            else -> {
                value = RouteState.Loading
                routeClient.walkingRoute(listOf(from, LatLng(bar.latitude, bar.longitude)))
                    ?.let { RouteState.Ready(it) } ?: RouteState.Failed
            }
        }
    }

    val visibleBars = if (showingCrawl) crawlBars else bars
    val selectedBar = visibleBars.find { it.id == selectedBarId }
    val stopNumbers: Map<String, Int> =
        if (showingCrawl) crawlBars.mapIndexed { i, bar -> bar.id to i + 1 }.toMap() else emptyMap()

    Box(modifier = modifier.fillMaxSize()) {
        if (showGoogleMap) {
            GoogleBarMap(
                bars = visibleBars,
                selectedBarId = selectedBarId,
                stopNumbers = stopNumbers,
                // Heading to bar 1: directions from you. Otherwise: the route between stops.
                routePath = ((if (headingToFirstStop) directionsState else routeState) as? RouteState.Ready)
                    ?.route?.path.orEmpty(),
                currentStopBarId = activeStop?.let { crawlBars.getOrNull(it)?.id },
                showMyLocation = locationGranted,
                userLocation = whereYouAre,
                isDarkTheme = isDarkTheme,
                onPinClick = { barId -> mapScreenViewModel.selectBar(barId) },
                onMapClick = { mapScreenViewModel.selectBar(null) },
            )
        } else {
            StandInMap(
                bars = visibleBars,
                selectedBarId = selectedBarId,
                stopNumbers = stopNumbers,
                currentStopBarId = activeStop?.let { crawlBars.getOrNull(it)?.id },
                isDarkTheme = isDarkTheme,
                onPinClick = { barId -> mapScreenViewModel.selectBar(barId) },
                onMapClick = { mapScreenViewModel.selectBar(null) },
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val completed = crawlStatus as? CrawlProgress.Completed
            if (completed != null) {
                CrawlCompleteCard(crawl = completed.crawl, onBackToHome = onBackToHome)
            } else if (showingCrawl) {
                CrawlPanel(
                    crawlBars = crawlBars,
                    status = crawlStatus,
                    routeState = routeState,
                    directionsState = directionsState,
                    isPreviewMap = !showGoogleMap,
                    locationGranted = locationGranted,
                    hasLocationFix = myLocation != null,
                    onEdit = onOpenPlanner,
                    onStart = {
                        if (!locationGranted) {
                            permissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION,
                                ),
                            )
                        }
                        onStartCrawl()
                    },
                    onAskForLocation = {
                        permissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION,
                            ),
                        )
                    },
                    onNextStop = onNextStop,
                    onEndCrawl = onEndCrawl,
                )
            } else {
                MapHeader(barCount = bars.size, isPreviewMap = !showGoogleMap)
            }

            // Preview toggle; hidden once a crawl is started ("End crawl" is the way out).
            if (crawlBars.isNotEmpty() && !crawlStarted) {
                Spacer(Modifier.height(8.dp))
                FilterChip(
                    selected = showingCrawl,
                    onClick = {
                        mapScreenViewModel.toggleMyCrawlMode()
                        mapScreenViewModel.selectBar(null)
                    },
                    label = { Text(if (showingCrawl) "Show all bars" else "View my crawl (${crawlBars.size})") },
                    leadingIcon = {
                        Icon(
                            Icons.AutoMirrored.Filled.DirectionsWalk,
                            contentDescription = null,
                            modifier = Modifier.size(FilterChipDefaults.IconSize),
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.95f),
                    ),
                )
            }
        }

        if (selectedBar != null) {
            val stopNumber = stopNumbers[selectedBar.id]
            val photoUrl by produceState<String?>(null, selectedBar.id) {
                value = loadPhotoUrl(selectedBar.id)
            }
            val inCrawl = crawlBars.any { it.id == selectedBar.id }
            BarPreviewCard(
                bar = selectedBar,
                photoUrl = photoUrl,
                isFavorite = selectedBar.id in favoriteBarIds,
                onToggleFavorite = { onToggleFavorite(selectedBar.id) },
                inCrawl = inCrawl,
                onToggleCrawl = {
                    if (inCrawl) onRemoveFromCrawl(selectedBar.id) else onAddToCrawl(selectedBar.id)
                },
                stopLabel = stopNumber?.let { n ->
                    crawlStopLabel(n, crawlBars, (routeState as? RouteState.Ready)?.route)
                },
                onClick = { onBarClick(selectedBar.id) },
                onClose = { mapScreenViewModel.selectBar(null) },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp),
            )
        }
    }
}

private sealed interface RouteState {
    data object Idle : RouteState
    data object Loading : RouteState
    data object Failed : RouteState
    data class Ready(val route: WalkingRoute) : RouteState
}

/** "Stop 2 of 4 · 6 min walk to Kollege Klub" */
private fun crawlStopLabel(stopNumber: Int, crawlBars: List<Bar>, route: WalkingRoute?): String {
    val base = "Stop $stopNumber of ${crawlBars.size}"
    val next = crawlBars.getOrNull(stopNumber) ?: return "$base · last stop"
    val minutes = route?.legMinutes?.getOrNull(stopNumber - 1)
    return if (minutes != null) "$base · $minutes min walk to ${next.name}" else "$base · next: ${next.name}"
}

// ---------------------------------------------------------------------------
// Real Google Map
// ---------------------------------------------------------------------------

@Composable
private fun GoogleBarMap(
    bars: List<Bar>,
    selectedBarId: String?,
    stopNumbers: Map<String, Int>,
    routePath: List<LatLng>,
    currentStopBarId: String?,
    showMyLocation: Boolean,
    isDarkTheme: Boolean,
    onPinClick: (barId: String) -> Unit,
    onMapClick: () -> Unit,
    userLocation: LatLng? = null,
) {
    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(MADISON_CENTER, 15f)
    }
    val crawlMode = stopNumbers.isNotEmpty()

    // Open on the user, not Madison. Until we know where they are, use the closest bar (the list is
    // sorted by distance from them). Only once per visit, so it never fights the user's panning.
    var centeredOnUser by rememberSaveable { mutableStateOf(false) }
    val closestBar = bars.firstOrNull()?.let { LatLng(it.latitude, it.longitude) }
    LaunchedEffect(userLocation, closestBar, crawlMode) {
        if (crawlMode || centeredOnUser) return@LaunchedEffect
        val target = userLocation ?: closestBar ?: return@LaunchedEffect
        cameraPositionState.position = CameraPosition.fromLatLngZoom(target, 15f)
        if (userLocation != null) centeredOnUser = true
    }
    val showLabels = crawlMode || cameraPositionState.position.zoom >= LABEL_MIN_ZOOM

    // Zoom to fit the crawl when My Crawl mode turns on, its stops change, or new directions load.
    LaunchedEffect(crawlMode, bars, routePath) {
        if (!crawlMode || bars.isEmpty()) return@LaunchedEffect
        val builder = LatLngBounds.builder()
        bars.forEach { builder.include(LatLng(it.latitude, it.longitude)) }
        routePath.forEach { builder.include(it) }
        try {
            cameraPositionState.animate(CameraUpdateFactory.newLatLngBounds(builder.build(), 200))
        } catch (e: IllegalStateException) {
            // Map not laid out yet; keep the current camera.
        }
    }

    // Follows the app's light/dark toggle (Profile > settings).
    val mapProperties = remember(showMyLocation, isDarkTheme) {
        MapProperties(
            mapStyleOptions = MapStyleOptions(if (isDarkTheme) DARK_MAP_STYLE else LIGHT_MAP_STYLE),
            isMyLocationEnabled = showMyLocation,
        )
    }

    Box(Modifier.fillMaxSize()) {
        GoogleMap(
            modifier = Modifier.fillMaxSize(),
            cameraPositionState = cameraPositionState,
            properties = mapProperties,
            uiSettings = MapUiSettings(
                zoomControlsEnabled = false,
                mapToolbarEnabled = false,
                myLocationButtonEnabled = showMyLocation,
            ),
            onMapClick = { onMapClick() },
        ) {
            if (routePath.size >= 2) {
                Polyline(
                    points = routePath,
                    color = MaterialTheme.colorScheme.primary,
                    width = 14f,
                )
            }

            bars.forEach { bar ->
                key(bar.id) {
                    val position = LatLng(bar.latitude, bar.longitude)
                    // The bar you're at during a running crawl is drawn bigger, like a selected pin.
                    val isSelected = bar.id == selectedBarId || bar.id == currentStopBarId
                    val stopNumber = stopNumbers[bar.id]
                    MarkerComposable(
                        bar.id, isSelected, bar.crowdLevel, bar.hasCrowdData, stopNumber ?: 0, showLabels, isDarkTheme,
                        state = remember(position) { MarkerState(position) },
                        title = bar.name,
                        anchor = Offset(0.5f, 1f),
                        zIndex = if (isSelected) 1f else 0f,
                        onClick = {
                            onPinClick(bar.id)
                            true // we show our own card instead of Google's info bubble
                        },
                    ) {
                        BarPin(
                            name = bar.name,
                            dotColor = if (stopNumber != null) MaterialTheme.colorScheme.primary else crowdPinColor(bar, isDarkTheme),
                            stopNumber = stopNumber,
                            isSelected = isSelected,
                            showLabel = showLabels || isSelected,
                            isDarkTheme = isDarkTheme,
                        )
                    }
                }
            }
        }

        // Zoom in / out, under Google's my-location button in the top-right corner.
        val scope = rememberCoroutineScope()
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 72.dp, end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ZoomButton(Icons.Filled.Add, "Zoom in") {
                scope.launch { cameraPositionState.animate(CameraUpdateFactory.zoomIn(), 250) }
            }
            ZoomButton(Icons.Filled.Remove, "Zoom out") {
                scope.launch { cameraPositionState.animate(CameraUpdateFactory.zoomOut(), 250) }
            }
        }
    }
}

@Composable
private fun ZoomButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.95f),
        shadowElevation = 4.dp,
        modifier = Modifier.size(44.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = description)
        }
    }
}

/**
 * The pin drawn for each bar: a name tag above a colored dot. The dot shows how
 * busy the bar is from real users (no data / green / yellow / red, see crowdPinColor),
 * or a numbered stop in My Crawl mode.
 */
@Composable
private fun BarPin(
    name: String,
    dotColor: Color,
    stopNumber: Int?,
    isSelected: Boolean,
    showLabel: Boolean,
    isDarkTheme: Boolean,
) {
    val dotSize: Dp = when {
        stopNumber != null -> if (isSelected) 34.dp else 28.dp
        else -> if (isSelected) 24.dp else 18.dp
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        if (showLabel) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
            ) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .widthIn(max = 140.dp)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
            Spacer(Modifier.height(3.dp))
        }
        Box(
            modifier = Modifier
                .size(dotSize)
                .background(dotColor, CircleShape)
                // Outline follows the theme: dark gray on the dark map, white on the light map.
                .border(2.5.dp, if (isDarkTheme) PIN_OUTLINE_DARK else Color.White, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (stopNumber != null) {
                Text(
                    text = "$stopNumber",
                    color = Color.White,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Stand-in map (no API key)
// ---------------------------------------------------------------------------

/**
 * A simple drawn "map": Lake Mendota along the top, a street grid, and a pin
 * for each bar. Pins are placed by stretching the bars' latitude/longitude
 * to fill the screen, so their positions relative to each other are real.
 */
@Composable
private fun StandInMap(
    bars: List<Bar>,
    selectedBarId: String?,
    stopNumbers: Map<String, Int>,
    currentStopBarId: String?,
    isDarkTheme: Boolean,
    onPinClick: (barId: String) -> Unit,
    onMapClick: () -> Unit,
) {
    val landColor = MaterialTheme.colorScheme.surface
    val streetColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    val lakeColor = Color(0xFF1E3A4C)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(landColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null, // no ripple when tapping empty map space
                onClick = onMapClick,
            ),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Lake Mendota sits north of campus
            val shoreline = size.height * 0.12f
            drawRect(color = lakeColor, size = size.copy(height = shoreline))

            // Street grid (only on land, below the lake)
            val spacing = 48.dp.toPx()
            var x = 0f
            while (x < size.width) {
                drawLine(streetColor, Offset(x, shoreline), Offset(x, size.height), strokeWidth = 6f)
                x += spacing
            }
            var y = shoreline
            while (y < size.height) {
                drawLine(streetColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 6f)
                y += spacing
            }
        }

        if (bars.isEmpty()) return@BoxWithConstraints

        // Find the area the bars cover so we can stretch it to fit the screen.
        val minLat = bars.minOf { it.latitude }
        val maxLat = bars.maxOf { it.latitude }
        val minLng = bars.minOf { it.longitude }
        val maxLng = bars.maxOf { it.longitude }
        val latRange = (maxLat - minLat).coerceAtLeast(0.001)
        val lngRange = (maxLng - minLng).coerceAtLeast(0.001)

        // Leave room for the header at the top and the preview card at the bottom.
        val left = 32.dp
        val top = 160.dp
        val usableWidth = maxWidth - 64.dp
        val usableHeight = maxHeight - 160.dp - 200.dp

        bars.forEach { bar ->
            // 0.0 = west/south edge, 1.0 = east/north edge
            val east = ((bar.longitude - minLng) / lngRange).toFloat()
            val north = ((bar.latitude - minLat) / latRange).toFloat()
            val stopNumber = stopNumbers[bar.id]

            // A fixed-size slot centered on the bar; the pin's dot sits at its bottom center.
            Box(
                modifier = Modifier
                    .offset(
                        x = left + usableWidth * east - STAND_IN_SLOT_WIDTH / 2,
                        y = top + usableHeight * (1f - north) - STAND_IN_SLOT_HEIGHT,
                    )
                    .size(width = STAND_IN_SLOT_WIDTH, height = STAND_IN_SLOT_HEIGHT),
                contentAlignment = Alignment.BottomCenter,
            ) {
                Box(
                    modifier = Modifier
                        .semantics {
                            contentDescription = buildString {
                                if (stopNumber != null) append("Stop $stopNumber, ")
                                append("${bar.name}, ${crowdPinLabel(bar)}")
                            }
                        }
                        .clickable { onPinClick(bar.id) },
                ) {
                    BarPin(
                        name = bar.name,
                        dotColor = if (stopNumber != null) MaterialTheme.colorScheme.primary else crowdPinColor(bar, isDarkTheme),
                        stopNumber = stopNumber,
                        isSelected = bar.id == selectedBarId || bar.id == currentStopBarId,
                        showLabel = bar.id == selectedBarId,
                        isDarkTheme = isDarkTheme,
                    )
                }
            }
        }
    }
}

// Room for a BarPin (name tag + dot) so the dot, not the label, lands on the bar's spot.
private val STAND_IN_SLOT_WIDTH = 150.dp
private val STAND_IN_SLOT_HEIGHT = 60.dp

// ---------------------------------------------------------------------------
// Overlays
// ---------------------------------------------------------------------------

@Composable
private fun MapHeader(barCount: Int, isPreviewMap: Boolean, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.95f),
        shadowElevation = 4.dp,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "Bars · $barCount nearby",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            if (isPreviewMap) {
                Text(
                    text = "Preview map · live map needs an API key",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * The panel at the top of the map in My Crawl mode. What it shows depends on the crawl:
 *  - Planning: stops + walk time, with "Start crawl"
 *  - Heading to the first bar: walking directions from you, with "Cancel"
 *  - Running: "Stop 2 of 4", the next bar, with "Next stop" / "End crawl"
 */
@Composable
private fun CrawlPanel(
    crawlBars: List<Bar>,
    status: CrawlProgress,
    routeState: RouteState,
    directionsState: RouteState,
    isPreviewMap: Boolean,
    locationGranted: Boolean,
    hasLocationFix: Boolean,
    onEdit: () -> Unit,
    onStart: () -> Unit,
    onAskForLocation: () -> Unit,
    onNextStop: () -> Unit,
    onEndCrawl: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val stopCount = crawlBars.size

    val title: String
    val detail: String
    when (status) {
        CrawlProgress.Planning -> {
            title = "My Crawl · $stopCount ${if (stopCount == 1) "stop" else "stops"}"
            detail = when {
                isPreviewMap -> "Walking route needs an API key"
                stopCount < 2 -> "Add another stop to see the walking route"
                routeState is RouteState.Loading -> "Finding walking route…"
                routeState is RouteState.Failed -> "Couldn't load walking route"
                routeState is RouteState.Ready ->
                    "${routeState.route.totalMinutes} min walk · ${formatDistance(routeState.route.totalMeters)}"
                else -> ""
            }
        }
        CrawlProgress.HeadingToFirstStop -> {
            title = "Walk to ${crawlBars.first().name}"
            detail = when {
                !locationGranted -> "Turn on location to start your crawl"
                !hasLocationFix -> "Finding your location…"
                isPreviewMap -> "Directions need an API key · starts when you arrive"
                directionsState is RouteState.Ready ->
                    "${directionsState.route.totalMinutes} min · " +
                        "${formatDistance(directionsState.route.totalMeters)} · starts when you arrive"
                directionsState is RouteState.Failed -> "Couldn't load directions · starts when you arrive"
                else -> "Finding directions…"
            }
        }
        is CrawlProgress.Active -> {
            val stop = status.currentStop
            title = "Crawl in progress · Stop ${stop + 1} of $stopCount"
            val next = crawlBars.getOrNull(stop + 1)
            val minutes = (routeState as? RouteState.Ready)?.route?.legMinutes?.getOrNull(stop)
            detail = when {
                next == null -> "At ${crawlBars.getOrNull(stop)?.name.orEmpty()} · last stop"
                minutes != null -> "Next: ${next.name} · $minutes min walk"
                else -> "Next: ${next.name}"
            }
        }
        is CrawlProgress.Completed -> { // shown by CrawlCompleteCard instead
            title = ""
            detail = ""
        }
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.95f),
        shadowElevation = 4.dp,
    ) {
        Column(
            modifier = Modifier.padding(start = 18.dp, end = 10.dp, top = 10.dp, bottom = 6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f, fill = false)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (detail.isNotEmpty()) {
                        Text(
                            text = detail,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (status == CrawlProgress.Planning) {
                    TextButton(onClick = onEdit) { Text("Edit") }
                }
            }

            Row(
                modifier = Modifier.padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                when (status) {
                    CrawlProgress.Planning -> {
                        Button(onClick = onStart) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Start crawl")
                        }
                    }
                    CrawlProgress.HeadingToFirstStop -> {
                        if (!locationGranted) {
                            Button(onClick = onAskForLocation) { Text("Turn on location") }
                        }
                        OutlinedButton(onClick = onEndCrawl) { Text("Cancel") }
                    }
                    is CrawlProgress.Active -> {
                        val isLast = status.currentStop >= stopCount - 1
                        Button(onClick = onNextStop) {
                            Icon(
                                if (isLast) Icons.Filled.Flag else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (isLast) "Finish crawl" else "Next stop")
                        }
                        OutlinedButton(onClick = onEndCrawl) { Text("End crawl") }
                    }
                    is CrawlProgress.Completed -> Unit
                }
            }
        }
    }
}

/** Shown after "Finish crawl": the crawl is saved to Crawl History, with a way back Home. */
@Composable
private fun CrawlCompleteCard(
    crawl: CompletedCrawl,
    onBackToHome: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.97f),
        shadowElevation = 4.dp,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "Crawl complete! 🎉",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            val count = crawl.barNames.size
            Text(
                text = "$count ${if (count == 1) "bar" else "bars"} · saved to Crawl History in Profile",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            Button(onClick = onBackToHome) { Text("Back to Home") }
        }
    }
}

private fun formatDistance(meters: Int): String {
    val miles = meters / 1609.34
    return if (miles < 0.1) "$meters m" else "%.1f mi".format(miles)
}

/** The card that pops up when a pin is tapped: photo, quick info, and Add to crawl. */
@Composable
private fun BarPreviewCard(
    bar: Bar,
    photoUrl: String?,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    inCrawl: Boolean,
    onToggleCrawl: () -> Unit,
    stopLabel: String?,
    onClick: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
    ) {
        Box {
            if (photoUrl != null) {
                AsyncImage(
                    model = photoUrl,
                    contentDescription = "Photo of ${bar.name}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(PREVIEW_PHOTO_HEIGHT)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                )
            } else {
                BarImagePlaceholder(bar = bar, height = PREVIEW_PHOTO_HEIGHT)
            }
            // Close button sits on top of the photo
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(36.dp)
                    .background(Color.Black.copy(alpha = 0.45f), CircleShape),
            ) {
                Icon(Icons.Filled.Close, contentDescription = "Close preview", tint = Color.White)
            }
        }

        Column(
            modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (stopLabel != null) {
                Text(
                    text = stopLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = bar.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = priceString(bar.priceLevel),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            // Rating + crowd on the left, favorite heart in the open space on the right
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    RatingRow(bar.rating, bar.reviewCount)
                    CrowdBadge(bar)
                }
                IconButton(onClick = onToggleFavorite, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = if (isFavorite) "Remove from favorites" else "Add to favorites",
                        tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }

            // One-tap add/remove, no need to open Bar Details
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (inCrawl) {
                    OutlinedButton(onClick = onToggleCrawl) {
                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("In crawl · Remove")
                    }
                } else {
                    Button(onClick = onToggleCrawl) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add to crawl")
                    }
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onClick) {
                    Text("Details")
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                }
            }
        }
    }
}

private val PREVIEW_PHOTO_HEIGHT = 120.dp

@Preview(showBackground = true)
@Composable
private fun MapScreenPreview() {
    MaterialTheme {
        MapScreen(bars = MockData.bars, onBarClick = {}, showGoogleMap = false)
    }
}

@Preview(showBackground = true)
@Composable
private fun MapScreenCrawlPreview() {
    MaterialTheme {
        MapScreen(
            bars = MockData.bars,
            onBarClick = {},
            showGoogleMap = false,
            crawlBars = MockData.bars.take(3),
        )
    }
}
