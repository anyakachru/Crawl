package com.crawl.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.crawl.app.data.Bar
import com.crawl.app.data.CrowdLevel
import com.crawl.app.ui.theme.cardBorder

/*
 * Small reusable pieces for showing a bar. Used by Home and Browse, and
 * anyone else is welcome to reuse them (Map preview card, Profile favorites).
 */

/** Fixed traffic-light colors so crowd level reads the same in light & dark mode. */
fun crowdColor(level: CrowdLevel): Color = when (level) {
    CrowdLevel.LOW -> Color(0xFF2E7D32)
    CrowdLevel.MEDIUM -> Color(0xFFF9A825)
    CrowdLevel.HIGH -> Color(0xFFC62828)
}

/** Pin fill for a bar nobody is checked in at yet: beige-white on the dark map, mid gray on the light map. */
fun noCrowdDataColor(isDarkTheme: Boolean): Color =
    if (isDarkTheme) Color(0xFFF2EBDD) else Color(0xFF9E9E9E)

/**
 * Map pin color from real crowd data (check-ins + recent reports, see BarsViewModel):
 * no data yet = noCrowdDataColor(), then green / yellow / red. Never uses mock crowd levels.
 */
fun crowdPinColor(bar: Bar, isDarkTheme: Boolean): Color =
    if (bar.hasCrowdData) crowdColor(bar.crowdLevel) else noCrowdDataColor(isDarkTheme)

/** Where a bar's crowd level came from, e.g. "6 here · 2 reports". */
fun crowdSourceText(bar: Bar): String = listOfNotNull(
    bar.peopleHere.takeIf { it > 0 }?.let { "$it here" },
    bar.recentReports.takeIf { it > 0 }?.let { if (it == 1) "1 report" else "$it reports" },
).joinToString(" · ")

/** Screen-reader text matching crowdPinColor(). */
fun crowdPinLabel(bar: Bar): String =
    if (bar.hasCrowdData) "${bar.crowdLevel.label} crowd, ${crowdSourceText(bar)}" else "no crowd data yet"

fun priceString(level: Int): String = "$".repeat(level.coerceIn(1, 3))

/**
 * The "Medium · 6 here · 2 reports" chip for a bar. Shows nothing without real
 * crowd data (same rule as the no-data map pin), so we never show a guess.
 */
@Composable
fun CrowdBadge(bar: Bar, modifier: Modifier = Modifier) {
    if (!bar.hasCrowdData) return
    CrowdChip(bar.crowdLevel, crowdSourceText(bar), modifier)
}

@Composable
fun CrowdBadge(level: CrowdLevel, waitMinutes: Int, modifier: Modifier = Modifier) {
    CrowdChip(level, if (waitMinutes <= 0) "No line" else "~$waitMinutes min", modifier)
}

@Composable
private fun CrowdChip(level: CrowdLevel, detail: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(crowdColor(level))
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = "${level.label} · $detail",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun RatingRow(rating: Double, reviewCount: Int, modifier: Modifier = Modifier) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = Icons.Filled.Star,
            contentDescription = null,
            tint = Color(0xFFFFB300),
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(2.dp))
        Text(
            text = "%.1f (%d)".format(rating, reviewCount),
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

/**
 * Loads one cover photo URL for a bar (Google Places). CrawlNavHost provides
 * BarsViewModel.loadCoverPhotoUrl here, so any bar image in the app can show
 * the real photo without each screen passing a loader down.
 */
val LocalBarPhotoLoader = staticCompositionLocalOf<suspend (barId: String) -> String?> { { null } }

/**
 * A bar's cover photo. Shows the bar's initial on a tinted box while the photo
 * loads, or if the bar has no photo.
 */
@Composable
fun BarImagePlaceholder(bar: Bar, modifier: Modifier = Modifier, height: Dp = 120.dp) {
    BarCoverPhoto(
        bar = bar,
        letterStyle = MaterialTheme.typography.displaySmall,
        modifier = modifier
            .fillMaxWidth()
            .height(height),
    )
}

/** The photo (or initial) inside any shape/size the caller gives it. */
@Composable
private fun BarCoverPhoto(bar: Bar, letterStyle: TextStyle, modifier: Modifier = Modifier) {
    val loadPhotoUrl = LocalBarPhotoLoader.current
    // Reloads when the bar changes (e.g. the planner's first stop is reordered);
    // without resetting `value`, the old bar's photo would stay.
    val photoUrl by produceState(bar.imageUrls.firstOrNull(), bar.id) {
        value = bar.imageUrls.firstOrNull() ?: loadPhotoUrl(bar.id)
    }

    Box(
        modifier = modifier.background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = bar.name.firstOrNull()?.toString().orEmpty(),
            style = letterStyle,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        if (photoUrl != null) {
            AsyncImage(
                model = photoUrl,
                contentDescription = "Photo of ${bar.name}",
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        }
    }
}

/** Compact card for horizontal carousels (Home "Featured Bars"). */
@Composable
fun FeaturedBarCard(bar: Bar, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier
            .width(200.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = cardBorder(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        BarImagePlaceholder(bar, height = 110.dp)
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = bar.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            RatingRow(bar.rating, bar.reviewCount)
            CrowdBadge(bar)
        }
    }
}

/** Full-width card for vertical lists (Browse). */
@Composable
fun BarListCard(
    bar: Bar,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    topDeal: String? = null,
    isFavorite: Boolean = false,
    // Tapping the heart adds/removes the bar from favorites without opening it.
    onToggleFavorite: () -> Unit = {},
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = cardBorder(),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Row(
            Modifier.padding(start = 12.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BarCoverPhoto(
                bar = bar,
                letterStyle = MaterialTheme.typography.headlineMedium,
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(12.dp)),
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                Text(
                    text = bar.categories.joinToString(" · ") { it.label },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                CrowdBadge(bar)
                if (topDeal != null) {
                    Text(
                        text = "🔥 $topDeal",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            IconButton(onClick = onToggleFavorite, modifier = Modifier.align(Alignment.Top)) {
                Icon(
                    imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    contentDescription = if (isFavorite) "Remove ${bar.name} from favorites" else "Add ${bar.name} to favorites",
                    tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}
