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
}

class MockBarSource : BarSource {

    override suspend fun loadBars(): List<Bar> = MockData.bars
}
