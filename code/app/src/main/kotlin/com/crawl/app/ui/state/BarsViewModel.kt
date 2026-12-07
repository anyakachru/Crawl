package com.crawl.app.ui.state

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.crawl.app.data.AuthRepository
import com.crawl.app.data.Bar
import com.crawl.app.data.BarSource
import com.crawl.app.data.Crawl
import com.crawl.app.data.CrawlRepository
import com.crawl.app.data.CrawlStatus
import com.crawl.app.data.CrawlStop
import com.crawl.app.data.CrowdLevel
import com.crawl.app.data.CrowdRepository
import com.crawl.app.data.LiveDealsRepository
import com.crawl.app.data.MockBarSource
import com.crawl.app.data.MockData
import com.crawl.app.data.PlacesBarSource
import com.crawl.app.data.PresenceAction
import com.crawl.app.data.PresenceRepository
import com.crawl.app.data.PresenceTracker
import com.crawl.app.data.barUserIsAt
import com.crawl.app.data.LiveCrowdReport
import com.crawl.app.data.canReportCrowdAt
import com.crawl.app.data.combinedCrowdLevel
import com.crawl.app.data.crowdLevelFromReports
import com.crawl.app.data.recentReportCount
import com.crawl.app.data.headcountsByBar
import com.crawl.app.data.UserRepository
import com.crawl.app.data.METERS_PER_MILE
import com.crawl.app.data.distanceMeters
import com.google.android.gms.maps.model.LatLng
import com.cs407.crawl.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale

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
        if (isUsingLiveData) PlacesBarSource(application, BuildConfig.MAPS_API_KEY) { LiveDealsRepository().loadStoredBars() }
        else MockBarSource()

    private val userRepository = UserRepository()
    private val crowdRepository = CrowdRepository()
    private val authRepository = AuthRepository()
    private val crawlRepository = CrawlRepository()
    private val presenceRepository = PresenceRepository()
    private val presenceTracker = PresenceTracker()

    private var favoritesJob: Job? = null
    private var crawlsJob: Job? = null

    // Base bar data from Places or MockData. With live data we start empty (not the Madison sample
    // bars), so nobody outside Madison sees Madison bars while their own bars load.
    private val startingBars = if (isUsingLiveData) emptyList() else MockData.bars
    private val _baseBars = MutableStateFlow(startingBars)

    // "Report Crowd" taps from the last hour, from Firestore.
    private val _recentReports = MutableStateFlow<List<LiveCrowdReport>>(emptyList())

    // Automatic check-ins from Firestore: (barId, lastSeenMillis), one per user. See BarPresence.kt.
    private val _checkIns = MutableStateFlow<List<Pair<String, Long>>>(emptyList())

    // Ticks once a minute so check-ins that went stale stop being counted
    // even when nothing new arrives from Firestore.
    private val minuteTicker = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(60_000)
        }
    }

    /** Everything live we know about each bar's crowd, refreshed every minute so old data ages out. */
    private data class LiveCrowd(
        val headcounts: Map<String, Int>,
        val reportsByBar: Map<String, List<LiveCrowdReport>>,
        val now: Long,
    )

    private val liveCrowd: StateFlow<LiveCrowd> =
        combine(_checkIns, _recentReports, minuteTicker) { checkIns, reports, now ->
            LiveCrowd(headcountsByBar(checkIns, now), reports.groupBy { it.barId }, now)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, LiveCrowd(emptyMap(), emptyMap(), 0L))

    // Combined public bars StateFlow so Places loads never overwrite crowd data.
    // Crowd level comes ONLY from real users: check-ins and recent "Report Crowd"
    // taps (never mock data). With neither, the pin uses the no-data color and the badge is hidden.
    val bars: StateFlow<List<Bar>> = combine(_baseBars, liveCrowd) { baseBars, live ->
        baseBars.map { bar ->
            val people = live.headcounts[bar.id] ?: 0
            val reports = live.reportsByBar[bar.id].orEmpty()
            val level = combinedCrowdLevel(people, crowdLevelFromReports(reports, live.now))
            bar.copy(
                peopleHere = people,
                recentReports = recentReportCount(reports, live.now),
                hasCrowdData = level != null,
                crowdLevel = level ?: CrowdLevel.LOW,
                waitMinutes = level?.let(::estimatedWaitMinutes) ?: 0,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, startingBars)

    // Whether the user agreed to share automatic check-ins. null = we haven't asked yet.
    private val checkInPrefs = application.getSharedPreferences("crawl_settings", android.content.Context.MODE_PRIVATE)
    private val _shareCheckIns = MutableStateFlow(
        if (checkInPrefs.contains(KEY_SHARE_CHECK_INS)) checkInPrefs.getBoolean(KEY_SHARE_CHECK_INS, false) else null
    )
    val shareCheckIns: StateFlow<Boolean?> = _shareCheckIns.asStateFlow()

    private val _favoriteBarIds = MutableStateFlow<Set<String>>(emptySet())
    val favoriteBarIds: StateFlow<Set<String>> = _favoriteBarIds.asStateFlow()

    // Bars the user tapped "Add to Crawl" on, in the order they were added.
    private val _crawlBarIds = MutableStateFlow<List<String>>(emptyList())
    val crawlBarIds: StateFlow<List<String>> = _crawlBarIds.asStateFlow()

    // Crawls the user saved from the Crawl Planner (starts empty; no sample data).
    private val _savedCrawls = MutableStateFlow<List<Crawl>>(emptyList())
    val savedCrawls: StateFlow<List<Crawl>> = _savedCrawls.asStateFlow()

    // Whether the crawl is just planned, on its way to the first bar, or running.
    // Adding bars never starts a crawl; only "Start crawl" (Map or Planner) does.
    private val _crawlStatus = MutableStateFlow<CrawlProgress>(CrawlProgress.Planning)
    val crawlStatus: StateFlow<CrawlProgress> = _crawlStatus.asStateFlow()

    // Crawls the user finished, newest first (shown under "Crawl History" on Profile).
    private val _crawlHistory = MutableStateFlow<List<CompletedCrawl>>(emptyList())
    val crawlHistory: StateFlow<List<CompletedCrawl>> = _crawlHistory.asStateFlow()

    private val prefs = application.getSharedPreferences("crawl_prefs", Context.MODE_PRIVATE)

    private var loadJob: Job? = null

    init {
        val currentUid = authRepository.currentUser?.uid.orEmpty()
        _savedCrawls.value = loadLocalCrawls(currentUid)
        refreshBars()
        observeAuthAndFavorites()
        observeCheckIns()
        observeCrowdReports()
    }

    private fun persistLocalCrawls(uid: String, crawls: List<Crawl>) {
        val key = "local_saved_crawls_${uid.ifBlank { "guest" }}"
        try {
            val encoded = crawls.joinToString(";;;") { crawl ->
                "${crawl.id}|||${crawl.name}|||${crawl.date}|||${crawl.stops.joinToString(",") { it.barId }}"
            }
            prefs.edit().putString(key, encoded).apply()
        } catch (e: Exception) {
            Log.w(TAG, "Failed to persist local crawls for $key", e)
        }
    }

    private fun loadLocalCrawls(uid: String): List<Crawl> {
        val key = "local_saved_crawls_${uid.ifBlank { "guest" }}"
        val raw = prefs.getString(key, null) ?: return emptyList()
        if (raw.isBlank()) return emptyList()
        return try {
            raw.split(";;;").mapNotNull { entry ->
                val parts = entry.split("|||")
                if (parts.size >= 4) {
                    val id = parts[0]
                    val name = parts[1]
                    val date = parts[2]
                    val barIds = parts[3].split(",").filter { it.isNotBlank() }
                    Crawl(
                        id = id,
                        name = name,
                        date = date,
                        stops = barIds.mapIndexed { i, bId -> CrawlStop(barId = bId, order = i + 1) }
                    )
                } else null
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    // Where the bars on screen were searched around. When the user turns out to be far from it
    // (the phone's first location was stale, or they moved), the bars are searched again around them.
    private var barsCenter: LatLng? = null

    /** Loads the bar list. Runs at startup, after the user allows location, and when they're far from the bars. */
    fun refreshBars(near: LatLng? = null) {
        if (near != null) barsCenter = near
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            try {
                val loaded = source.loadBars(near)
                if (near == null) barsCenter = (source as? PlacesBarSource)?.loadedAround
                if (loaded.isNotEmpty()) _baseBars.value = loaded
                else if (_baseBars.value.isEmpty()) _baseBars.value = MockData.bars // nothing found anywhere
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Usually a bad/missing API key or no internet. Fall back to the mock bars.
                Log.w(TAG, "Couldn't load bars, using mock data instead", e)
                if (_baseBars.value.isEmpty()) _baseBars.value = MockData.bars
            }
        }
    }

    private fun observeAuthAndFavorites() {
        viewModelScope.launch {
            authRepository.authState.collect { user ->
                favoritesJob?.cancel()
                crawlsJob?.cancel()

                // Immediately clear previous user's memory state on account switch
                _savedCrawls.value = emptyList()
                _favoriteBarIds.value = emptySet()

                val uid = user?.uid.orEmpty()
                Log.d(TAG, "observeAuthAndFavorites authState emitted uid=$uid")

                if (uid.isNotBlank()) {
                    _savedCrawls.value = loadLocalCrawls(uid)

                    favoritesJob = viewModelScope.launch {
                        userRepository.observeFavorites(uid).collect { favorites ->
                            Log.d(TAG, "observeAuthAndFavorites updated _favoriteBarIds for uid=$uid: $favorites")
                            _favoriteBarIds.value = favorites
                        }
                    }
                    crawlsJob = viewModelScope.launch {
                        crawlRepository.observeUserCrawls(uid).collect { firestoreCrawls ->
                            _savedCrawls.value = firestoreCrawls
                            persistLocalCrawls(uid, firestoreCrawls)
                        }
                    }
                } else {
                    Log.d(TAG, "observeAuthAndFavorites uid is null or blank; loading guest local crawls")
                    _savedCrawls.value = loadLocalCrawls("guest")
                    _favoriteBarIds.value = emptySet()
                }
            }
        }
    }

    private fun observeCrowdReports() {
        viewModelScope.launch {
            crowdRepository.observeRecentReports().collect { _recentReports.value = it }
        }
    }

    private fun observeCheckIns() {
        viewModelScope.launch {
            presenceRepository.observeCheckIns().collect { _checkIns.value = it }
        }
    }

    /** The user answered the check-in prompt or flipped the switch in Profile settings. */
    fun setShareCheckIns(share: Boolean) {
        checkInPrefs.edit().putBoolean(KEY_SHARE_CHECK_INS, share).apply()
        _shareCheckIns.value = share
        if (!share) {
            authRepository.currentUser?.uid?.let(presenceRepository::checkOut)
            presenceTracker.reset()
        }
    }

    /**
     * Called with each new GPS fix while the app is open and sharing is on.
     * Checks the user in at a bar after they've been inside its circle a few
     * minutes, and out again when they leave. Signed-out users aren't counted.
     */
    fun onUserLocation(lat: Double, lng: Double) {
        reloadIfFarFromBars(lat, lng)
        if (_shareCheckIns.value != true) return
        val uid = authRepository.currentUser?.uid ?: return
        val barId = barUserIsAt(lat, lng, _baseBars.value, presenceTracker.checkedInBarId)
        when (val action = presenceTracker.onLocation(barId, System.currentTimeMillis())) {
            is PresenceAction.CheckIn -> presenceRepository.checkIn(uid, action.barId)
            PresenceAction.CheckOut -> presenceRepository.checkOut(uid)
            PresenceAction.Nothing -> Unit
        }
    }

    /** The bars shown were searched somewhere else (e.g. Madison while the user is in Champaign): search here. */
    private fun reloadIfFarFromBars(lat: Double, lng: Double) {
        if (!isUsingLiveData) return
        val center = barsCenter ?: return // the first search hasn't worked out where it is yet
        if (distanceMeters(center.latitude, center.longitude, lat, lng) < RELOAD_DISTANCE_METERS) return
        // Clear the far-away bars so Browse says "Finding bars near you…" (not mid-crawl, so stops don't vanish)
        if (_crawlBarIds.value.isEmpty()) _baseBars.value = emptyList()
        refreshBars(LatLng(lat, lng))
    }

    fun getBar(barId: String): Bar? = bars.value.find { it.id == barId }

    fun toggleFavorite(barId: String) {
        val isCurrentlyFavorite = barId in _favoriteBarIds.value
        val uid = authRepository.currentUser?.uid
        Log.d(TAG, "BarsViewModel.toggleFavorite barId=$barId, isCurrentlyFavorite=$isCurrentlyFavorite, currentUser uid=$uid")
        _favoriteBarIds.update { favorites ->
            if (isCurrentlyFavorite) favorites - barId else favorites + barId
        }
        if (!uid.isNullOrBlank()) {
            userRepository.toggleFavorite(
                uid = uid,
                barId = barId,
                isCurrentlyFavorite = isCurrentlyFavorite,
                onFailure = { e ->
                    Log.w(TAG, "Reverting local favorite state for barId=$barId due to write failure: ${e.message}")
                    _favoriteBarIds.update { favorites ->
                        if (isCurrentlyFavorite) favorites + barId else favorites - barId
                    }
                }
            )
        } else {
            Log.w(TAG, "BarsViewModel.toggleFavorite skipped persistence because currentUser uid is null or blank")
        }
    }

    /**
     * Called from the Report Crowd dialog on Bar Details. Saved to Firestore
     * ("crowd_reports"); it counts toward the bar's crowd level for an hour
     * (see crowdLevelFromReports). The screen updates as soon as Firestore echoes it back.
     */
    fun reportCrowd(barId: String, level: CrowdLevel, lat: Double, lng: Double) {
        // The button is already disabled when you're too far, this is a safety net.
        val bar = getBar(barId) ?: return
        if (!canReportCrowdAt(lat, lng, bar)) {
            Log.w(TAG, "Ignored crowd report for $barId: user isn't at the bar")
            return
        }
        val waitMinutes = estimatedWaitMinutes(level)
        val uid = authRepository.currentUser?.uid.orEmpty()
        crowdRepository.submitReport(barId, level, waitMinutes, uid)
    }

    fun addToCrawl(barId: String) {
        _crawlBarIds.update { stops -> if (barId in stops) stops else stops + barId }
    }

    fun removeFromCrawl(barId: String) {
        val removedIndex = _crawlBarIds.value.indexOf(barId)
        _crawlBarIds.update { stops -> stops - barId }
        if (removedIndex < 0) return

        // Keep a running crawl pointing at the right stop.
        val remaining = _crawlBarIds.value.size
        _crawlStatus.update { status ->
            when {
                remaining == 0 -> CrawlProgress.Planning
                status is CrawlProgress.Active && removedIndex < status.currentStop ->
                    CrawlProgress.Active(status.currentStop - 1)
                status is CrawlProgress.Active && status.currentStop >= remaining ->
                    CrawlProgress.Active(remaining - 1)
                else -> status
            }
        }
    }

    // --- Starting and running a crawl ---

    /** "Start crawl" was tapped. The Map checks GPS: at bar 1 -> starts, otherwise shows directions. */
    fun requestStartCrawl() {
        if (_crawlBarIds.value.isNotEmpty()) _crawlStatus.value = CrawlProgress.HeadingToFirstStop
    }

    /** The user is at the first bar, so the crawl begins. */
    fun startCrawl() {
        if (_crawlBarIds.value.isNotEmpty()) _crawlStatus.value = CrawlProgress.Active(0)
    }

    /** Move on to the next bar. After the last bar, the crawl is finished. */
    fun nextStop() {
        val status = _crawlStatus.value as? CrawlProgress.Active ?: return
        val next = status.currentStop + 1
        if (next < _crawlBarIds.value.size) {
            _crawlStatus.value = CrawlProgress.Active(next)
        } else {
            finishCrawl()
        }
    }

    /**
     * The crawl is done: save it to Crawl History and clear the current crawl,
     * so the user can plan a new one.
     */
    fun finishCrawl() {
        val stops = _crawlBarIds.value.mapNotNull { id -> getBar(id) }
        if (stops.isNotEmpty()) {
            val finished = CompletedCrawl(
                id = "crawl-${System.currentTimeMillis()}",
                finishedOn = LocalDate.now().format(DateTimeFormatter.ofPattern("EEE, MMM d")),
                barIds = stops.map { it.id },
                barNames = stops.map { it.name },
            )
            _crawlHistory.update { history -> listOf(finished) + history }
            _crawlStatus.value = CrawlProgress.Completed(finished)
        } else {
            _crawlStatus.value = CrawlProgress.Planning
        }
        _crawlBarIds.value = emptyList()
    }

    /** The user closed the "Crawl complete" card (e.g. tapped "Back to Home"). */
    fun dismissCompletedCrawl() {
        if (_crawlStatus.value is CrawlProgress.Completed) _crawlStatus.value = CrawlProgress.Planning
    }

    fun getCompletedCrawl(crawlId: String): CompletedCrawl? = _crawlHistory.value.find { it.id == crawlId }

    /** Stop the crawl early (the planned list of bars is kept; nothing goes to history). */
    fun endCrawl() {
        _crawlStatus.value = CrawlProgress.Planning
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

        // edit existing crawl or create new one
        val uid = authRepository.currentUser?.uid.orEmpty()

        val crawlToReturn = if (existingInUserList != null) {
            // editing a crawl already saved previously
            val updatedCrawl = existingInUserList.copy(
                name = name.ifBlank { existingInUserList.name },
                stops = stops,
            )
            _savedCrawls.update { list ->
                list.map { if (it.id == existingCrawlId) updatedCrawl else it }
            }
            updatedCrawl
            // editing one of the sample template crawls, converts to user-saved crawl
        } else if (existingInMockList != null) {
            val updatedCrawl = existingInMockList.copy(
                name = name.ifBlank { existingInMockList.name },
                stops = stops,
            )
            _savedCrawls.update { list -> listOf(updatedCrawl) + list.filter { it.id != existingCrawlId } }
            updatedCrawl
            // creating a brand-new crawl
        } else {
            val crawlId = "crawl_${System.currentTimeMillis()}"
            val newCrawl = Crawl(
                id = crawlId,
                name = name.ifBlank { "My Bar Crawl" },
                createdByUserId = uid.ifBlank { MockData.currentUser.id },
                date = dateStr,
                stops = stops,
                status = CrawlStatus.PLANNED,
            )
            _savedCrawls.update { list -> listOf(newCrawl) + list }
            newCrawl
        }

        persistLocalCrawls(uid, _savedCrawls.value)

        // save to crawl data repository
        if (uid.isNotBlank()) {
            viewModelScope.launch {
                crawlRepository.saveCrawl(uid, crawlToReturn)
                    .onFailure { Log.e(TAG, "Firestore saveCrawl failed", it)}
            }
        }

        return crawlToReturn
    }

    fun loadCrawl(crawlId: String) {
        val crawl = _savedCrawls.value.find { it.id == crawlId }
            ?: MockData.savedCrawls().find { it.id == crawlId }
            ?: MockData.getCrawl(crawlId)
        if (crawl != null) {
            _crawlBarIds.value = crawl.stops.map { it.barId }
        }
    }

    fun deleteCrawl(crawlId: String) {
        val uid = authRepository.currentUser?.uid.orEmpty()
        _savedCrawls.update { list -> list.filter { it.id != crawlId } }
        persistLocalCrawls(uid, _savedCrawls.value)

        if (uid.isNotBlank()) {
            viewModelScope.launch {
                crawlRepository.deleteCrawl(uid, crawlId)
                    .onFailure { Log.e(TAG, "Firestore deleteCrawl failed", it) }
            }
        }
    }

    /**
     * Replaces the crawl with these bars, in order (from "Build my crawl").
     * Anything that was running is reset to planning.
     */
    fun replaceCrawl(barIds: List<String>) {
        _crawlBarIds.value = barIds.distinct()
        _crawlStatus.value = CrawlProgress.Planning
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
        private const val KEY_SHARE_CHECK_INS = "share_check_ins"

        // Search for bars again once the user is this far from where the bars on screen were found.
        private const val RELOAD_DISTANCE_METERS = 2 * METERS_PER_MILE

        /** Rough line wait to show after a crowd report. */
        fun estimatedWaitMinutes(level: CrowdLevel): Int = when (level) {
            CrowdLevel.LOW -> 0
            CrowdLevel.MEDIUM -> 10
            CrowdLevel.HIGH -> 25
        }
    }
}

/** Where the user's crawl is at. */
sealed interface CrawlProgress {
    /** Bars are being added/arranged; nothing has started. */
    data object Planning : CrawlProgress

    /** "Start crawl" was tapped but the user isn't at the first bar yet. */
    data object HeadingToFirstStop : CrawlProgress

    /** The crawl is running; [currentStop] is the index of the bar the user is at. */
    data class Active(val currentStop: Int) : CrawlProgress

    /** The crawl was just finished and saved to history; the Map shows a "Crawl complete" card. */
    data class Completed(val crawl: CompletedCrawl) : CrawlProgress
}

/**
 * A crawl the user finished. Bar names are saved too, so history still reads
 * correctly even if the live bar list changes later.
 */
data class CompletedCrawl(
    val id: String,
    val finishedOn: String,       // e.g. "Mon, Nov 16"
    val barIds: List<String>,
    val barNames: List<String>,
)
