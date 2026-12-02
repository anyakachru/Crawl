package com.crawl.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class DealPriceTest {
    @Test
    fun priceGoesInFrontWhenTheTitleHasNone() {
        assertEquals("$3 Fireball Shots", titleWithPrice("Fireball Shots", 3.0))
        assertEquals("$2.50 Double Rail Mixers", titleWithPrice("Double Rail Mixers", 2.5))
        assertEquals("50¢ Wings", titleWithPrice("Wings", 0.5))
    }

    @Test
    fun titlesWithAPriceOrNoPriceStayTheSame() {
        assertEquals("$1 Any Tap", titleWithPrice("$1 Any Tap", 1.0))
        assertEquals("50¢ Wings", titleWithPrice("50¢ Wings", 0.5))
        assertEquals("2 for 1 on All Drinks", titleWithPrice("2 for 1 on All Drinks", null))
    }

    @Test
    fun barPageShowsThePrice() {
        val kk = Bar("kk", "Kollege Klub", "", 0.0, 0.0, "", emptyList(), 0.0, 0, 1, CrowdLevel.LOW, 0, emptyList(), "")
        val live = LiveDeal("d1", "kk", "Kollege Klub", "Fireball Shots", "", listOf("Friday"), null, null, 3.0, "u", "2026-11-30")
        assertEquals("$3 Fireball Shots", dealsForBar(kk, listOf(live)).single().title)
    }
}
