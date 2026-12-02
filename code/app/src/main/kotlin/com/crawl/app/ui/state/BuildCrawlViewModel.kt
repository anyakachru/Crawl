package com.crawl.app.ui.state

import androidx.lifecycle.ViewModel
import com.crawl.app.data.Bar
import com.crawl.app.data.BarCategory
import com.crawl.app.data.BuiltCrawl
import com.crawl.app.data.CrawlRequest
import com.crawl.app.data.MADISON_AREAS
import com.crawl.app.data.METERS_PER_MILE
import com.crawl.app.data.buildCrawl
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

val WALK_CHOICES_LIST = listOf(
    "½ mi" to 0.5 * METERS_PER_MILE,
    "1 mi" to 1.0 * METERS_PER_MILE,
    "2 mi" to 2.0 * METERS_PER_MILE,
    "No limit" to null,
)

data class BuildCrawlUiState(
    val stops: Int = 4,
    val vibeNames: List<String> = emptyList(),
    val startId: String = "my_location",
    val endId: String = "anywhere",
    val walkChoice: Int = 1,
    val result: BuiltCrawl? = null,
    val noBarsFound: Boolean = false,
    val showReplaceDialog: Boolean = false
)

class BuildCrawlViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(BuildCrawlUiState())
    val uiState: StateFlow<BuildCrawlUiState> = _uiState.asStateFlow()

    fun setStops(stops: Int) {
        _uiState.update { it.copy(stops = stops) }
        clearResult()
    }

    fun toggleVibe(vibe: String) {
        _uiState.update { state ->
            val newVibes = if (vibe in state.vibeNames) {
                state.vibeNames - vibe
            } else {
                state.vibeNames + vibe
            }
            state.copy(vibeNames = newVibes)
        }
        clearResult()
    }

    fun setStartId(startId: String) {
        _uiState.update { it.copy(startId = startId) }
        clearResult()
    }

    fun setEndId(endId: String) {
        _uiState.update { it.copy(endId = endId) }
        clearResult()
    }

    fun setWalkChoice(walkChoice: Int) {
        _uiState.update { it.copy(walkChoice = walkChoice) }
        clearResult()
    }

    fun clearResult() {
        _uiState.update { it.copy(result = null, noBarsFound = false) }
    }

    fun setShowReplaceDialog(show: Boolean) {
        _uiState.update { it.copy(showReplaceDialog = show) }
    }

    fun buildCrawl(
        bars: List<Bar>,
        vibesOf: (Bar) -> Set<BarCategory>,
        shuffle: Boolean,
        hereLatitude: Double?,
        hereLongitude: Double?
    ) {
        val state = _uiState.value
        val vibes = state.vibeNames.map(BarCategory::valueOf).toSet()
        val startLatLon = when (state.startId) {
            "my_location" -> if (hereLatitude != null && hereLongitude != null) hereLatitude to hereLongitude else null
            else -> MADISON_AREAS.find { it.id == state.startId }?.let { it.latitude to it.longitude }
        }
        if (startLatLon == null) return

        val endArea = MADISON_AREAS.find { it.id == state.endId }
        val request = CrawlRequest(
            stops = state.stops,
            vibes = vibes,
            startLat = startLatLon.first,
            startLng = startLatLon.second,
            endLat = endArea?.latitude,
            endLng = endArea?.longitude,
            maxWalkMeters = WALK_CHOICES_LIST.getOrNull(state.walkChoice)?.second
        )
        val built = buildCrawl(bars, request, vibesOf, shuffle = shuffle)
        _uiState.update {
            it.copy(
                result = built,
                noBarsFound = built == null
            )
        }
    }
}
