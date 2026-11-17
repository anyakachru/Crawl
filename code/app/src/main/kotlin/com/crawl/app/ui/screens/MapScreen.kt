package com.crawl.app.ui.screens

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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.crawl.app.data.Bar
import com.crawl.app.data.MockData
import com.crawl.app.ui.components.BarImagePlaceholder
import com.crawl.app.ui.components.CrowdBadge
import com.crawl.app.ui.components.RatingRow
import com.crawl.app.ui.components.crowdColor
import com.crawl.app.ui.components.priceString
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MapStyleOptions
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.MarkerComposable
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.rememberCameraPositionState
import kotlinx.coroutines.launch

/*
 * MapScreen  (AC-07, issue #44)
 *
 * Shows a pin for every bar: a dot colored by crowd level. The bar's name
 * only shows when you zoom in close (or on the pin you tapped). Tapping a pin
 * opens a preview card with a photo and an "Add to crawl" button; tapping the
 * card opens Bar Details. Tapping empty map space closes the card.
 *
 * The Google map is styled so Google's own places (stadiums, stores, bus
 * stops...) are hidden. Only streets, water, and our bars are shown.
 *
 * With a MAPS_API_KEY we draw a real Google Map. Without one, we draw a
 * simple stand-in map (StandInMap below) so the screen still works.
 *
 * AI usage: I had AI help me build out some of these map features (pins,
 * zoom buttons, preview card) and help me debug the code that was already
 * here.
 */

private val MADISON_CENTER = LatLng(43.0745, -89.3940)

/** Pins are plain dots; bar names only appear once you've zoomed in this close. */
private const val LABEL_MIN_ZOOM = 17.5f

/**
 * Hides Google's points of interest (e.g. Kohl Center, shops, parks' labels),
 * transit, and neighborhood names. Streets and water stay so you can find your way.
 */
private const val CLEAN_MAP_STYLE = """
[
  { "featureType": "poi", "stylers": [ { "visibility": "off" } ] },
  { "featureType": "transit", "stylers": [ { "visibility": "off" } ] },
  { "featureType": "administrative.neighborhood", "stylers": [ { "visibility": "off" } ] },
  { "featureType": "administrative.land_parcel", "stylers": [ { "visibility": "off" } ] },
  { "featureType": "road", "elementType": "labels.icon", "stylers": [ { "visibility": "off" } ] }
]
"""

@Composable
fun MapScreen(
    bars: List<Bar>,
    onBarClick: (barId: String) -> Unit,
    showGoogleMap: Boolean,
    modifier: Modifier = Modifier,
    crawlBars: List<Bar> = emptyList(),
    onAddToCrawl: (barId: String) -> Unit = {},
    onRemoveFromCrawl: (barId: String) -> Unit = {},
    loadPhotoUrl: suspend (barId: String) -> String? = { null },
    favoriteBarIds: Set<String> = emptySet(),
    onToggleFavorite: (barId: String) -> Unit = {},
) {
    var selectedBarId by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedBar = bars.find { it.id == selectedBarId }

    Box(modifier = modifier.fillMaxSize()) {
        if (showGoogleMap) {
            GoogleBarMap(
                bars = bars,
                selectedBarId = selectedBarId,
                onPinClick = { barId -> selectedBarId = barId },
                onMapClick = { selectedBarId = null },
            )
        } else {
            StandInMap(
                bars = bars,
                selectedBarId = selectedBarId,
                onPinClick = { barId -> selectedBarId = barId },
                onMapClick = { selectedBarId = null },
            )
        }

        MapHeader(
            barCount = bars.size,
            isPreviewMap = !showGoogleMap,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(16.dp),
        )

        if (selectedBar != null) {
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
                onClick = { onBarClick(selectedBar.id) },
                onClose = { selectedBarId = null },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp),
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Real Google Map
// ---------------------------------------------------------------------------

@Composable
private fun GoogleBarMap(
    bars: List<Bar>,
    selectedBarId: String?,
    onPinClick: (barId: String) -> Unit,
    onMapClick: () -> Unit,
) {
    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(MADISON_CENTER, 15f)
    }
    val showLabels = cameraPositionState.position.zoom >= LABEL_MIN_ZOOM

    val mapProperties = remember {
        MapProperties(mapStyleOptions = MapStyleOptions(CLEAN_MAP_STYLE))
    }

    Box(Modifier.fillMaxSize()) {
        GoogleMap(
            modifier = Modifier.fillMaxSize(),
            cameraPositionState = cameraPositionState,
            properties = mapProperties,
            uiSettings = MapUiSettings(
                zoomControlsEnabled = false,
                mapToolbarEnabled = false,
            ),
            onMapClick = { onMapClick() },
        ) {
            bars.forEach { bar ->
                key(bar.id) {
                    val position = LatLng(bar.latitude, bar.longitude)
                    val isSelected = bar.id == selectedBarId
                    MarkerComposable(
                        bar.id, isSelected, bar.crowdLevel, showLabels,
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
                            dotColor = crowdColor(bar.crowdLevel),
                            isSelected = isSelected,
                            showLabel = showLabels || isSelected,
                        )
                    }
                }
            }
        }

        // Zoom in / out buttons in the top-right corner.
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

/** The pin drawn for each bar: a name tag (when shown) above a dot in the crowd color. */
@Composable
private fun BarPin(
    name: String,
    dotColor: Color,
    isSelected: Boolean,
    showLabel: Boolean,
) {
    val dotSize = if (isSelected) 24.dp else 18.dp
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
                .border(2.5.dp, Color.White, CircleShape),
        )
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
                            contentDescription = "${bar.name}, ${bar.crowdLevel.label} crowd"
                        }
                        .clickable { onPinClick(bar.id) },
                ) {
                    BarPin(
                        name = bar.name,
                        dotColor = crowdColor(bar.crowdLevel),
                        isSelected = bar.id == selectedBarId,
                        showLabel = bar.id == selectedBarId,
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
                text = "Madison Bars · $barCount nearby",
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

/** The card that pops up when a pin is tapped: photo, quick info, and Add to crawl. */
@Composable
private fun BarPreviewCard(
    bar: Bar,
    photoUrl: String?,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    inCrawl: Boolean,
    onToggleCrawl: () -> Unit,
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
                    CrowdBadge(bar.crowdLevel, bar.waitMinutes)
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
