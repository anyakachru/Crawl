package com.crawl.app.ui.screens

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.crawl.app.data.METERS_PER_MILE
import com.crawl.app.data.reportRangeMeters
import com.crawl.app.data.Bar
import com.crawl.app.data.BarPhoto
import com.crawl.app.data.CrowdLevel
import com.crawl.app.data.Deal
import com.crawl.app.data.dealsOn
import com.crawl.app.data.upcomingDealsByDay
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import java.time.LocalDate
import com.crawl.app.data.MockData
import com.crawl.app.data.Review
import com.crawl.app.ui.components.BarImagePlaceholder
import com.crawl.app.ui.components.CrowdBadge
import com.crawl.app.ui.components.RatingRow
import com.crawl.app.ui.components.crowdColor
import com.crawl.app.ui.components.priceString
import com.crawl.app.ui.state.BarsViewModel
import kotlinx.coroutines.launch
import com.crawl.app.data.nextDealsDay
import com.crawl.app.data.socialButtons
import com.crawl.app.data.socialsSearchUrl

/*
 * BarDetailsScreen  (AC-08, AC-09)
 *
 * Everything about one bar: photo carousel, address/hours, crowd level,
 * deals, popular drinks, and reviews, plus the main actions:
 *   - Add to Crawl
 *   - Directions (opens Google Maps walking directions)
 *   - Report Crowd (Low / Medium / High dialog)
 *   - Heart in the top bar to favorite / un-favorite
 *
 * This screen doesn't hold any data itself. CrawlNavHost passes in the bar
 * and the callbacks from BarsViewModel.
 */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BarDetailsScreen(
    bar: Bar,
    isFavorite: Boolean,
    photoUrls: List<String>,
    // How far the user is from this bar right now, or null if we don't know
    // (location off / no fix yet). Report Crowd only works when they're at the bar.
    metersAway: Double?,
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit,
    onReportCrowd: (CrowdLevel) -> Unit,
    onAddToCrawl: () -> Unit,
    onOpenPlanner: () -> Unit,
    modifier: Modifier = Modifier,
    deals: List<Deal> = emptyList(),
    socials: Map<String, String> = emptyMap(),
    reviews: List<Review> = MockData.reviewsForBar(bar.id),
    communityPhotos: List<BarPhoto> = MockData.photosForBar(bar.id),
) {
    var showCrowdDialog by rememberSaveable { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    // CrawlApp's outer Scaffold already pads for the status bar and bottom
    // nav, so this inner Scaffold and top bar shouldn't add that space again.
    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets(0.dp),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(bar.name, maxLines = 1) },
                windowInsets = WindowInsets(0.dp),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onToggleFavorite) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            contentDescription = if (isFavorite) "Remove from favorites" else "Add to favorites",
                            tint = if (isFavorite) Color(0xFFE53935) else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item {
                PhotoCarousel(bar = bar, photoUrls = photoUrls, communityPhotos = communityPhotos)
            }

            item {
                TitleSection(bar = bar, modifier = Modifier.padding(horizontal = 16.dp))
            }

            item {
                ActionButtons(
                    onAddToCrawl = {
                        onAddToCrawl()
                        scope.launch {
                            val result = snackbarHostState.showSnackbar(
                                message = "Added ${bar.name} to your crawl",
                                actionLabel = "View",
                            )
                            if (result == SnackbarResult.ActionPerformed) onOpenPlanner()
                        }
                    },
                    onDirections = { openWalkingDirections(context, bar) },
                    onReportCrowd = { showCrowdDialog = true },
                    reportBlockedReason = reportBlockedReason(bar, metersAway),
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }

            item {
                InfoCard(bar = bar, modifier = Modifier.padding(horizontal = 16.dp))
            }

            item {
                DealsSection(
                    deals = deals,
                    closedToday = bar.hours.trim().equals("Closed", ignoreCase = true),
                    socials = socials,
                    socialsSearchUrl = socialsSearchUrl(bar),
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }

            if (bar.popularDrinks.isNotEmpty()) {
                item {
                    PopularDrinksSection(drinks = bar.popularDrinks)
                }
            }

            item {
                SectionTitle(
                    text = "Reviews (${reviews.size})",
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }

            if (reviews.isEmpty()) {
                item {
                    Text(
                        text = "No reviews yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            } else {
                items(reviews, key = { it.id }) { review ->
                    ReviewCard(review = review, modifier = Modifier.padding(horizontal = 16.dp))
                }
            }
        }
    }

    if (showCrowdDialog) {
        CrowdReportDialog(
            currentLevel = bar.crowdLevel.takeIf { bar.hasCrowdData }, // no "Current" tag without real data
            onLevelChosen = { level ->
                onReportCrowd(level)
                showCrowdDialog = false
                scope.launch { snackbarHostState.showSnackbar("Thanks for the report!") }
            },
            onDismiss = { showCrowdDialog = false },
        )
    }
}

// ---------------------------------------------------------------------------
// Header
// ---------------------------------------------------------------------------

/**
 * Swipeable photos at the top. Uses real photo URLs when we have them
 * (Google Places); otherwise shows one placeholder per community photo caption.
 */
@Composable
private fun PhotoCarousel(bar: Bar, photoUrls: List<String>, communityPhotos: List<BarPhoto>) {
    val pageCount = when {
        photoUrls.isNotEmpty() -> photoUrls.size
        communityPhotos.isNotEmpty() -> communityPhotos.size
        else -> 1
    }
    val pagerState = rememberPagerState { pageCount }

    Box {
        HorizontalPager(state = pagerState) { page ->
            if (photoUrls.isNotEmpty()) {
                AsyncImage(
                    model = photoUrls[page],
                    contentDescription = "Photo ${page + 1} of ${bar.name}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(CAROUSEL_HEIGHT)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                )
            } else {
                Box {
                    BarImagePlaceholder(bar = bar, height = CAROUSEL_HEIGHT)
                    val caption = communityPhotos.getOrNull(page)?.caption
                    if (caption != null) {
                        Text(
                            text = caption,
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(12.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.Black.copy(alpha = 0.5f))
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }

        // Page dots, only needed if there's more than one photo
        if (pageCount > 1) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                repeat(pageCount) { index ->
                    val isCurrent = index == pagerState.currentPage
                    Box(
                        Modifier
                            .size(if (isCurrent) 8.dp else 6.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = if (isCurrent) 1f else 0.5f))
                    )
                }
            }
        }
    }
}

private val CAROUSEL_HEIGHT = 220.dp

@Composable
private fun TitleSection(bar: Bar, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = bar.name,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f, fill = false),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = priceString(bar.priceLevel),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (bar.categories.isNotEmpty()) {
            Text(
                text = bar.categories.joinToString(" · ") { it.label },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        RatingRow(bar.rating, bar.reviewCount)
        CrowdBadge(bar)
        if (bar.description.isNotBlank()) {
            Text(text = bar.description, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun ActionButtons(
    onAddToCrawl: () -> Unit,
    onDirections: () -> Unit,
    onReportCrowd: () -> Unit,
    reportBlockedReason: String?, // null = allowed to report
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = onAddToCrawl, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.Add, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Add to Crawl", fontWeight = FontWeight.SemiBold)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onDirections, modifier = Modifier.weight(1f)) {
                Icon(Icons.Filled.Directions, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Directions")
            }
            OutlinedButton(
                onClick = onReportCrowd,
                enabled = reportBlockedReason == null,
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Filled.Groups, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Report Crowd")
            }
        }
        if (reportBlockedReason != null) {
            Text(
                text = reportBlockedReason,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Why the user can't report this bar's crowd right now, or null if they can.
 * Only people at the bar can report, so the crowd info stays accurate.
 */
private fun reportBlockedReason(bar: Bar, metersAway: Double?): String? {
    if (metersAway == null) return "Turn on location to report the crowd here."
    if (metersAway <= reportRangeMeters(bar)) return null
    val feetAway = metersAway / 0.3048
    val away = if (feetAway < 1000) "${feetAway.toInt()} ft" else "%.1f mi".format(metersAway / METERS_PER_MILE)
    return "You're $away away. You can report the crowd once you're at ${bar.name}."
}

/**
 * Opens walking directions in the Google Maps app (or the browser if Maps
 * isn't installed). This uses a plain link, so it works without an API key.
 */
private fun openWalkingDirections(context: Context, bar: Bar) {
    val destination = Uri.encode("${bar.name}, ${bar.address}")
    val uri = Uri.parse(
        "https://www.google.com/maps/dir/?api=1&destination=$destination&travelmode=walking"
    )
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, uri))
    } catch (e: ActivityNotFoundException) {
        // No app can open links (very unlikely). Nothing else we can do.
    }
}

// ---------------------------------------------------------------------------
// Info sections
// ---------------------------------------------------------------------------

@Composable
private fun InfoCard(bar: Bar, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            InfoRow(icon = { Icon(Icons.Filled.Place, contentDescription = "Address") }, text = bar.address)
            HorizontalDivider()
            InfoRow(icon = { Icon(Icons.Filled.Schedule, contentDescription = "Hours") }, text = "Today: ${bar.hours}")
        }
    }
}

@Composable
private fun InfoRow(icon: @Composable () -> Unit, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        icon()
        Spacer(Modifier.width(12.dp))
        Text(text = text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun DealsSection(
    deals: List<Deal>,
    closedToday: Boolean = false,
    socials: Map<String, String> = emptyMap(),
    socialsSearchUrl: String = "",
    modifier: Modifier = Modifier,
) {
    // Today's deals on the page; the rest of the week in a pop-up, one section per day.
    var showWeek by rememberSaveable { mutableStateOf(false) }
    val today = remember { LocalDate.now().dayOfWeek }
    val todaysDeals = if (closedToday) emptyList() else dealsOn(deals, today)
    val restOfWeek = upcomingDealsByDay(deals, today)
    val nextUp = if (todaysDeals.isEmpty()) nextDealsDay(deals, today) else null

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle("Today's Deals")
        if (todaysDeals.isEmpty()) {
            Text(
                text = when {
                    deals.isEmpty() && closedToday -> "Closed today."
                    deals.isEmpty() -> "No deals listed right now."
                    closedToday -> "Closed today, so no deals today."
                    else -> "No deals today."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (deals.isEmpty()) {
            SocialsSuggestion(socials = socials, searchUrl = socialsSearchUrl)
        }
        todaysDeals.forEach { deal -> DealCard(deal) }
        nextUp?.let { (day, nextDeals) ->
            Text(
                text = if (day == "Tomorrow") "Tomorrow's deals:" else "$day deals:",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp),
            )
            nextDeals.forEach { deal -> DealCard(deal) }
        }
        if (restOfWeek.isNotEmpty()) {
            OutlinedButton(onClick = { showWeek = true }, modifier = Modifier.fillMaxWidth()) {
                Text("See deals for the rest of the week")
            }
        }

    }

    if (showWeek) {
        AlertDialog(
            onDismissRequest = { showWeek = false },
            title = { Text("This week's deals") },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 480.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    restOfWeek.forEach { (day, dayDeals) ->
                        Text(
                            text = if (day == "Every day") "Every day:" else "$day deals:",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                        dayDeals.forEach { deal -> DealCard(deal) }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showWeek = false }) { Text("Close") }
            },
        )
    }
}

/** No deals found anywhere: point people to the bar's socials (or a search for them). */
@Composable
private fun SocialsSuggestion(socials: Map<String, String>, searchUrl: String) {
    val context = LocalContext.current
    val buttons = socialButtons(socials)
    Text(
        text = "We recommend checking their Instagram and other socials.",
        style = MaterialTheme.typography.bodyMedium,
    )
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (buttons.isEmpty()) {
            if (searchUrl.isNotBlank()) {
                OutlinedButton(onClick = { openLink(context, searchUrl) }) { Text("Find their Instagram") }
            }
        } else {
            buttons.forEach { (label, url) ->
                OutlinedButton(onClick = { openLink(context, url) }) { Text(label) }
            }
        }
    }
}

private fun openLink(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (e: ActivityNotFoundException) {
        // No browser or app can open it; nothing else to do
    }
}

@Composable
private fun DealCard(deal: Deal, isToday: Boolean = false) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Filled.LocalOffer,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = deal.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                val sameAsTitle = deal.description.lowercase().filter { it.isLetterOrDigit() } ==
                    deal.title.lowercase().filter { it.isLetterOrDigit() }
                if (deal.description.isNotBlank() && !sameAsTitle) {
                    Text(
                        text = deal.description,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Text(
                    text = (if (isToday) "Today · " else "") + "${deal.dayOfWeek} · ${deal.timeWindow}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = if (isToday) FontWeight.Bold else null,
                )
            }
        }
    }
}

@Composable
private fun PopularDrinksSection(drinks: List<String>) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SectionTitle("Popular Drinks", modifier = Modifier.padding(horizontal = 16.dp))
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            drinks.forEach { drink ->
                SuggestionChip(onClick = {}, label = { Text(drink) })
            }
        }
    }
}

@Composable
private fun ReviewCard(review: Review, modifier: Modifier = Modifier) {
    val author = MockData.getUser(review.userId)?.username ?: "Anonymous"

    Card(modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = author,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = review.postedAgo,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row {
                repeat(5) { index ->
                    Icon(
                        imageVector = Icons.Filled.Star,
                        contentDescription = null,
                        tint = if (index < review.rating) Color(0xFFFFB300) else MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
            Text(text = review.text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        modifier = modifier,
    )
}

// ---------------------------------------------------------------------------
// Crowd report dialog (AC-09)
// ---------------------------------------------------------------------------

/** Tapping a level reports it and closes the dialog right away. */
@Composable
private fun CrowdReportDialog(
    currentLevel: CrowdLevel?,
    onLevelChosen: (CrowdLevel) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("How busy is it?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Let others know what the crowd and line look like right now.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                CrowdLevel.entries.forEach { level ->
                    CrowdOption(
                        level = level,
                        isCurrent = level == currentLevel,
                        onClick = { onLevelChosen(level) },
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun CrowdOption(level: CrowdLevel, isCurrent: Boolean, onClick: () -> Unit) {
    val wait = BarsViewModel.estimatedWaitMinutes(level)
    val waitText = if (wait == 0) "No line" else "About $wait min wait"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(16.dp)
                .clip(CircleShape)
                .background(crowdColor(level))
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(text = level.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(
                text = waitText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (isCurrent) {
            Text(
                text = "Current",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun BarDetailsScreenPreview() {
    MaterialTheme {
        BarDetailsScreen(
            bar = MockData.bars.first(),
            isFavorite = true,
            photoUrls = emptyList(),
            metersAway = 10.0,
            onBack = {},
            onToggleFavorite = {},
            onReportCrowd = {},
            onAddToCrawl = {},
            onOpenPlanner = {},
        )
    }
}
