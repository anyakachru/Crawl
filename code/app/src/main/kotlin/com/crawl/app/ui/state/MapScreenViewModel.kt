package com.crawl.app.ui.state

import androidx.lifecycle.ViewModel
import com.google.android.gms.maps.model.LatLng
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class MapScreenUiState(
    val selectedBarId: String? = null,
    val myCrawlMode: Boolean = false,
    val directionsFrom: LatLng? = null
)

class MapScreenViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(MapScreenUiState())
    val uiState: StateFlow<MapScreenUiState> = _uiState.asStateFlow()

    fun selectBar(barId: String?) {
        _uiState.update { it.copy(selectedBarId = barId) }
    }

    fun toggleMyCrawlMode() {
        _uiState.update { it.copy(myCrawlMode = !it.myCrawlMode) }
    }

    fun setDirectionsFrom(latLng: LatLng?) {
        _uiState.update { it.copy(directionsFrom = latLng) }
    }
}
