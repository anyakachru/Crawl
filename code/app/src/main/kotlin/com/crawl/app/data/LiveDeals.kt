package com.crawl.app.data

/*
 * LiveDeals.kt
 *
 * Deals found by the LLM pipeline (pipeline/) and published to Firestore.
 * This file is plain Kotlin (no Firebase), so it's easy to unit test:
 *   - LiveDeal: one deal document from Firestore
 *   - dealsForBar(): picks a bar's live deals and turns them into the app's Deal model,
 *     falling back to MockData when there are none yet
 */

data class LiveDeal(
    val id: String,
    val barId: String,
    val barName: String,
    val title: String,
    val description: String,
    val days: List<String>,      // ["Friday"], ["Monday", "Tuesday"], or ["Daily"]
    val startTime: String?,      // "14:00" (24h) or null
    val endTime: String?,
    val price: Double?,
    val sourceUrl: String,
    val updatedAt: String,
)

/**
 * The deals to show for [bar]. A live deal belongs to a bar if the ids match
 * (pipeline bars.csv uses the same ids as MockData) or the names match
 * (Places bars have Google ids, so we compare names the same way PlacesBarSource does).
 * No live deals for this bar -> the mock deals, so the screen is never empty in a demo.
 */
fun dealsForBar(bar: Bar, liveDeals: List<LiveDeal>): List<Deal> {
    val name = simplifyName(bar.name)
    val matches = liveDeals.filter { deal ->
        deal.barId == bar.id || namesMatch(name, simplifyName(deal.barName))
    }
    if (matches.isEmpty()) return MockData.dealsForBar(bar.id)
    return matches.map { it.toAppDeal(bar.id) }
}

fun LiveDeal.toAppDeal(appBarId: String): Deal = Deal(
    id = id,
    barId = appBarId,
    title = title,
    description = description,
    dayOfWeek = formatDays(days),
    timeWindow = formatTimeWindow(startTime, endTime),
)

/** "Wando's" -> "wandos", "KOLLEGE KLUB" -> "kollegeklub" */
fun simplifyName(name: String): String = name.lowercase().filter { it.isLetterOrDigit() }

private fun namesMatch(a: String, b: String): Boolean =
    a.length >= 4 && b.length >= 4 && (a.contains(b) || b.contains(a))

private val WEEKDAYS = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday")
private val WEEKEND = listOf("Saturday", "Sunday")

/** ["Monday".."Friday"] -> "Weekdays", ["Saturday","Sunday"] -> "Weekends", ["Tuesday"] -> "Tuesday" */
fun formatDays(days: List<String>): String = when {
    days.isEmpty() -> "Check with bar"
    "Daily" in days || days.toSet() == (WEEKDAYS + WEEKEND).toSet() -> "Daily"
    days.toSet() == WEEKDAYS.toSet() -> "Weekdays"
    days.toSet() == WEEKEND.toSet() -> "Weekends"
    days.size == 1 -> days.first()
    else -> days.joinToString(", ") { it.take(3) }
}

/** ("14:00", "17:00") -> "2 PM - 5 PM", ("16:30", null) -> "From 4:30 PM", (null, null) -> "Times not listed" */
fun formatTimeWindow(start: String?, end: String?): String {
    val s = start?.let(::formatClock)
    val e = end?.let(::formatClock)
    return when {
        s != null && e != null -> "$s - $e"
        s != null -> "From $s"
        e != null -> "Until $e"
        else -> "Times not listed"
    }
}

/** "14:00" -> "2 PM", "16:30" -> "4:30 PM", "00:00" -> "12 AM". Unreadable -> null. */
fun formatClock(hhmm: String): String? {
    val parts = hhmm.split(":")
    val hour = parts.getOrNull(0)?.toIntOrNull() ?: return null
    val minute = parts.getOrNull(1)?.toIntOrNull() ?: 0
    if (hour !in 0..23 || minute !in 0..59) return null
    val h12 = if (hour % 12 == 0) 12 else hour % 12
    val amPm = if (hour < 12) "AM" else "PM"
    return if (minute == 0) "$h12 $amPm" else "$h12:${"%02d".format(minute)} $amPm"
}