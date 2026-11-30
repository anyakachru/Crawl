package com.crawl.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.crawl.app.data.Bar
import com.crawl.app.data.BarCategory
import com.crawl.app.data.BuiltCrawl
import com.crawl.app.data.CrawlRequest
import com.crawl.app.data.MADISON_AREAS
import com.crawl.app.data.METERS_PER_MILE
import com.crawl.app.data.buildCrawl
import com.crawl.app.data.hasLocationPermission
import com.crawl.app.data.rememberCurrentLocation
import com.crawl.app.ui.components.BarThumbnail
import com.crawl.app.ui.theme.cardBorder

/*
 * BuildCrawlScreen.kt  ("Let Crawl build your crawl")
 *
 * Opened from the second page of the Home banner. The user picks how many
 * bars, the vibe, where they're starting and ending, and how far they'll walk, and
 * we suggest a crawl from our bar data (see data/CrawlBuilder.kt). They can
 * shuffle for a different one, then "Use this crawl" loads it into the
 * Crawl Planner.
 */

private const val MY_LOCATION = "my_location"
private const val ANYWHERE = "anywhere"
private val STOP_CHOICES = 2..6

/** Walking limits to choose from: label to meters (null = no limit). Total walking between bars. */
private val WALK_CHOICES = listOf(
    "½ mi" to 0.5 * METERS_PER_MILE,
    "1 mi" to 1.0 * METERS_PER_MILE,
    "2 mi" to 2.0 * METERS_PER_MILE,
    "No limit" to null,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BuildCrawlScreen(
    bars: List<Bar>,
    onBack: () -> Unit,
    onBarClick: (barId: String) -> Unit,
    onUseCrawl: (barIds: List<String>) -> Unit,
    modifier: Modifier = Modifier,
    // Which vibes a bar has. CrawlNavHost adds Happy Hour for bars with live deals.
    vibesOf: (Bar) -> Set<BarCategory> = { it.categories.toSet() },
    // True if the user already has bars in their crawl (we ask before replacing them).
    hasCurrentCrawl: Boolean = false,
    loadPhotoUrl: suspend (barId: String) -> String? = { null },
) {
    val context = LocalContext.current
    var stops by rememberSaveable { mutableStateOf(4) }
    var vibeNames by rememberSaveable { mutableStateOf(listOf<String>()) }
    val vibes = vibeNames.map(BarCategory::valueOf).toSet()
    var startId by rememberSaveable { mutableStateOf(MY_LOCATION) }
    var endId by rememberSaveable { mutableStateOf(ANYWHERE) }
    var walkChoice by rememberSaveable { mutableStateOf(1) } // index into WALK_CHOICES, default 1 mi

    // The suggested crawl. Cleared whenever a choice changes, so it always matches the choices.
    var result by remember { mutableStateOf<BuiltCrawl?>(null) }
    var noBarsFound by remember { mutableStateOf(false) }
    var showReplaceDialog by remember { mutableStateOf(false) }
    fun clearResult() {
        result = null
        noBarsFound = false
    }

    val hasPermission = hasLocationPermission(context)
    val here = rememberCurrentLocation(enabled = startId == MY_LOCATION)
    val start: Pair<Double, Double>? = when (startId) {
        MY_LOCATION -> here?.let { it.latitude to it.longitude }
        else -> MADISON_AREAS.find { it.id == startId }?.let { it.latitude to it.longitude }
    }
    val end = MADISON_AREAS.find { it.id == endId }

    fun build(shuffle: Boolean) {
        val (lat, lng) = start ?: return
        val request = CrawlRequest(
            stops, vibes, lat, lng, end?.latitude, end?.longitude,
            maxWalkMeters = WALK_CHOICES[walkChoice].second,
        )
        result = buildCrawl(bars, request, vibesOf, shuffle = shuffle)
        noBarsFound = result == null
    }

    if (showReplaceDialog) {
        AlertDialog(
            onDismissRequest = { showReplaceDialog = false },
            title = { Text("Replace your current crawl?") },
            text = { Text("You already have bars in your crawl. Using this one will replace them.") },
            confirmButton = {
                TextButton(onClick = {
                    showReplaceDialog = false
                    result?.let { onUseCrawl(it.bars.map(Bar::id)) }
                }) { Text("Replace") }
            },
            dismissButton = { TextButton(onClick = { showReplaceDialog = false }) { Text("Cancel") } },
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
                        onClick = { stops = n; clearResult() },
                        label = { Text("$n") },
                    )
                }
            }
        }

        item {
            Section("What's the vibe?", hint = "Pick as many as you like.") {
                FilterChip(
                    selected = vibes.isEmpty(),
                    onClick = { vibeNames = emptyList(); clearResult() },
                    label = { Text("Any vibe") },
                )
                BarCategory.entries.forEach { vibe ->
                    FilterChip(
                        selected = vibe in vibes,
                        onClick = {
                            vibeNames = if (vibe in vibes) vibeNames - vibe.name else vibeNames + vibe.name
                            clearResult()
                        },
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
                    onClick = { startId = MY_LOCATION; clearResult() },
                    label = { Text("My location") },
                    leadingIcon = { Icon(Icons.Filled.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp)) },
                )
                MADISON_AREAS.forEach { area ->
                    FilterChip(
                        selected = startId == area.id,
                        onClick = { startId = area.id; clearResult() },
                        label = { Text(area.name) },
                    )
                }
            }
        }

        item {
            Section("Where do you want to end up?") {
                FilterChip(
                    selected = endId == ANYWHERE,
                    onClick = { endId = ANYWHERE; clearResult() },
                    label = { Text("Anywhere") },
                )
                MADISON_AREAS.forEach { area ->
                    FilterChip(
                        selected = endId == area.id,
                        onClick = { endId = area.id; clearResult() },
                        label = { Text(area.name) },
                    )
                }
            }
        }

        item {
            Section("How far do you want to walk?", hint = "Total walking between bars.") {
                WALK_CHOICES.forEachIndexed { index, (label, _) ->
                    FilterChip(
                        selected = walkChoice == index,
                        onClick = { walkChoice = index; clearResult() },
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
                Text("✨ Build my crawl", fontWeight = FontWeight.SemiBold)
            }
            if (noBarsFound) {
                Text(
                    "We couldn't find any bars yet. Try again once the bar list has loaded.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }

        val crawl = result
        if (crawl != null) {
            item { CrawlSummary(crawl, askedFor = stops, walkLimit = WALK_CHOICES[walkChoice].first) }

            itemsIndexed(crawl.bars, key = { _, bar -> bar.id }) { index, bar ->
                SuggestedStop(
                    number = index + 1,
                    bar = bar,
                    walkMeters = crawl.legMeters[index],
                    isFirst = index == 0,
                    matchedVibes = vibesOf(bar).filter { it in vibes },
                    onClick = { onBarClick(bar.id) },
                    loadPhotoUrl = loadPhotoUrl,
                )
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { build(shuffle = true) }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Shuffle")
                    }
                    Button(
                        onClick = {
                            if (hasCurrentCrawl) showReplaceDialog = true
                            else onUseCrawl(crawl.bars.map(Bar::id))
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Use this crawl", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

/** A titled group of choice chips. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Section(title: String, hint: String? = null, chips: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        if (hint != null) {
            Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { chips() }
    }
}

/** "4 bars · 1.2 mi of walking · about 3h 15m", plus a note if there are fewer bars than asked for. */
@Composable
private fun CrawlSummary(crawl: BuiltCrawl, askedFor: Int, walkLimit: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Your crawl", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        val hours = crawl.estimatedMinutes / 60
        val minutes = crawl.estimatedMinutes % 60
        Text(
            "${crawl.bars.size} bars · ${formatDistance(crawl.metersBetweenBars)} of walking · about ${hours}h ${minutes}m",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (crawl.bars.size < askedFor) {
            val why = if (crawl.cutShortByDistance) "fit within $walkLimit of walking" else "were close enough"
            Text(
                "Only ${crawl.bars.size} bars $why.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary,
            )
        }
    }
}

@Composable
private fun SuggestedStop(
    number: Int,
    bar: Bar,
    walkMeters: Double,
    isFirst: Boolean,
    matchedVibes: List<BarCategory>,
    onClick: () -> Unit,
    loadPhotoUrl: suspend (barId: String) -> String?,
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = cardBorder(),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier.size(28.dp).background(MaterialTheme.colorScheme.primary, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text("$number", color = Color.White, fontWeight = FontWeight.Bold)
            }
            BarThumbnail(barId = bar.id, barName = bar.name, loadPhotoUrl = loadPhotoUrl)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(bar.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val walk = formatDistance(walkMeters) + if (isFirst) " from start" else " walk"
                val rating = if (bar.rating > 0) " · ★ ${"%.1f".format(bar.rating)}" else ""
                Text(
                    walk + rating,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                // Which of the vibes the user picked this bar has (none = no tag).
                if (matchedVibes.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 2.dp)) {
                        matchedVibes.forEach { vibe ->
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                            ) {
                                Text(
                                    vibe.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 300 -> "980 ft", 2000 -> "1.2 mi" */
private fun formatDistance(meters: Double): String {
    val feet = meters / 0.3048
    return if (feet < 1000) "${feet.toInt()} ft" else "%.1f mi".format(meters / METERS_PER_MILE)
}
