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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.crawl.app.data.Bar
import com.crawl.app.data.BarCategory
import com.crawl.app.data.MockData
import com.crawl.app.ui.components.BarListCard
import com.crawl.app.data.LiveDeal
import com.crawl.app.data.dealsForBar

/*
 * BrowseScreen  (AC-05)
 *
 * Search field + category filter chips + vertical list of bar cards.
 * Typing filters live by name, address, drink, or category; supports multiple category filters at once; tapping a selected chip
 * removes that filter, while All clears all active filters. Tapping a card calls
 * onBarClick(barId), which the NavHost routes to Bar Details. The heart on each
 * card adds or removes that bar from favorites without leaving the list.
 */

@Composable
fun BrowseScreen(
    bars: List<Bar>,
    onBarClick: (barId: String) -> Unit,
    modifier: Modifier = Modifier,
    liveDeals: List<LiveDeal> = emptyList(),   // from Firestore; empty = mock deals
    favoriteBarIds: Set<String> = emptySet(),
    onToggleFavorite: (barId: String) -> Unit = {},
) {
    var query by rememberSaveable { mutableStateOf("") }
    var selectedCategories by remember {
        mutableStateOf(emptySet<BarCategory>())
    }
    var showOnlyFavorites by rememberSaveable { mutableStateOf(false) }

    val results = remember(bars, query, selectedCategories, showOnlyFavorites, favoriteBarIds) {
        val q = query.trim().lowercase()
        bars.filter { bar ->
            val matchesFavorites = !showOnlyFavorites || bar.id in favoriteBarIds
            val matchesCategory =
                selectedCategories.isEmpty() || bar.categories.any { it in selectedCategories }

            val matchesQuery =
                q.isEmpty() ||
                bar.name.lowercase().contains(q) ||
                bar.address.lowercase().contains(q) ||
                bar.popularDrinks.any { it.lowercase().contains(q) } ||
                bar.categories.any { it.label.lowercase().contains(q) }

            matchesFavorites && matchesCategory && matchesQuery
        }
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
            onValueChange = { query = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            placeholder = { Text("Search bars, drinks, vibes…") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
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
                    onClick = { 
                        selectedCategories = emptySet()
                        showOnlyFavorites = false
                    },
                    label = { Text("All") },
                )
            }
            item {
                FilterChip(
                    selected = showOnlyFavorites,
                    onClick = { showOnlyFavorites = !showOnlyFavorites },
                    label = { Text("Favorites") },
                    leadingIcon = { Icon(Icons.Filled.Favorite, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
            }
            items(BarCategory.entries) { category ->
                FilterChip(
                    selected = category in selectedCategories && !showOnlyFavorites,
                    onClick = {
                        showOnlyFavorites = false
                        selectedCategories =
                            if (category in selectedCategories) {
                                selectedCategories - category
                            } else {
                                selectedCategories + category
                            }
                    },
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
