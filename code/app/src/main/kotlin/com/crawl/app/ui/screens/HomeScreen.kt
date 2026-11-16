package com.crawl.app.ui.screens

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.crawl.app.data.Bar
import com.crawl.app.data.Crawl
import com.crawl.app.data.MockData
import com.crawl.app.ui.components.FeaturedBarCard
import androidx.compose.runtime.collectAsState
import androidx.lifecycle.viewmodel.compose.viewModel
import com.crawl.app.ui.state.AuthViewModel

@Composable
fun HomeScreen(
    onBarClick: (barId: String) -> Unit,
    onCrawlClick: (crawlId: String) -> Unit,
    onBrowseClick: () -> Unit,
    onStartCrawlClick: () -> Unit,
    modifier: Modifier = Modifier,
    featuredBars: List<Bar> = MockData.featuredBars(),
    trendingCrawls: List<Crawl> = MockData.trendingCrawls(),
    authViewModel: AuthViewModel = viewModel(),
) {
    val context = LocalContext.current
    val sharedPrefs = remember {
        context.getSharedPreferences("crawl_prefs", Context.MODE_PRIVATE)
    }
    var isDismissed by rememberSaveable {
        mutableStateOf(sharedPrefs.getBoolean("hero_dismissed", false))
    }

    val currentUser by authViewModel.currentUser.collectAsState()
    val activeDisplayName = currentUser?.displayName?.takeIf { it.isNotBlank() } ?: MockData.currentUser.displayName
    val firstName = activeDisplayName.substringBefore(" ")

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        if (!isDismissed) {
            item {
                HeroBanner(
                    userName = firstName,
                    onStartCrawlClick = onStartCrawlClick,
                    onDismiss = {
                        isDismissed = true
                        sharedPrefs.edit().putBoolean("hero_dismissed", true).apply()
                    },
                )
            }
        }

        item {
            SectionHeader(title = "Featured Bars", actionLabel = "See all", onAction = onBrowseClick)
            Spacer(Modifier.height(8.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(featuredBars, key = { it.id }) { bar ->
                    FeaturedBarCard(bar = bar, onClick = { onBarClick(bar.id) })
                }
            }
        }

        item {
            SectionHeader(title = "Trending Crawls")
        }

        items(trendingCrawls, key = { it.id }) { crawl ->
            TrendingCrawlCard(
                crawl = crawl,
                onClick = { onCrawlClick(crawl.id) },
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
    }
}

@Composable
private fun HeroBanner(
    userName: String,
    onStartCrawlClick: () -> Unit,
    onDismiss: () -> Unit,
) {
    val gradient = Brush.linearGradient(
        listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary)
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(gradient)
            .padding(20.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Hey $userName 👋",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Dismiss",
                        tint = MaterialTheme.colorScheme.onPrimary,
                    )
                }
            }
            Text(
                text = "Where's the night taking you?",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimary,
            )
            Text(
                text = "Live crowd levels, tonight's specials, and crawl plans for Madison.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f),
            )
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onStartCrawlClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.onPrimary,
                    contentColor = MaterialTheme.colorScheme.primary,
                ),
            ) {
                Text("Plan a Crawl", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String, actionLabel: String? = null, onAction: () -> Unit = {}) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )
        if (actionLabel != null) {
            TextButton(onClick = onAction) { Text(actionLabel) }
        }
    }
}

@Composable
private fun TrendingCrawlCard(crawl: Crawl, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val stops = MockData.barsInCrawl(crawl)
    val creator = MockData.getUser(crawl.createdByUserId)?.username ?: ""
    val hours = crawl.totalMinutes / 60
    val mins = crawl.totalMinutes % 60
    val duration = if (mins == 0) "${hours}h" else "${hours}h ${mins}m"

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = crawl.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = crawl.date,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = stops.joinToString("  →  ") { it.name },
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row {
                Text(
                    text = "${stops.size} stops · $duration · ~\$${crawl.totalCost}/person",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = creator,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HomeScreenPreview() {
    MaterialTheme {
        HomeScreen(onBarClick = {}, onCrawlClick = {}, onBrowseClick = {}, onStartCrawlClick = {})
    }
}
