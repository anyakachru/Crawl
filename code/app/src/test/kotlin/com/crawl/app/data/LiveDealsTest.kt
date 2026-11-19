package com.crawl.app.data

import java.time.DayOfWeek
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveDealsTest {
    private fun live(barId: String, title: String, days: List<String>, price: Double? = null,
                     start: String? = null, end: String? = null, updated: String = "2026-11-16", name: String = "Jay's") =
        LiveDeal("$barId-$title-$days", barId, name, title, "", days, start, end, price, "u", updated)

    private val jays = Bar("ChIJjays", "Jay's", "", 0.0, 0.0, "", emptyList(), 0.0, 0, 1, CrowdLevel.LOW, 0, emptyList(), "")

    @Test
    fun sameDealOnDifferentDaysIsMergedButDifferentPricesStaySeparate() {
        val deals = dealsForBar(jays, listOf(
            live("ChIJjays", "$4 Nutrl", listOf("Thursday"), 4.0),
            live("ChIJjays", "$4 Nutrl", listOf("Friday"), 4.0),
            live("ChIJjays", "$4 Nutrl", listOf("Thursday", "Friday"), 4.0),
            live("ChIJjays", "$3 Nutrl", listOf("Tuesday"), 3.0),
        ), DayOfWeek.MONDAY)
        assertEquals(listOf("$3 Nutrl" to "Tuesday", "$4 Nutrl" to "Thu, Fri"), deals.map { it.title to it.dayOfWeek })
    }

    @Test
    fun allSevenDaysAndPriceInTitleMergeIntoOneDailyDeal() {
        val deals = dealsForBar(jays, listOf(
            live("ChIJjays", "Brat Lunch Special", listOf("Daily")),
            live("ChIJjays", "$10 Brat Lunch Special", listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"), 10.0),
            live("ChIJjays", "$10 Brat Lunch Special", listOf("Monday", "Wednesday"), 10.0),
        ), DayOfWeek.MONDAY)
        assertEquals(1, deals.size)
        assertEquals("$10 Brat Lunch Special", deals[0].title)
        assertEquals("Daily", deals[0].dayOfWeek)
    }

    @Test
    fun differentTimesStaySeparate() {
        val deals = dealsForBar(jays, listOf(
            live("ChIJjays", "Happy Hour", listOf("Monday"), start = "15:00", end = "18:00"),
            live("ChIJjays", "Happy Hour", listOf("Friday"), start = "14:00", end = "17:00"),
        ), DayOfWeek.MONDAY)
        assertEquals(2, deals.size)
    }

    @Test
    fun oldRunUnderAnotherIdIsIgnored() {
        val deals = dealsForBar(jays, listOf(
            live("jays", "$2 Rails", listOf("Tuesday"), 2.0, updated = "2026-11-10"),
            live("jays", "Old Special", listOf("Monday"), updated = "2026-11-10"),
            live("ChIJjays", "$2 Rails", listOf("Tuesday"), 2.0, updated = "2026-11-16"),
        ), DayOfWeek.MONDAY)
        assertEquals(listOf("$2 Rails"), deals.map { it.title })
    }

    @Test
    fun todaysDealsComeFirst() {
        val deals = dealsForBar(jays, listOf(
            live("ChIJjays", "A Monday Deal", listOf("Monday")),
            live("ChIJjays", "Thursday Deal", listOf("Thursday")),
            live("ChIJjays", "Daily Deal", listOf("Daily")),
        ), DayOfWeek.THURSDAY)
        assertEquals(listOf("Daily Deal", "Thursday Deal", "A Monday Deal"), deals.map { it.title })
    }

    private fun deal(title: String, day: String) = Deal(title, "ChIJjays", title, "", day, "Times not listed")

    @Test
    fun todayAndTheRestOfTheWeekAreSplitByDay() {
        val deals = listOf(
            deal("Daily Happy Hour", "Daily"),
            deal("Taco Tuesday", "Tuesday"),
            deal("Thirsty Thursday", "Thursday"),
            deal("Weekend Brunch", "Weekends"),
            deal("Tue/Thu Pitchers", "Tue, Thu"),
        )
        assertEquals(listOf("Daily Happy Hour", "Taco Tuesday", "Tue/Thu Pitchers"),
            dealsOn(deals, DayOfWeek.TUESDAY).map { it.title })
        val rest = upcomingDealsByDay(deals, DayOfWeek.TUESDAY)
        assertEquals(listOf("Every day", "Thursday", "Saturday", "Sunday"), rest.map { it.first })
        assertEquals(listOf("Thirsty Thursday", "Tue/Thu Pitchers"), rest[1].second.map { it.title })
        assertEquals(listOf("Weekend Brunch"), rest[2].second.map { it.title })
    }

    @Test
    fun weekWrapsAroundFromSunday() {
        val rest = upcomingDealsByDay(listOf(deal("Taco Tuesday", "Tuesday"), deal("Sunday Funday", "Sunday")), DayOfWeek.SUNDAY)
        assertEquals(listOf("Tuesday"), rest.map { it.first })   // next Sunday is a week away: not listed
    }


    @Test
    fun nextDealsDayIsTomorrowOrLaterInTheWeek() {
        val deals = listOf(deal("Taco Tuesday", "Tuesday"), deal("Friday Pitchers", "Friday"))
        assertEquals("Tomorrow" to listOf("Taco Tuesday"), nextDealsDay(deals, DayOfWeek.MONDAY)?.let { it.first to it.second.map { d -> d.title } })
        assertEquals("Friday", nextDealsDay(deals, DayOfWeek.WEDNESDAY)?.first)
        assertEquals("Tuesday", nextDealsDay(deals, DayOfWeek.SATURDAY)?.first)   // wraps into next week
        assertEquals(null, nextDealsDay(emptyList(), DayOfWeek.MONDAY))
    }

    @Test
    fun dailyDealsCountAsTomorrowWhenClosedToday() {
        assertEquals("Tomorrow", nextDealsDay(listOf(deal("$4 Tallboys", "Daily")), DayOfWeek.TUESDAY)?.first)
    }

    @Test
    fun dealIsOnReadsDayText() {
        assertTrue(dealIsOn("Daily", DayOfWeek.SUNDAY))
        assertTrue(dealIsOn("Weekdays", DayOfWeek.FRIDAY) && !dealIsOn("Weekdays", DayOfWeek.SATURDAY))
        assertTrue(dealIsOn("Tue, Thu", DayOfWeek.THURSDAY) && !dealIsOn("Tue, Thu", DayOfWeek.MONDAY))
        assertTrue(dealIsOn("Friday", DayOfWeek.FRIDAY))
    }
}
