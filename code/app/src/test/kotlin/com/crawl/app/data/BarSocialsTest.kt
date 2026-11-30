package com.crawl.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BarSocialsTest {
    private fun bar(id: String, name: String, address: String = "") =
        Bar(id, name, address, 0.0, 0.0, "", emptyList(), 0.0, 0, 1, CrowdLevel.LOW, 0, emptyList(), "")

    private val kkLinks = mapOf("facebook" to "https://facebook.com/kk", "instagram" to "https://instagram.com/kk")

    @Test
    fun socialsMatchByIdOrName() {
        val all = listOf(BarSocials("kollegeklub", "The Kollege Klub", kkLinks), BarSocials("ChIJrr", "Red Rock", emptyMap()))
        assertEquals(kkLinks, socialsForBar(bar("ChIJkk", "Kollege Klub"), all))
        assertTrue(socialsForBar(bar("ChIJrr", "Red Rock Saloon"), all).isEmpty())
    }

    @Test
    fun buttonsAreInstagramFirst() {
        assertEquals(listOf("Instagram", "Facebook"), socialButtons(kkLinks).map { it.first })
    }

    @Test
    fun searchLinkUsesTheBarsCity() {
        assertEquals(
            "https://www.google.com/search?q=Kollege+Klub+Madison+instagram",
            socialsSearchUrl(bar("x", "Kollege Klub", "529 N Lake St, Madison, WI 53703, USA")),
        )
    }
}
