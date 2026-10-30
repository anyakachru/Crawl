package com.crawl.app.ui.state

import androidx.lifecycle.ViewModel
import com.crawl.app.data.Bar
import com.crawl.app.data.CrowdLevel
import com.crawl.app.data.MockData
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/*
 * BarsViewModel  (AC-06, AC-07, AC-08, AC-09)
 *
 * Shared state for bars across the whole app. There's one instance for the
 * activity, created in CrawlApp, so Map, Bar Details, Home, and Profile all
 * see the same favorites and crowd reports.
 *
 * Bars come from MockData for now.
 */
/* Generated with the assistance of Claude Code */ // used to help debug parts of this file
class BarsViewModel : ViewModel() {

    private val _bars = MutableStateFlow(MockData.bars)
    val bars: StateFlow<List<Bar>> = _bars.asStateFlow()

    private val _favoriteBarIds = MutableStateFlow(MockData.currentUser.favoriteBarIds.toSet())
    val favoriteBarIds: StateFlow<Set<String>> = _favoriteBarIds.asStateFlow()

    // Bars the user tapped "Add to Crawl" on, in the order they were added.
    // TODO (Anya): have CrawlPlannerScreen read this list.
    private val _crawlBarIds = MutableStateFlow<List<String>>(emptyList())
    val crawlBarIds: StateFlow<List<String>> = _crawlBarIds.asStateFlow()

    fun getBar(barId: String): Bar? = _bars.value.find { it.id == barId }

    fun toggleFavorite(barId: String) {
        _favoriteBarIds.update { favorites ->
            if (barId in favorites) favorites - barId else favorites + barId
        }
    }

    /** Called from the Report Crowd dialog. Updates the bar everywhere it's shown. */
    fun reportCrowd(barId: String, level: CrowdLevel) {
        _bars.update { bars ->
            bars.map { bar ->
                if (bar.id == barId) {
                    bar.copy(crowdLevel = level, waitMinutes = estimatedWaitMinutes(level))
                } else {
                    bar
                }
            }
        }
    }

    fun addToCrawl(barId: String) {
        _crawlBarIds.update { stops -> if (barId in stops) stops else stops + barId }
    }

    companion object {
        /** Rough line wait to show after a crowd report. */
        fun estimatedWaitMinutes(level: CrowdLevel): Int = when (level) {
            CrowdLevel.LOW -> 0
            CrowdLevel.MEDIUM -> 10
            CrowdLevel.HIGH -> 25
        }
    }
}
