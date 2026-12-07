package com.crawl.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.crawl.app.data.Bar
import com.crawl.app.data.BarCategory
import com.crawl.app.data.MockData
import com.crawl.app.ui.components.BarListCard
import com.crawl.app.data.LiveDeal
import com.crawl.app.data.dealsForBar
import com.crawl.app.ui.state.BrowseViewModel

/*
 * BrowseScreen  (AC-05)
 *
 * Managed by BrowseViewModel.
 */

@Composable
fun BrowseScreen(
    bars: List<Bar>,
    onBarClick: (barId: String) -> Unit,
    modifier: Modifier = Modifier,
    liveDeals: List<LiveDeal> = emptyList(),   // from Firestore; empty = mock deals
    favoriteBarIds: Set<String> = emptySet(),
    onToggleFavorite: (barId: String) -> Unit = {},
    viewModel: BrowseViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val query = uiState.query
    val selectedCategories = uiState.selectedCategories
    val showOnlyFavorites = uiState.showOnlyFavorites

    val results = remember(bars, query, selectedCategories, showOnlyFavorites, favoriteBarIds) {
        viewModel.filterBars(bars, favoriteBarIds)
    }

    Column(modifier = modifier.fillMaxSize()) {
        Text(
            text = "Browse Bars",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp),
        )

        OutlinedTextField(
            value = query,
            onValueChange = { viewModel.setQuery(it) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            placeholder = { Text("Search bars, drinks, vibes…") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { viewModel.setQuery("") }) {
                        Icon(Icons.Filled.Clear, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(50),
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                FilterChip(
                    selected = selectedCategories.isEmpty() && !showOnlyFavorites,
                    onClick = { viewModel.clearFilters() },
                    label = { Text("All") },
                )
            }
            item {
                FilterChip(
                    selected = showOnlyFavorites,
                    onClick = { viewModel.toggleShowOnlyFavorites() },
                    label = { Text("Favorites") },
                    leadingIcon = { Icon(Icons.Filled.Favorite, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
            }
            items(BarCategory.entries) { category ->
                FilterChip(
                    selected = category in selectedCategories && !showOnlyFavorites,
                    onClick = { viewModel.toggleCategory(category) },
                    label = { Text(category.label) },
                )
            }
        }

        Text(
            text = "${results.size} ${if (results.size == 1) "bar" else "bars"}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )

        if (results.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.TopCenter,
            ) {
                Text(
                    text = if (bars.isEmpty()) "Finding bars near you…"
                    else "No bars match that search. Try another search or clear the filter.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(results, key = { it.id }) { bar ->
                    BarListCard(
                        bar = bar,
                        onClick = { onBarClick(bar.id) },
                        topDeal = dealsForBar(bar, liveDeals).firstOrNull()?.let {
                            "${it.title} · ${it.dayOfWeek}"
                        },
                        isFavorite = bar.id in favoriteBarIds,
                        onToggleFavorite = { onToggleFavorite(bar.id) },
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun BrowseScreenPreview() {
    MaterialTheme {
        BrowseScreen(bars = MockData.bars, onBarClick = {})
    }
}
