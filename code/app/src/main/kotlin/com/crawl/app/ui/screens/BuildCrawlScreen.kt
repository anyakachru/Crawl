package com.crawl.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.crawl.app.data.Bar
import com.crawl.app.data.BarCategory
import com.crawl.app.data.MADISON_AREAS
import com.crawl.app.data.METERS_PER_MILE
import com.crawl.app.data.hasLocationPermission
import com.crawl.app.data.rememberCurrentLocation
import com.crawl.app.ui.components.BarThumbnail
import com.crawl.app.ui.state.BuildCrawlViewModel
import com.crawl.app.ui.state.WALK_CHOICES_LIST

/*
 * BuildCrawlScreen.kt  ("Let Crawl build your crawl")
 *
 * Managed by BuildCrawlViewModel.
 */

private const val MY_LOCATION = "my_location"
private const val ANYWHERE = "anywhere"
private val STOP_CHOICES = 2..6

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BuildCrawlScreen(
    bars: List<Bar>,
    onBack: () -> Unit,
    onBarClick: (barId: String) -> Unit,
    onUseCrawl: (barIds: List<String>) -> Unit,
    modifier: Modifier = Modifier,
    vibesOf: (Bar) -> Set<BarCategory> = { it.categories.toSet() },
    hasCurrentCrawl: Boolean = false,
    loadPhotoUrl: suspend (barId: String) -> String? = { null },
    viewModel: BuildCrawlViewModel = viewModel(),
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()

    val stops = uiState.stops
    val vibeNames = uiState.vibeNames
    val vibes = vibeNames.map(BarCategory::valueOf).toSet()
    val startId = uiState.startId
    val endId = uiState.endId
    val walkChoice = uiState.walkChoice

    val result = uiState.result
    val noBarsFound = uiState.noBarsFound
    val showReplaceDialog = uiState.showReplaceDialog

    val hasPermission = hasLocationPermission(context)
    val here = rememberCurrentLocation(enabled = startId == MY_LOCATION)
    val start: Pair<Double, Double>? = when (startId) {
        MY_LOCATION -> here?.let { it.latitude to it.longitude }
        else -> MADISON_AREAS.find { it.id == startId }?.let { it.latitude to it.longitude }
    }

    fun build(shuffle: Boolean) {
        viewModel.buildCrawl(
            bars = bars,
            vibesOf = vibesOf,
            shuffle = shuffle,
            hereLatitude = here?.latitude,
            hereLongitude = here?.longitude
        )
    }

    if (showReplaceDialog) {
        AlertDialog(
            onDismissRequest = { viewModel.setShowReplaceDialog(false) },
            title = { Text("Replace your current crawl?") },
            text = { Text("You already have bars in your crawl. Using this one will replace them.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.setShowReplaceDialog(false)
                    result?.let { onUseCrawl(it.bars.map(Bar::id)) }
                }) { Text("Replace") }
            },
            dismissButton = { TextButton(onClick = { viewModel.setShowReplaceDialog(false) }) { Text("Cancel") } },
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Spacer(Modifier.width(4.dp))
                Column {
                    Text("Build my crawl", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        "Tell us what you're in the mood for and we'll plan the route.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item {
            Section("How many bars?") {
                STOP_CHOICES.forEach { n ->
                    FilterChip(
                        selected = stops == n,
                        onClick = { viewModel.setStops(n) },
                        label = { Text("$n") },
                    )
                }
            }
        }

        item {
            Section("What's the vibe?", hint = "Pick as many as you like.") {
                FilterChip(
                    selected = vibes.isEmpty(),
                    onClick = { viewModel.toggleVibe("") },
                    label = { Text("Any vibe") },
                )
                BarCategory.entries.forEach { vibe ->
                    FilterChip(
                        selected = vibe in vibes,
                        onClick = { viewModel.toggleVibe(vibe.name) },
                        label = { Text(vibe.label) },
                    )
                }
            }
        }

        item {
            val hint = when {
                startId != MY_LOCATION -> null
                !hasPermission -> "Location is off. Pick an area instead."
                here == null -> "Finding your location…"
                else -> null
            }
            Section("Where are you starting?", hint = hint) {
                FilterChip(
                    selected = startId == MY_LOCATION,
                    onClick = { viewModel.setStartId(MY_LOCATION) },
                    label = { Text("My location") },
                    leadingIcon = { Icon(Icons.Filled.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp)) },
                )
                MADISON_AREAS.forEach { area ->
                    FilterChip(
                        selected = startId == area.id,
                        onClick = { viewModel.setStartId(area.id) },
                        label = { Text(area.name) },
                    )
                }
            }
        }

        item {
            Section("Where do you want to end up?") {
                FilterChip(
                    selected = endId == ANYWHERE,
                    onClick = { viewModel.setEndId(ANYWHERE) },
                    label = { Text("Anywhere") },
                )
                MADISON_AREAS.forEach { area ->
                    FilterChip(
                        selected = endId == area.id,
                        onClick = { viewModel.setEndId(area.id) },
                        label = { Text(area.name) },
                    )
                }
            }
        }

        item {
            Section("How far do you want to walk?", hint = "Total walking between bars.") {
                WALK_CHOICES_LIST.forEachIndexed { index, (label, _) ->
                    FilterChip(
                        selected = walkChoice == index,
                        onClick = { viewModel.setWalkChoice(index) },
                        label = { Text(label) },
                    )
                }
            }
        }

        item {
            Button(
                onClick = { build(shuffle = false) },
                enabled = start != null,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Build Crawl")
            }
        }

        if (noBarsFound) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            "No matching crawl found",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Try picking fewer stops, a different area, or more vibes.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        if (result != null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = "Recommended Crawl",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "${result.bars.size} stops · ~${"%.1f".format(result.metersBetweenBars / METERS_PER_MILE)} mi walk",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                )
                            }
                            IconButton(onClick = { build(shuffle = true) }) {
                                Icon(Icons.Filled.Shuffle, contentDescription = "Shuffle crawl")
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        result.bars.forEachIndexed { index, bar ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onBarClick(bar.id) }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(26.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "${index + 1}",
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }

                                Spacer(Modifier.width(12.dp))

                                BarThumbnail(barId = bar.id, barName = bar.name, loadPhotoUrl = loadPhotoUrl)

                                Spacer(Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = bar.name,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = bar.address,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(16.dp))

                        Button(
                            onClick = {
                                if (hasCurrentCrawl) {
                                    viewModel.setShowReplaceDialog(true)
                                } else {
                                    onUseCrawl(result.bars.map(Bar::id))
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Use this crawl")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Section(title: String, hint: String? = null, content: @Composable () -> Unit) {
    Column {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        if (hint != null) {
            Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            content()
        }
    }
}
