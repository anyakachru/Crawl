package com.crawl.app.data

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
interface BarSource {

    /** Loads every bar the app should show. */
    suspend fun loadBars(): List<Bar>

    /** Photo URLs for one bar's details page. Empty -> the UI shows placeholders. */
    suspend fun loadPhotoUrls(barId: String): List<String>
}

class MockBarSource : BarSource {

    override suspend fun loadBars(): List<Bar> = MockData.bars

    override suspend fun loadPhotoUrls(barId: String): List<String> =
        MockData.getBar(barId)?.imageUrls.orEmpty()
}
