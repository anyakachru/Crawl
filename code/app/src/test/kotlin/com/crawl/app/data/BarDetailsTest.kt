package com.crawl.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class BarDetailsTest {
    private fun bar(id: String, name: String, categories: List<BarCategory> = emptyList(), description: String = "") =
        Bar(id, name, "", 0.0, 0.0, "", categories, 0.0, 0, 1, CrowdLevel.LOW, 0, emptyList(), description)

    private fun stored(id: String, name: String, description: String, vararg keys: String) =
        StoredBar(id, name, "", 43.07, -89.39, "2026-12-01", description, barCategoriesFrom(keys.toList()))

    @Test
    fun pipelineNamesBecomeCategories() {
        assertEquals(listOf(BarCategory.SPORTS, BarCategory.LIVE_MUSIC), barCategoriesFrom(listOf("sports", "live_music", "nope")))
    }

    @Test
    fun barGetsThePipelinesDescriptionAndCategories() {
        val all = listOf(stored("ChIJuu", "The Double U", "Campus bar with a rooftop and a dance floor.", "rooftop", "dance"))
        val result = withStoredDetails(bar("doubleu", "The Double U", listOf(BarCategory.DIVE), "Old text"), all)
        assertEquals("Campus bar with a rooftop and a dance floor.", result.description)
        assertEquals(listOf(BarCategory.ROOFTOP, BarCategory.DANCE), result.categories)   // replaces the old guess
    }

    @Test
    fun barThePipelineDoesNotKnowKeepsWhatItHad() {
        val kept = withStoredDetails(bar("x", "Some Tap", listOf(BarCategory.SPORTS), "From Google"), emptyList())
        assertEquals(listOf(BarCategory.SPORTS), kept.categories)
        assertEquals("From Google", kept.description)
    }
}
