package com.crawl.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CrawlBuilderTest {

    private fun bar(id: String, lat: Double, lng: Double, vararg vibes: BarCategory, rating: Double = 4.0) = Bar(
        id = id, name = id, address = "", latitude = lat, longitude = lng, hours = "",
        categories = vibes.toList(), rating = rating, reviewCount = 0, priceLevel = 1,
        crowdLevel = CrowdLevel.LOW, waitMinutes = 0, popularDrinks = emptyList(), description = "",
    )

    // A row of bars going east along one street, ~160 m apart.
    private val street = (0 until 6).map { i -> bar("b$i", 43.0747, -89.3960 + i * 0.002) }

    @Test
    fun picksTheRequestedNumberOfBars() {
        val crawl = buildCrawl(street, CrawlRequest(3, emptySet(), 43.0747, -89.3960))!!
        assertEquals(3, crawl.bars.size)
        assertEquals(3, crawl.legMeters.size)
        assertEquals(3, crawl.bars.map { it.id }.toSet().size) // no repeats
    }

    @Test
    fun startsNearTheStartAndHeadsTowardTheEnd() {
        val crawl = buildCrawl(street, CrawlRequest(4, emptySet(), 43.0747, -89.3960, 43.0747, -89.3860))!!
        assertEquals("b0", crawl.bars.first().id)
        val longitudes = crawl.bars.map { it.longitude }
        assertEquals(longitudes.sorted(), longitudes) // walks east, never doubles back
    }

    @Test
    fun prefersBarsWithTheVibe() {
        val bars = street + bar("dance1", 43.0750, -89.3950, BarCategory.DANCE) + bar("dance2", 43.0752, -89.3940, BarCategory.DANCE)
        val crawl = buildCrawl(bars, CrawlRequest(2, setOf(BarCategory.DANCE), 43.0747, -89.3960))!!
        assertEquals(setOf("dance1", "dance2"), crawl.bars.map { it.id }.toSet())
    }

    @Test
    fun fillsInWhenNotEnoughBarsMatch() {
        val bars = street + bar("dance1", 43.0750, -89.3950, BarCategory.DANCE)
        val crawl = buildCrawl(bars, CrawlRequest(3, setOf(BarCategory.DANCE), 43.0747, -89.3960))!!
        assertEquals(3, crawl.bars.size)
        assertTrue(crawl.bars.any { it.id == "dance1" })
    }

    @Test
    fun staysWithinTheWalkingLimit() {
        // Bars are ~160 m apart, so 400 m of walking fits 2 legs = 3 bars.
        val crawl = buildCrawl(street, CrawlRequest(6, emptySet(), 43.0747, -89.3960, maxWalkMeters = 400.0))!!
        assertEquals(3, crawl.bars.size)
        assertTrue(crawl.metersBetweenBars <= 400.0)
        assertTrue(crawl.cutShortByDistance)
    }

    @Test
    fun returnsFewerBarsWhenThereArentEnough() {
        val crawl = buildCrawl(street.take(2), CrawlRequest(5, emptySet(), 43.0747, -89.3960))!!
        assertEquals(2, crawl.bars.size)
    }

    @Test
    fun noBarsMeansNoCrawl() {
        assertNull(buildCrawl(emptyList(), CrawlRequest(3, emptySet(), 43.0747, -89.3960)))
    }

    @Test
    fun mapsGooglePlaceTypesToVibes() {
        assertEquals(listOf(BarCategory.SPORTS), categoriesFromPlaceTypes(listOf("bar", "sports_bar")))
        assertEquals(listOf(BarCategory.DANCE), categoriesFromPlaceTypes(listOf("night_club")))
        assertTrue(categoriesFromPlaceTypes(listOf("bar", "restaurant")).isEmpty())
    }
}
