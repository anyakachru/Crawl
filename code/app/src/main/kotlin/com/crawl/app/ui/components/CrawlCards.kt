package com.crawl.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.crawl.app.data.Crawl
import com.crawl.app.ui.theme.cardBorder

/*
 * CrawlCards.kt
 *
 * Small pieces for showing crawls with bar photos:
 *  - BarThumbnail: a bar's photo (from Google Places), or its first letter if
 *    there's no photo.
 *  - CrawlPhotoCard: a crawl row (first bar's photo, title, details) used by
 *    Profile's "Saved Crawls" and "Crawl History".
 */

/** A bar's photo in a rounded square. Falls back to the bar's first letter. */
@Composable
fun BarThumbnail(
    barId: String,
    barName: String,
    loadPhotoUrl: suspend (barId: String) -> String?,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
) {
    val photoUrl by produceState<String?>(null, barId) { value = loadPhotoUrl(barId) }

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.primary),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = barName.firstOrNull()?.uppercase().orEmpty(),
            color = MaterialTheme.colorScheme.onPrimary,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
        )
        if (photoUrl != null) {
            AsyncImage(
                model = photoUrl,
                contentDescription = "Photo of $barName",
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(size),
            )
        }
    }
}

/** A crawl in a list: its first bar's photo, a title, and a details line. Tap to open it. */
@Composable
fun CrawlPhotoCard(
    title: String,
    details: String,
    firstBarId: String?,
    firstBarName: String,
    loadPhotoUrl: suspend (barId: String) -> String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = cardBorder(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BarThumbnail(
                barId = firstBarId.orEmpty(),
                barName = firstBarName,
                loadPhotoUrl = { id -> if (id.isEmpty()) null else loadPhotoUrl(id) },
                size = 56.dp,
            )

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = details,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                )
            }

            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = "Open crawl",
                tint = MaterialTheme.colorScheme.secondary,
            )
        }
    }
}

/** Horizontal card for showing saved crawls in a LazyRow. */
@Composable
fun HorizontalSavedCrawlCard(
    crawl: Crawl,
    loadPhotoUrl: suspend (barId: String) -> String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val totalMinutes = crawl.totalMinutes
    val hours = totalMinutes / 60
    val mins = totalMinutes % 60
    val durationText = if (hours == 0) "$mins mins" else if (mins == 0) "$hours hrs" else "$hours hrs $mins mins"

    Card(
        modifier = modifier
            .width(200.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = cardBorder(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Photo of the crawl's first bar
                val firstStop = crawl.stops.minByOrNull { it.order }
                BarThumbnail(
                    barId = firstStop?.barId.orEmpty(),
                    barName = crawl.name,
                    loadPhotoUrl = { id -> if (id.isEmpty()) null else loadPhotoUrl(id) },
                    size = 36.dp,
                )

                Spacer(modifier = Modifier.width(10.dp))

                Text(
                    text = crawl.name,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "${crawl.stops.size} bars  •  Est. $durationText",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = crawl.date,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                fontSize = 11.sp
            )
        }
    }
}
