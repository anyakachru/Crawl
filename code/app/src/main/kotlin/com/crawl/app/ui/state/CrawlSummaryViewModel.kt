package com.crawl.app.ui.state

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class CrawlSummaryUiState(
    val completedIndices: Set<Int> = emptySet()
)

class CrawlSummaryViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(CrawlSummaryUiState())
    val uiState: StateFlow<CrawlSummaryUiState> = _uiState.asStateFlow()

    fun initCompletedIndices(indices: Set<Int>) {
        if (_uiState.value.completedIndices.isEmpty()) {
            _uiState.update { it.copy(completedIndices = indices) }
        }
    }

    fun toggleStopCompleted(index: Int) {
        _uiState.update { state ->
            val updated = if (index in state.completedIndices) {
                state.completedIndices - index
            } else {
                state.completedIndices + index
            }
            state.copy(completedIndices = updated)
        }
    }
}
