package com.crawl.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.crawl.app.data.Bar
import com.crawl.app.data.CrowdLevel
import com.crawl.app.data.MockData
import com.crawl.app.ui.components.CrowdBadge
import com.crawl.app.ui.components.RatingRow
import com.crawl.app.ui.components.crowdColor
import com.crawl.app.ui.components.priceString
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.rememberCameraPositionState

/*
 * MapScreen  (AC-07)
 *
 * Shows a pin for every bar. Tapping a pin opens a preview card with the
 * bar's name, rating, and crowd level; tapping the card opens Bar Details.
 * Tapping empty map space closes the card.
 *
 * With a MAPS_API_KEY we draw a real Google Map. Without one, we draw a
 * simple stand-in map (StandInMap below) so the screen still works.
 */

private val MADISON_CENTER = LatLng(43.0745, -89.3940)

@Composable
fun MapScreen(
    bars: List<Bar>,
    onBarClick: (barId: String) -> Unit,
    showGoogleMap: Boolean,
    modifier: Modifier = Modifier,
) {
    var selectedBarId by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedBar = bars.find { it.id == selectedBarId }

    Box(modifier = modifier.fillMaxSize()) {
        if (showGoogleMap) {
            GoogleBarMap(
                bars = bars,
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
            BarPreviewCard(
                bar = selectedBar,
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
// Real Google Map (needs MAPS_API_KEY)
// ---------------------------------------------------------------------------

@Composable
private fun GoogleBarMap(
    bars: List<Bar>,
    onPinClick: (barId: String) -> Unit,
    onMapClick: () -> Unit,
) {
    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(MADISON_CENTER, 15f)
    }

    GoogleMap(
        modifier = Modifier.fillMaxSize(),
        cameraPositionState = cameraPositionState,
        uiSettings = MapUiSettings(zoomControlsEnabled = false, mapToolbarEnabled = false),
        onMapClick = { onMapClick() },
    ) {
        bars.forEach { bar ->
            key(bar.id) {
                val position = LatLng(bar.latitude, bar.longitude)
                Marker(
                    state = remember(position) { MarkerState(position) },
                    title = bar.name,
                    icon = BitmapDescriptorFactory.defaultMarker(pinHue(bar.crowdLevel)),
                    onClick = {
                        onPinClick(bar.id)
                        true // we show our own card instead of Google's info bubble
                    },
                )
            }
        }
    }
}

/** Google pin colors that roughly match crowdColor(): green / yellow / red. */
private fun pinHue(level: CrowdLevel): Float = when (level) {
    CrowdLevel.LOW -> BitmapDescriptorFactory.HUE_GREEN
    CrowdLevel.MEDIUM -> BitmapDescriptorFactory.HUE_YELLOW
    CrowdLevel.HIGH -> BitmapDescriptorFactory.HUE_RED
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
        val top = 120.dp
        val usableWidth = maxWidth - 64.dp
        val usableHeight = maxHeight - 120.dp - 200.dp

        bars.forEach { bar ->
            // 0.0 = west/south edge, 1.0 = east/north edge
            val east = ((bar.longitude - minLng) / lngRange).toFloat()
            val north = ((bar.latitude - minLat) / latRange).toFloat()

            StandInPin(
                bar = bar,
                isSelected = bar.id == selectedBarId,
                onClick = { onPinClick(bar.id) },
                modifier = Modifier.offset(
                    x = left + usableWidth * east - PIN_SIZE / 2,
                    y = top + usableHeight * (1f - north) - PIN_SIZE,
                ),
            )
        }
    }
}

private val PIN_SIZE = 36.dp

@Composable
private fun StandInPin(
    bar: Bar,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val size = if (isSelected) PIN_SIZE + 12.dp else PIN_SIZE
    Icon(
        imageVector = Icons.Filled.Place,
        contentDescription = null,
        tint = crowdColor(bar.crowdLevel),
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "${bar.name}, ${bar.crowdLevel.label} crowd" }
            .clickable(onClick = onClick),
    )
}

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

/** The card that pops up when a pin is tapped. */
@Composable
private fun BarPreviewCard(
    bar: Bar,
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
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                RatingRow(bar.rating, bar.reviewCount)
                CrowdBadge(bar.crowdLevel, bar.waitMinutes)
                Text(
                    text = "Tap for details",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Filled.Close, contentDescription = "Close preview")
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun MapScreenPreview() {
    MaterialTheme {
        MapScreen(bars = MockData.bars, onBarClick = {}, showGoogleMap = false)
    }
}
