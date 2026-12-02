package com.crawl.app.ui.screens

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.crawl.app.data.Bar
import com.crawl.app.ui.state.CrawlSummaryViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CrawlSummaryScreen(
    bars: List<Bar> = emptyList(),
    crawlBarIds: List<String> = emptyList(),
    onBackToPlannerClicked: () -> Unit = {},
    viewModel: CrawlSummaryViewModel = viewModel(),
) {
    val context = LocalContext.current
    val itineraryBars = remember(crawlBarIds, bars) {
        crawlBarIds.mapNotNull { id -> bars.find { it.id == id } ?: com.crawl.app.data.MockData.getBar(id) }
    }

    val uiState by viewModel.uiState.collectAsState()
    val completedIndices = uiState.completedIndices

    LaunchedEffect(crawlBarIds) {
        viewModel.initCompletedIndices(setOf(0).filter { it < itineraryBars.size }.toSet())
    }

    val totalMinutes = itineraryBars.size * 45
    val hours = totalMinutes / 60
    val mins = totalMinutes % 60
    val durationText = if (hours == 0) "$mins mins" else if (mins == 0) "$hours hrs" else "$hours hrs $mins mins"

    val isAllCompleted = itineraryBars.isNotEmpty() && completedIndices.size == itineraryBars.size
    val statusText = if (isAllCompleted) "Status: Completed 🎉" else "Status: In Progress"

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Crawl Summary", fontWeight = FontWeight.Bold) },
            )
        },
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(paddingValues)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            // Completion Banner
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (isAllCompleted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Complete",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(36.dp),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Friday Night Crawl",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Stats Metrics
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MetricCard(
                    label = "Bars Visited",
                    value = "${completedIndices.size} / ${itineraryBars.size} bars",
                    modifier = Modifier.weight(1f),
                )
                MetricCard(
                    label = "Total Time",
                    value = durationText,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "Route Breakdown (Tap to check/uncheck stops)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Dynamic Timeline Items with interactive checkmarks
            if (itineraryBars.isEmpty()) {
                Text(
                    text = "No bars in this crawl yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            } else {
                itineraryBars.forEachIndexed { index, bar ->
                    val isDone = index in completedIndices
                    val subtitle = if (isDone) "Completed • 45 mins" else "Next Stop • Planned 45 mins"
                    SummaryStopRow(
                        title = "${index + 1}. ${bar.name}",
                        subtitle = subtitle,
                        isDone = isDone,
                        onClick = {
                            viewModel.toggleStopCompleted(index)
                        },
                    )
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Share & Navigation Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        Toast.makeText(context, "Crawl link copied to clipboard!", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Default.Share, contentDescription = "Share", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share Crawl")
                }

                Button(
                    onClick = onBackToPlannerClicked,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Edit Planner")
                }
            }
        }
    }
}

@Composable
fun MetricCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(text = label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = value, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun SummaryStopRow(
    title: String,
    subtitle: String,
    isDone: Boolean,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = if (isDone) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant,
        ),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = null,
                tint = if (isDone) MaterialTheme.colorScheme.primary else Color.LightGray,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(text = title, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(text = subtitle, fontSize = 12.sp, color = Color.Gray)
            }
        }
    }
}
