package com.crawl.app.data

import android.content.Context
import com.google.android.gms.maps.model.LatLng
import com.google.android.libraries.places.api.Places
import com.google.android.libraries.places.api.model.PhotoMetadata
import com.google.android.libraries.places.api.model.Place
import com.google.android.libraries.places.api.model.RectangularBounds
import com.google.android.libraries.places.api.net.FetchResolvedPhotoUriRequest
import com.google.android.libraries.places.api.net.PlacesClient
import com.google.android.libraries.places.api.net.SearchByTextRequest
import kotlinx.coroutines.tasks.await
import java.time.LocalDate

// AI usage: I had AI help me build out some of these features (loading a single
// preview photo) and help me debug what was already here.
/*
 * PlacesBarSource.kt  (AC-16, AC-18)
 *
 * Loads real Madison bars from the Google Places API (New).
 *
 * Google gives us the name, address, location, rating, price, hours, and
 * photos. It does NOT know about crowd levels, deals, or popular drinks, so
 * for any bar that also exists in MockData we copy those over and reuse the
 * mock id. That way the bar's deals, reviews, and favorites still line up.
 */
class PlacesBarSource(context: Context, apiKey: String) : BarSource {

    private val client: PlacesClient

    // Photo info from the last search, keyed by our bar id. We only turn
    // these into real image URLs when someone opens a bar's details page,
    // so we don't pay for photos nobody looks at.
    private val photosByBarId = mutableMapOf<String, List<PhotoMetadata>>()

    init {
        if (!Places.isInitialized()) {
            Places.initializeWithNewPlacesApiEnabled(context.applicationContext, apiKey)
        }
        client = Places.createClient(context.applicationContext)
    }

    override suspend fun loadBars(): List<Bar> {
        val request = SearchByTextRequest.builder("bars", PLACE_FIELDS)
            .setIncludedType("bar")
            .setLocationRestriction(DOWNTOWN_MADISON)
            .setMaxResultCount(20) // 20 is the most Places returns per search
            .build()

        val places = client.searchByText(request).await().places

        photosByBarId.clear()
        return places.mapNotNull { place ->
            val bar = place.toBar() ?: return@mapNotNull null
            photosByBarId[bar.id] = place.photoMetadatas.orEmpty()
            bar
        }
    }

    override suspend fun loadPhotoUrls(barId: String, max: Int): List<String> {
        val photos = photosByBarId[barId].orEmpty().take(minOf(max, MAX_PHOTOS))
        return photos.mapNotNull { photo ->
            val request = FetchResolvedPhotoUriRequest.builder(photo)
                .setMaxWidth(1000)
                .build()
            client.fetchResolvedPhotoUri(request).await().uri?.toString()
        }
    }

    /** Turns a Google Place into our Bar model. Returns null if it has no location. */
    private fun Place.toBar(): Bar? {
        val location = location ?: return null
        val placeName = displayName ?: return null
        val mock = findMatchingMockBar(placeName)

        return Bar(
            id = mock?.id ?: id ?: return null,
            name = placeName,
            address = formattedAddress ?: mock?.address.orEmpty(),
            latitude = location.latitude,
            longitude = location.longitude,
            hours = todaysHours(this) ?: mock?.hours ?: "Hours unavailable",
            categories = mock?.categories.orEmpty(),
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
        )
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
        )

        // Box around campus, State Street, and the Capitol. Places only
        // returns bars inside this area.
        private val DOWNTOWN_MADISON = RectangularBounds.newInstance(
            LatLng(43.0660, -89.4150), // southwest corner
            LatLng(43.0820, -89.3780), // northeast corner
        )
    }
}
