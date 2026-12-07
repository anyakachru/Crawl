package com.crawl.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek

class BarHoursTest {
    private val week = listOf(
        "Monday: 11:00 AM – 2:00 AM", "Tuesday: 11:00 AM – 2:00 AM", "Wednesday: 11:00 AM – 2:00 AM",
        "Thursday: 11:00 AM – 2:00 AM", "Friday: 11:00 AM – 2:30 AM", "Saturday: 9:00 AM – 2:30 AM", "Sunday: Closed",
    )

    private fun bar(hours: String) =
        Bar("vs", "Vintage Spirits & Grill", "", 0.0, 0.0, hours, emptyList(), 0.0, 0, 1, CrowdLevel.LOW, 0, emptyList(), "")

    private val stored = listOf(StoredBar("vs", "Vintage Spirits & Grill", "", 43.07, -89.39, "2026-12-06", weeklyHours = week))

    @Test
    fun todaysLineIsPicked() {
        assertEquals("11:00 AM – 2:30 AM", todaysHoursFrom(week, DayOfWeek.FRIDAY))
        assertEquals("Closed", todaysHoursFrom(week, DayOfWeek.SUNDAY))
        assertNull(todaysHoursFrom(emptyList(), DayOfWeek.FRIDAY))
    }

    @Test
    fun savedHoursFillInWhenGoogleGaveNone() {
        val filled = withStoredDetails(bar("Hours unavailable"), stored).hours
        assertEquals(todaysHoursFrom(week), filled)
    }

    @Test
    fun savedRatingFillsInWhenGoogleGaveNone() {
        val saved = listOf(StoredBar("jays", "Jay's", "", 43.07, -89.39, "2026-12-06", rating = 3.8, reviewCount = 13))
        val jays = Bar("jays", "Jay's", "", 0.0, 0.0, "", emptyList(), 0.0, 0, 1, CrowdLevel.LOW, 0, emptyList(), "")
        val filled = withStoredDetails(jays, saved)
        assertEquals(3.8, filled.rating, 0.001)
        assertEquals(13, filled.reviewCount)
        val live = withStoredDetails(jays.copy(rating = 4.0, reviewCount = 20), saved)   // Google's live numbers win
        assertEquals(20, live.reviewCount)
    }

    @Test
    fun googlesLiveHoursAreKept() {
        assertEquals("4:00 PM – 2:00 AM", withStoredDetails(bar("4:00 PM – 2:00 AM"), stored).hours)
    }
}
