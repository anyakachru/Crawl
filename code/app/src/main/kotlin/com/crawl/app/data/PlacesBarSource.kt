package com.crawl.app.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.tasks.CancellationTokenSource
import com.google.android.libraries.places.api.Places
import com.google.android.libraries.places.api.model.PhotoMetadata
import com.google.android.libraries.places.api.model.Place
import com.google.android.libraries.places.api.model.RectangularBounds
import com.google.android.libraries.places.api.net.FetchPlaceRequest
import com.google.android.libraries.places.api.net.FetchResolvedPhotoUriRequest
import com.google.android.libraries.places.api.net.PlacesClient
import com.google.android.libraries.places.api.net.SearchByTextRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

// AI usage: I had AI help me build out some of these features (loading a single
// preview photo) and help me debug what was already here.
/*
 * PlacesBarSource.kt  (AC-16, AC-18)
 *
 * Loads real bars from the Google Places API (New): every bar within
 * SEARCH_RADIUS_MILES of the user's location. If the user hasn't allowed
 * location (or the phone can't find it), we search around downtown Madison.
 *
 * Places returns at most 20 bars per search, so the area is searched in
 * pieces. The code at the bottom of this file decides which pieces.
 *
 * Google gives us the name, address, location, rating, price, hours, and
 * photos. It does NOT know about crowd levels, deals, or popular drinks, so
 * for any bar that also exists in MockData we copy those over and reuse the
 * mock id. That way the bar's deals, reviews, and favorites still line up.
 * (Live deals from Firestore are matched to bars by id or name: LiveDeals.kt.)
 */
class PlacesBarSource(
    context: Context,
    apiKey: String,
    // Bars the deals pipeline found (Firestore). Google returns only 20 bars per search, so in
    // crowded areas our own search misses some; these fill the gaps.
    private val storedBars: suspend () -> List<StoredBar> = { emptyList() },
) : BarSource {

    private val appContext = context.applicationContext
    private val client: PlacesClient

    // Photo info from the last search, keyed by our bar id. We only turn
    // these into real image URLs when someone opens a bar's details page,
    // so we don't pay for photos nobody looks at.
    private val photosByBarId = mutableMapOf<String, List<PhotoMetadata>>()

    // Bars added from Firestore (our search missed them): our bar id -> Google place id, so we can
    // ask Google for that one bar's photos when it's shown.
    private val storedPlaceIds = mutableMapOf<String, String>()

    init {
        if (!Places.isInitialized()) {
            Places.initializeWithNewPlacesApiEnabled(appContext, apiKey)
        }
        client = Places.createClient(appContext)
    }

    /** Where the last bar search was centered (so the app can tell when the user has moved far away). */
    var loadedAround: LatLng? = null
        private set

    /** Every bar within SEARCH_RADIUS_MILES of the user, closest first. */
    override suspend fun loadBars(near: LatLng?): List<Bar> {
        val center = near ?: userLocation() ?: DEFAULT_CENTER
        loadedAround = center

        val places = searchWholeArea(
            centerLat = center.latitude,
            centerLng = center.longitude,
            radiusMeters = SEARCH_RADIUS_METERS,
            pageSize = PAGE_SIZE,
            maxSearches = MAX_SEARCHES,
            maxDepth = MAX_DEPTH,
        ) { tile -> searchTile(tile) }

        fun metersAway(bar: Bar) =
            distanceMeters(center.latitude, center.longitude, bar.latitude, bar.longitude)

        photosByBarId.clear()
        storedPlaceIds.clear()
        val barsById = LinkedHashMap<String, Bar>() // the same bar can come back from two searches
        for (place in places) {
            val bar = place.toBar() ?: continue
            if (metersAway(bar) > SEARCH_RADIUS_METERS) continue // tiles are square, the search area is a circle
            if (barsById.putIfAbsent(bar.id, bar) == null) {
                photosByBarId[bar.id] = place.photoMetadatas.orEmpty()
            }
        }

        // What the deals pipeline wrote (Firestore): each bar's description and categories, and bars
        // this search missed (only added when ADD_MISSING_BARS is on)
        val stored = try {
            storedBars()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            emptyList() // Firestore unavailable: just show what Google returned
        }
        if (ADD_MISSING_BARS) for (missing in missingStoredBars(barsById.values.toList(), stored)) {
            val bar = missing.toBar()
            if (metersAway(bar) <= SEARCH_RADIUS_METERS && barsById.putIfAbsent(bar.id, bar) == null) {
                storedPlaceIds[bar.id] = missing.barId
            }
        }
        // Every bar gets the pipeline's description and categories (Google doesn't give these)
        barsById.replaceAll { _, bar -> withStoredDetails(bar, stored) }
        return barsById.values.sortedBy { metersAway(it) }
    }

    /** One Google search: up to 20 bars inside one rectangle. */
    private suspend fun searchTile(tile: SearchTile): List<Place> {
        val request = SearchByTextRequest.builder("bars", PLACE_FIELDS)
            .setIncludedType("bar")
            .setLocationRestriction(
                RectangularBounds.newInstance(
                    LatLng(tile.south, tile.west), // southwest corner
                    LatLng(tile.north, tile.east), // northeast corner
                ),
            )
            .setMaxResultCount(PAGE_SIZE)
            .build()
        return client.searchByText(request).await().places
    }

    /** Where the user is right now, or null if we aren't allowed to know / can't tell. */
    @SuppressLint("MissingPermission") // the permission is checked on the first line
    private suspend fun userLocation(): LatLng? {
        if (!hasLocationPermission(appContext)) return null
        return try {
            val locationClient = LocationServices.getFusedLocationProviderClient(appContext)
            val location = withTimeoutOrNull(LOCATION_TIMEOUT_MS) {
                locationClient
                    .getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, CancellationTokenSource().token)
                    .await()
            } ?: locationClient.lastLocation.await()
            location?.let { LatLng(it.latitude, it.longitude) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null // location is a nice-to-have: fall back to downtown Madison
        }
    }

    override suspend fun loadPhotoUrls(barId: String, max: Int): List<String> {
        val known = photosByBarId[barId]
            ?: storedPlaceIds[barId]?.let { placeId -> photoInfoFor(placeId).also { photosByBarId[barId] = it } }
        val photos = known.orEmpty().take(minOf(max, MAX_PHOTOS))
        return photos.mapNotNull { photo ->
            val request = FetchResolvedPhotoUriRequest.builder(photo)
                .setMaxWidth(1000)
                .build()
            client.fetchResolvedPhotoUri(request).await().uri?.toString()
        }
    }

    /** Photo info for one bar by its Google place id (one billed lookup; only for bars our search missed). */
    private suspend fun photoInfoFor(placeId: String): List<PhotoMetadata> = try {
        client.fetchPlace(FetchPlaceRequest.newInstance(placeId, listOf(Place.Field.PHOTO_METADATAS)))
            .await().place.photoMetadatas.orEmpty()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        emptyList() // no photo: the app shows its placeholder
    }

    /** Turns a Google Place into our Bar model. Returns null if it has no location. */
    private fun Place.toBar(): Bar? {
        val location = location ?: return null
        val placeName = displayName ?: return null
        // Same rule as the deals pipeline: skip places that are mainly something else
        // (restaurants, hotels, golf courses...). Google leaves primaryType empty for some places; keep those.
        val mainType = primaryType
        if (mainType != null && mainType !in BAR_PRIMARY_TYPES) return null
        val mock = findMatchingMockBar(placeName)

        return Bar(
            id = mock?.id ?: id ?: return null,
            name = placeName,
            address = formattedAddress ?: mock?.address.orEmpty(),
            latitude = location.latitude,
            longitude = location.longitude,
            hours = todaysHours(this) ?: mock?.hours ?: "Hours unavailable",
            // Our own tags if we have them, otherwise what Google's place types tell us.
            // Google's types and its own facts about the place (shows sports, has live music, has outdoor
            // seating). Where the deals pipeline has run, its categories replace these (withStoredDetails).
            categories = (categoriesFromPlaceTypes(placeTypes.orEmpty()) + categoriesFromGoogleFacts(this))
                .distinct().ifEmpty { mock?.categories.orEmpty() },
            rating = rating ?: mock?.rating ?: 0.0,
            reviewCount = userRatingCount ?: mock?.reviewCount ?: 0,
            priceLevel = priceLevel ?: mock?.priceLevel ?: 1,
            // Crowd info comes from our users, not Google. Default to Low
            // until someone reports otherwise.
            crowdLevel = mock?.crowdLevel ?: CrowdLevel.LOW,
            waitMinutes = mock?.waitMinutes ?: 0,
            popularDrinks = mock?.popularDrinks.orEmpty(),
            description = mock?.description.orEmpty(),
            isFeatured = mock?.isFeatured ?: false,
            presenceRadiusMeters = mock?.presenceRadiusMeters ?: DEFAULT_PRESENCE_RADIUS_METERS,
        )
    }

    /** A bar from Firestore that our search missed. Google's photos, rating and hours aren't stored. */
    private fun StoredBar.toBar(): Bar {
        val mock = findMatchingMockBar(name)
        return Bar(
            id = mock?.id ?: barId,
            name = name,
            address = address.ifBlank { mock?.address.orEmpty() },
            latitude = latitude,
            longitude = longitude,
            hours = "Hours unavailable",
            categories = mock?.categories ?: emptyList(),
            rating = mock?.rating ?: 0.0,
            reviewCount = mock?.reviewCount ?: 0,
            priceLevel = mock?.priceLevel ?: 1,
            crowdLevel = mock?.crowdLevel ?: CrowdLevel.LOW,
            waitMinutes = mock?.waitMinutes ?: 0,
            popularDrinks = mock?.popularDrinks.orEmpty(),
            description = mock?.description.orEmpty(),
            isFeatured = mock?.isFeatured ?: false,
            presenceRadiusMeters = mock?.presenceRadiusMeters ?: DEFAULT_PRESENCE_RADIUS_METERS,
        )
    }

    /** Sports Bar / Live Music / Patio from what Google knows about the place (yes / no / unknown). */
    private fun categoriesFromGoogleFacts(place: Place): List<BarCategory> {
        fun yes(value: Any?) = value == true || value?.toString().equals("TRUE", ignoreCase = true)
        return buildList {
            if (yes(place.goodForWatchingSports)) add(BarCategory.SPORTS)
            if (yes(place.liveMusic)) add(BarCategory.LIVE_MUSIC)
            if (yes(place.outdoorSeating)) add(BarCategory.PATIO)
        }
    }

    /** Matches "Wando's" with "Wandos", "KOLLEGE KLUB" with "Kollege Klub", etc. */
    private fun findMatchingMockBar(placeName: String): Bar? {
        val name = simplify(placeName)
        return MockData.bars.find { mockBar ->
            val mockName = simplify(mockBar.name)
            name.contains(mockName) || mockName.contains(name)
        }
    }

    private fun simplify(name: String): String =
        name.lowercase().filter { it.isLetterOrDigit() }

    /**
     * Google gives hours as 7 lines starting with Monday, e.g.
     * "Friday: 11:00 AM – 2:00 AM". We only show today's, without the day name.
     */
    private fun todaysHours(place: Place): String? {
        val week = place.openingHours?.weekdayText ?: return null
        val todayIndex = LocalDate.now().dayOfWeek.value - 1 // Monday = 0
        return week.getOrNull(todayIndex)?.substringAfter(": ")
    }

    companion object {
        private const val MAX_PHOTOS = 5

        // true = also show bars the deals pipeline found that our Google search missed (crowded areas
        // like State Street can lose some). false = only bars our own search finds.
        private const val ADD_MISSING_BARS = true

        // How far from the user to look for bars.
        private const val SEARCH_RADIUS_MILES = 5.0
        private const val SEARCH_RADIUS_METERS = SEARCH_RADIUS_MILES * METERS_PER_MILE

        // 20 is the most Places returns per search.
        private const val PAGE_SIZE = 20

        // Most Google searches allowed each time the bar list loads. EVERY SEARCH
        // IS BILLED, so this is the cost dial: raise it to find more bars in
        // crowded areas, lower it (4 is the minimum useful value) while
        // developing. The bars closest to the user are always searched first.
        private const val MAX_SEARCHES = 8

        // How many times a full tile can be cut into 4 smaller ones
        // (7 cuts of a 10-mile square = tiles about 400 feet wide).
        private const val MAX_DEPTH = 7

        // Give up waiting for a GPS fix after this long and use the last known location.
        private const val LOCATION_TIMEOUT_MS = 5_000L

        // Used when we don't know where the user is: between campus and the Capitol.
        private val DEFAULT_CENTER = LatLng(43.0740, -89.3965)

        private val PLACE_FIELDS = listOf(
            Place.Field.ID,
            Place.Field.DISPLAY_NAME,
            Place.Field.FORMATTED_ADDRESS,
            Place.Field.LOCATION,
            Place.Field.RATING,
            Place.Field.USER_RATING_COUNT,
            Place.Field.PRICE_LEVEL,
            Place.Field.OPENING_HOURS,
            Place.Field.PHOTO_METADATAS,
            // Lets the crawl builder tell sports bars, clubs, etc. apart. Same price
            // tier as the rating/hours fields above, so it doesn't add cost.
            Place.Field.TYPES,
            // Main type (to skip restaurants, hotels...) and Google's facts used for categories
            Place.Field.PRIMARY_TYPE,
            Place.Field.GOOD_FOR_WATCHING_SPORTS,
            Place.Field.LIVE_MUSIC,
            Place.Field.OUTDOOR_SEATING,
        )

        // Google main types that count as a bar (same list as the deals pipeline's BAR_TYPES)
        private val BAR_PRIMARY_TYPES = setOf(
            "bar", "bar_and_grill", "beer_garden", "brewery", "brewpub", "cocktail_bar", "gastropub",
            "hookah_bar", "irish_pub", "lounge_bar", "pub", "sports_bar", "wine_bar", "night_club", "karaoke",
            "live_music_venue",
        )
    }
}

/** True if the user has allowed the app to see their location (precise or approximate). */
fun hasLocationPermission(context: Context): Boolean =
    listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION).any {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }

// ---------------------------------------------------------------------------
// Searching a whole area
//
// Google Places returns at most 20 places per search, so one search can't
// cover every bar within a few miles. The code below cuts the area into
// rectangles ("tiles"), searches each one, and cuts any tile that came back
// full into 4 smaller tiles and searches those too.
// ---------------------------------------------------------------------------

const val METERS_PER_MILE = 1609.344

private const val EARTH_RADIUS_METERS = 6_371_000.0
private const val METERS_PER_DEGREE_LAT = 111_320.0

/** Straight-line distance in meters between two map points. */
fun distanceMeters(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
    val dLat = Math.toRadians(lat2 - lat1)
    val dLng = Math.toRadians(lng2 - lng1)
    val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLng / 2).pow(2)
    return 2 * EARTH_RADIUS_METERS * asin(sqrt(a))
}

/** One rectangle on the map that a single Places search covers. */
data class SearchTile(
    val south: Double,
    val west: Double,
    val north: Double,
    val east: Double,
    val depth: Int = 0, // how many times the starting square was cut to get this tile
) {
    /** Distance in meters from a point to this tile. 0 if the point is inside it. */
    fun distanceFrom(lat: Double, lng: Double): Double =
        distanceMeters(lat, lng, lat.coerceIn(south, north), lng.coerceIn(west, east))

    /** Cuts this tile into 4 equal quarters. */
    fun split(): List<SearchTile> {
        val midLat = (south + north) / 2
        val midLng = (west + east) / 2
        return listOf(
            SearchTile(south, west, midLat, midLng, depth + 1),
            SearchTile(south, midLng, midLat, east, depth + 1),
            SearchTile(midLat, west, north, midLng, depth + 1),
            SearchTile(midLat, midLng, north, east, depth + 1),
        )
    }

    companion object {
        /** The square that just fits a circle of [radiusMeters] around a point. */
        fun around(lat: Double, lng: Double, radiusMeters: Double): SearchTile {
            val dLat = radiusMeters / METERS_PER_DEGREE_LAT
            val dLng = radiusMeters / (METERS_PER_DEGREE_LAT * cos(Math.toRadians(lat)))
            return SearchTile(lat - dLat, lng - dLng, lat + dLat, lng + dLng)
        }
    }
}

/**
 * Searches the whole circle around a point by running [search] on tiles.
 *
 *  - Starts with 4 tiles, and always searches the tile closest to the center
 *    next, so if we hit [maxSearches] the bars nearest the user are covered.
 *  - A tile that returns [pageSize] results is "full" (there are probably
 *    more bars in it), so it is cut into 4 and those are searched too.
 *  - Tiles completely outside the circle are skipped.
 *  - If one search fails the others still count. If ALL fail, the error is
 *    thrown so the caller can fall back to mock data.
 *
 * Returns everything found. The same place can appear more than once (when it
 * was in a full tile and again in one of its quarters), so remove duplicates.
 */
suspend fun <T> searchWholeArea(
    centerLat: Double,
    centerLng: Double,
    radiusMeters: Double,
    pageSize: Int,
    maxSearches: Int,
    maxDepth: Int,
    search: suspend (SearchTile) -> List<T>,
): List<T> {
    val waiting = SearchTile.around(centerLat, centerLng, radiusMeters).split().toMutableList()
    val found = mutableListOf<T>()
    var searchesDone = 0
    var searchesThatWorked = 0
    var lastError: Exception? = null

    while (waiting.isNotEmpty() && searchesDone < maxSearches) {
        val tile = waiting.minBy { it.distanceFrom(centerLat, centerLng) }
        waiting.remove(tile)
        if (tile.distanceFrom(centerLat, centerLng) > radiusMeters) continue

        searchesDone++
        val results = try {
            search(tile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            lastError = e
            continue
        }
        searchesThatWorked++
        found += results
        if (results.size >= pageSize && tile.depth < maxDepth) waiting += tile.split()
    }

    if (searchesThatWorked == 0 && lastError != null) throw lastError
    return found
}