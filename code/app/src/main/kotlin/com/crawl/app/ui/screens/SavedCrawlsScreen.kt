package com.crawl.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.crawl.app.data.Bar
import com.crawl.app.data.Crawl
import com.crawl.app.data.MockData
import com.crawl.app.ui.components.BarThumbnail
import com.crawl.app.ui.theme.cardBorder

/*
 * SavedCrawlsScreen
 *
 * Opened from "See all" next to Saved Crawls on Profile. Lists every saved
 * crawl with its first bar's photo, its bars in order, and the estimated
 * length. Tapping a crawl loads it into the Crawl Planner.
 */
@Composable
fun SavedCrawlsScreen(
    savedCrawls: List<Crawl>,
    bars: List<Bar>,
    onCrawlClick: (crawlId: String) -> Unit,
    onDeleteCrawl: (crawlId: String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    loadPhotoUrl: suspend (barId: String) -> String? = { null },
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "Saved Crawls",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        if (savedCrawls.isEmpty()) {
            item {
                Text(
                    text = "No saved crawls yet. Save one from the Crawl Planner.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }

        items(savedCrawls, key = { it.id }) { crawl ->
            SavedCrawlRow(
                crawl = crawl,
                bars = bars,
                loadPhotoUrl = loadPhotoUrl,
                onClick = { onCrawlClick(crawl.id) },
                onDelete = { onDeleteCrawl(crawl.id) }
            )
        }
    }
}

@Composable
private fun SavedCrawlRow(
    crawl: Crawl,
    bars: List<Bar>,
    loadPhotoUrl: suspend (barId: String) -> String?,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val stops = crawl.stops.sortedBy { it.order }
    // Live bar names when the bar is loaded, otherwise the sample data's name.
    val barNames = stops.map { stop ->
        bars.find { it.id == stop.barId }?.name ?: MockData.getBar(stop.barId)?.name ?: "Bar"
    }
    val totalMinutes = crawl.totalMinutes
    val hours = totalMinutes / 60
    val mins = totalMinutes % 60
    val duration = when {
        hours == 0 -> "$mins mins"
        mins == 0 -> "$hours hrs"
        else -> "$hours hrs $mins mins"
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = cardBorder(),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BarThumbnail(
                barId = stops.firstOrNull()?.barId.orEmpty(),
                barName = crawl.name,
                loadPhotoUrl = { id -> if (id.isEmpty()) null else loadPhotoUrl(id) },
                size = 64.dp,
            )

            Spacer(Modifier.width(14.dp))

            Column(Modifier.weight(1f)) {
                Text(
                    text = crawl.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = barNames.joinToString(" → "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${stops.size} bars  •  Est. $duration  •  ${crawl.date}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Delete ${crawl.name}",
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}
