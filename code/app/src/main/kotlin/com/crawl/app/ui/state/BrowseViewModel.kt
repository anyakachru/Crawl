package com.crawl.app.ui.state

import androidx.lifecycle.ViewModel
import com.crawl.app.data.Bar
import com.crawl.app.data.BarCategory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class BrowseUiState(
    val query: String = "",
    val selectedCategories: Set<BarCategory> = emptySet(),
    val showOnlyFavorites: Boolean = false
)

class BrowseViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(BrowseUiState())
    val uiState: StateFlow<BrowseUiState> = _uiState.asStateFlow()

    fun setQuery(query: String) {
        _uiState.update { it.copy(query = query) }
    }

    fun toggleCategory(category: BarCategory) {
        _uiState.update { state ->
            val categories = if (category in state.selectedCategories) {
                state.selectedCategories - category
            } else {
                state.selectedCategories + category
            }
            state.copy(selectedCategories = categories, showOnlyFavorites = false)
        }
    }

    fun toggleShowOnlyFavorites() {
        _uiState.update { it.copy(showOnlyFavorites = !it.showOnlyFavorites) }
    }

    fun clearFilters() {
        _uiState.update { it.copy(query = "", selectedCategories = emptySet(), showOnlyFavorites = false) }
    }

    fun filterBars(bars: List<Bar>, favoriteBarIds: Set<String>): List<Bar> {
        val state = _uiState.value
        val q = state.query.trim().lowercase()
        return bars.filter { bar ->
            val matchesFavorites = !state.showOnlyFavorites || bar.id in favoriteBarIds
            val matchesCategory =
                state.selectedCategories.isEmpty() || bar.categories.any { it in state.selectedCategories }

            val matchesQuery =
                q.isEmpty() ||
                bar.name.lowercase().contains(q) ||
                bar.address.lowercase().contains(q) ||
                bar.popularDrinks.any { it.lowercase().contains(q) } ||
                bar.categories.any { it.label.lowercase().contains(q) }

            matchesFavorites && matchesCategory && matchesQuery
        }
    }
}
