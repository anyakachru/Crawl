package com.crawl.app.data

import com.google.android.gms.maps.model.LatLng

/*
 * BarSource.kt
 *
 * Where the list of bars comes from. There are two versions:
 *
 *   MockBarSource   -> the bars in MockData.kt (used when there's no API key)
 *   PlacesBarSource -> live Madison bars from Google Places (see PlacesBarSource.kt)
 *
 * BarsViewModel picks one when the app starts, so screens never need to know
 * which one is being used.
 */
/* Generated with the assistance of Claude Code */ // used to help debug parts of this file
// AI usage: I had AI help me build out some of these features (limiting how
// many photos load) and help me debug what was already here.
interface BarSource {

    /** Loads every bar the app should show, around [near] if given (otherwise wherever the user is). */
    suspend fun loadBars(near: LatLng? = null): List<Bar>

    /** Up to [max] photo URLs for one bar. Empty -> the UI shows placeholders. */
    suspend fun loadPhotoUrls(barId: String, max: Int = 5): List<String>
}

class MockBarSource : BarSource {

    override suspend fun loadBars(near: LatLng?): List<Bar> = MockData.bars

    override suspend fun loadPhotoUrls(barId: String, max: Int): List<String> =
        MockData.getBar(barId)?.imageUrls.orEmpty().take(max)
}
