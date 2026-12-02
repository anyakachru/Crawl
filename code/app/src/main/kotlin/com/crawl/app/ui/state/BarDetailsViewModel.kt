package com.crawl.app.ui.state

import androidx.lifecycle.ViewModel
import com.crawl.app.data.CrowdLevel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class BarDetailsUiState(
    val showCrowdDialog: Boolean = false,
    val selectedCrowdLevel: CrowdLevel? = null
)

class BarDetailsViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(BarDetailsUiState())
    val uiState: StateFlow<BarDetailsUiState> = _uiState.asStateFlow()

    fun setShowCrowdDialog(show: Boolean) {
        _uiState.update { it.copy(showCrowdDialog = show) }
    }

    fun setSelectedCrowdLevel(level: CrowdLevel?) {
        _uiState.update { it.copy(selectedCrowdLevel = level) }
    }
}
