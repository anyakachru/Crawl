package com.crawl.app.ui.state

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.crawl.app.data.Bar
import com.crawl.app.data.BarSource
import com.crawl.app.data.Crawl
import com.crawl.app.data.CrawlStatus
import com.crawl.app.data.CrawlStop
import com.crawl.app.data.CrowdLevel
import com.crawl.app.data.MockBarSource
import com.crawl.app.data.MockData
import com.crawl.app.data.PlacesBarSource
import com.cs407.crawl.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Job

/*
 * BarsViewModel  (AC-06, AC-07, AC-08, AC-09)
 *
 * Shared state for bars across the whole app. There's one instance for the
 * activity, created in CrawlApp, so Map, Bar Details, Home, and Profile all
 * see the same favorites and crowd reports.
 *
 * If MAPS_API_KEY is set in local.properties we load live bars from Google
 * Places. Otherwise (or if Places fails) we use MockData.
 */
 //Generated with the assistance of gemeni */ // used to helped wiht connecting the mockdata to the
 // viewmodel, comments, and getting the shared state for bars across the whole app. Used to
 //debug and restucutre code once finshed to give polish look and easy readablity
// AI usage: I had AI help me build out some of these features (loading map
// preview photos) and help me debug what was already here.
class BarsViewModel(application: Application) : AndroidViewModel(application) {

    val isUsingLiveData: Boolean = BuildConfig.MAPS_API_KEY.isNotBlank()

    private val source: BarSource =
        if (isUsingLiveData) PlacesBarSource(application, BuildConfig.MAPS_API_KEY)
        else MockBarSource()

    // Start with mock bars so the screens are never empty while Places loads.
    private val _bars = MutableStateFlow(MockData.bars)
    val bars: StateFlow<List<Bar>> = _bars.asStateFlow()

    private val _favoriteBarIds = MutableStateFlow(MockData.currentUser.favoriteBarIds.toSet())
    val favoriteBarIds: StateFlow<Set<String>> = _favoriteBarIds.asStateFlow()

    // Bars the user tapped "Add to Crawl" on, in the order they were added.
    // TODO (Anya): have CrawlPlannerScreen read this list.
    private val _crawlBarIds = MutableStateFlow<List<String>>(emptyList())
    val crawlBarIds: StateFlow<List<String>> = _crawlBarIds.asStateFlow()

    private val _savedCrawls = MutableStateFlow<List<Crawl>>(MockData.savedCrawls())
    val savedCrawls: StateFlow<List<Crawl>> = _savedCrawls.asStateFlow()

     private var loadJob: Job? = null


    init {
        refreshBars()
    }

    /** Loads the bar list. Runs at startup and again after the user allows location. */
    fun refreshBars() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            try {
                val loaded = source.loadBars()
                if (loaded.isNotEmpty()) _bars.value = loaded
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Usually a bad/missing API key or no internet. Keep the mock bars.
                Log.w(TAG, "Couldn't load bars, using mock data instead", e)
            }
        }
    }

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

    fun removeFromCrawl(barId: String) {
        _crawlBarIds.update { stops -> stops - barId }
    }
   
    fun moveCrawlStop(fromIndex: Int, toIndex: Int) {
        _crawlBarIds.update { stops ->
            if (fromIndex in stops.indices && toIndex in stops.indices) {
                stops.toMutableList().apply {
                    val item = removeAt(fromIndex)
                    add(toIndex, item)
                }
            } else {
                stops
            }
        }
    }


// Map pin preview photos, cached so re-tapping a pin doesn't re-fetch it.
    private val coverPhotoUrls = mutableMapOf<String, String?>()

    /** One photo for the Map's pin preview card (fetches just 1 to keep Places costs down). */
    suspend fun loadCoverPhotoUrl(barId: String): String? {
        if (barId in coverPhotoUrls) return coverPhotoUrls[barId]
        val url = try {
            source.loadPhotoUrls(barId, max = 1).firstOrNull()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Couldn't load cover photo for $barId", e)
            return null // don't cache failures; try again next tap
        }
        // Only remember real photos: "no photo" may just mean the bar list hasn't loaded yet.
        if (url != null) coverPhotoUrls[barId] = url
        return url
    }
    
    fun saveCrawl(
        name: String,
        existingCrawlId: String? = null,
        barIds: List<String> = _crawlBarIds.value
    ): Crawl {
        val dateFormat = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
        val dateStr = dateFormat.format(Date())
        val stops = barIds.mapIndexed { index, id ->
            CrawlStop(
                barId = id,
                order = index + 1,
                arrivalTime = "${8 + index}:00 PM",
                estimatedStayMinutes = 45,
                estimatedCost = 15,
            )
        }

        val existingInUserList = _savedCrawls.value.find { it.id == existingCrawlId }
        val existingInMockList = if (existingInUserList == null && existingCrawlId != null) {
            MockData.savedCrawls().find { it.id == existingCrawlId }
        } else null

        if (existingInUserList != null) {
            val updatedCrawl = existingInUserList.copy(
                name = name.ifBlank { existingInUserList.name },
                stops = stops,
            )
            _savedCrawls.update { list ->
                list.map { if (it.id == existingCrawlId) updatedCrawl else it }
            }
            return updatedCrawl
        } else if (existingInMockList != null) {
            val updatedCrawl = existingInMockList.copy(
                name = name.ifBlank { existingInMockList.name },
                stops = stops,
            )
            _savedCrawls.update { list -> listOf(updatedCrawl) + list.filter { it.id != existingCrawlId } }
            return updatedCrawl
        } else {
            val crawlId = "crawl_${System.currentTimeMillis()}"
            val newCrawl = Crawl(
                id = crawlId,
                name = name.ifBlank { "My Bar Crawl" },
                createdByUserId = MockData.currentUser.id,
                date = dateStr,
                stops = stops,
                status = CrawlStatus.PLANNED,
            )
            _savedCrawls.update { list -> listOf(newCrawl) + list }
            return newCrawl
        }
    }

    fun loadCrawl(crawlId: String) {
        val crawl = _savedCrawls.value.find { it.id == crawlId }
            ?: MockData.savedCrawls().find { it.id == crawlId }
        if (crawl != null) {
            _crawlBarIds.value = crawl.stops.map { it.barId }
        }
    }

    fun clearCrawl() {
        _crawlBarIds.value = emptyList()
    }

    suspend fun loadPhotoUrls(barId: String): List<String> =
        try {
            source.loadPhotoUrls(barId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Couldn't load photos for $barId", e)
            emptyList()
        }

    companion object {
        private const val TAG = "BarsViewModel"

        /** Rough line wait to show after a crowd report. */
        fun estimatedWaitMinutes(level: CrowdLevel): Int = when (level) {
            CrowdLevel.LOW -> 0
            CrowdLevel.MEDIUM -> 10
            CrowdLevel.HIGH -> 25
        }
    }
}
