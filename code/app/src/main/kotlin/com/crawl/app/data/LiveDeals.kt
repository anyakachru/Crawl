package com.crawl.app.data

import java.time.DayOfWeek
import java.time.LocalDate

/*
 * LiveDeals.kt
 *
 * Deals found by the LLM pipeline (pipeline/) and published to Firestore.
 * This file is plain Kotlin (no Firebase), so it's easy to unit test:
 *   - LiveDeal: one deal document from Firestore
 *   - dealsForBar(): picks a bar's live deals, merges duplicates, puts today's deals first,
 *     and turns them into the app's Deal model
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
 * The deals to show for [bar], today's first. A live deal belongs to a bar if the ids match
 * or the names match (Places bars have Google ids, so we compare names the same way
 * PlacesBarSource does).
 */
fun dealsForBar(bar: Bar, liveDeals: List<LiveDeal>, today: DayOfWeek = LocalDate.now().dayOfWeek): List<Deal> {
    val name = simplifyName(bar.name)
    val matches = liveDeals.filter { deal ->
        deal.barId == bar.id || namesMatch(name, simplifyName(deal.barName))
    }
    if (matches.isEmpty()) return emptyList()

    // Older pipeline runs may have saved this bar's deals under a different id (e.g. "jays"
    // and Google's "ChIJ..."). Only keep the copy from the newest run.
    val newestRun = matches.groupBy { it.barId }.values.maxBy { deals -> deals.maxOf { it.updatedAt } }

    return mergeSameDeals(newestRun)
        .sortedWith(compareBy<LiveDeal>({ !it.isOn(today) }, { firstDayIndex(it.days) }, { it.title }))
        .map { it.toAppDeal(bar.id) }
}

fun LiveDeal.toAppDeal(appBarId: String): Deal = Deal(
    id = id,
    barId = appBarId,
    title = titleWithPrice(title, price),
    description = description,
    dayOfWeek = formatDays(days),
    timeWindow = formatTimeWindow(startTime, endTime),
)

/**
 * The same deal listed several times (found on two pages, or split by day) becomes one:
 * "$4 Nutrl" on Thursday + "$4 Nutrl" on Friday -> "$4 Nutrl" on Thu, Fri.
 * Deals only merge if their names match (ignoring a leading price) and their price and
 * times don't disagree, so "$3 Nutrl" and "$4 Nutrl" stay separate.
 */
fun mergeSameDeals(deals: List<LiveDeal>): List<LiveDeal> {
    val merged = mutableListOf<LiveDeal>()
    for (deal in deals) {
        val i = merged.indexOfFirst { it.isSameDealAs(deal) }
        if (i == -1) {
            merged += deal.copy(days = cleanDays(deal.days))
            continue
        }
        val kept = merged[i]
        merged[i] = kept.copy(
            title = if (kept.price == null && deal.price != null) deal.title else kept.title,
            description = kept.description.ifBlank { deal.description },
            days = cleanDays(kept.days + deal.days),
            startTime = kept.startTime ?: deal.startTime,
            endTime = kept.endTime ?: deal.endTime,
            price = kept.price ?: deal.price,
        )
    }
    return merged
}

private fun LiveDeal.isSameDealAs(other: LiveDeal): Boolean {
    val name = coreTitle(title)
    return name.isNotEmpty() && name == coreTitle(other.title) &&
        (price == null || other.price == null || price == other.price) &&
        (startTime == null || other.startTime == null || startTime == other.startTime) &&
        (endTime == null || other.endTime == null || endTime == other.endTime)
}

/** "$10 Brat Lunch Special" -> "bratlunchspecial", so it matches "Brat Lunch Special". */
fun coreTitle(title: String): String =
    simplifyName(title.replace(Regex("""^\s*\$\s*\d+(\.\d{1,2})?\s*"""), ""))

/** Merged, in week order; all seven days (or any "Daily") -> ["Daily"]. */
private fun cleanDays(days: List<String>): List<String> {
    if ("Daily" in days) return listOf("Daily")
    val week = ALL_DAYS.filter { it in days }
    return if (week.size == 7) listOf("Daily") else week
}

private fun LiveDeal.isOn(today: DayOfWeek): Boolean = "Daily" in days || ALL_DAYS[today.value - 1] in days

private fun firstDayIndex(days: List<String>): Int =
    if ("Daily" in days) -1 else days.minOfOrNull { ALL_DAYS.indexOf(it).takeIf { i -> i >= 0 } ?: 7 } ?: 7

/** True if a deal's day text ("Daily", "Weekdays", "Tue, Thu", "Friday") includes today. */
fun dealIsOn(dayText: String, today: DayOfWeek = LocalDate.now().dayOfWeek): Boolean {
    val name = ALL_DAYS[today.value - 1]
    return when (dayText) {
        "Daily" -> true
        "Weekdays" -> today.value <= 5
        "Weekends" -> today.value >= 6
        else -> name in dayText || name.take(3) in dayText
    }
}

/** The deals happening on [day] (today's deals on the bar page). */
fun dealsOn(deals: List<Deal>, day: DayOfWeek = LocalDate.now().dayOfWeek): List<Deal> =
    deals.filter { dealIsOn(it.dayOfWeek, day) }

/**
 * For the "rest of the week" pop-up: "Every day" first (if the bar has daily deals),
 * then each of the next 6 days that has deals of its own, e.g.
 * [("Every day", [...]), ("Thursday", [...]), ("Friday", [...])]. Days with no deals are left out.
 */
fun upcomingDealsByDay(deals: List<Deal>, today: DayOfWeek = LocalDate.now().dayOfWeek): List<Pair<String, List<Deal>>> {
    val sections = mutableListOf<Pair<String, List<Deal>>>()
    val everyDay = deals.filter { it.dayOfWeek == "Daily" }
    if (everyDay.isNotEmpty()) sections += "Every day" to everyDay
    for (daysAhead in 1L..6L) {
        val day = today.plus(daysAhead)
        val onDay = deals.filter { it.dayOfWeek != "Daily" && dealIsOn(it.dayOfWeek, day) }
        if (onDay.isNotEmpty()) sections += ALL_DAYS[day.value - 1] to onDay
    }
    return sections
}

/**
 * When a bar has no deals today: the next day this week that does, as ("Tomorrow", [...]) or
 * ("Friday", [...]). Daily deals count too. Null if there are none in the next 6 days.
 */
fun nextDealsDay(deals: List<Deal>, today: DayOfWeek = LocalDate.now().dayOfWeek): Pair<String, List<Deal>>? {
    for (daysAhead in 1L..6L) {
        val day = today.plus(daysAhead)
        val onDay = dealsOn(deals, day)
        if (onDay.isNotEmpty()) return (if (daysAhead == 1L) "Tomorrow" else ALL_DAYS[day.value - 1]) to onDay
    }
    return null
}
/** A bar's Instagram / Facebook / TikTok / X pages, found by the pipeline (bar_status in Firestore). */
data class BarSocials(val barId: String, val barName: String, val links: Map<String, String>)

/** [bar]'s social links, matched by id or name like dealsForBar. Empty if none were found. */
fun socialsForBar(bar: Bar, allSocials: List<BarSocials>): Map<String, String> {
    val name = simplifyName(bar.name)
    val withLinks = allSocials.filter { it.links.isNotEmpty() }
    return (withLinks.firstOrNull { it.barId == bar.id }
        ?: withLinks.firstOrNull { namesMatch(name, simplifyName(it.barName)) })?.links.orEmpty()
}

/** Buttons to show, in this order: ("Instagram", url), ("Facebook", url), ... */
fun socialButtons(links: Map<String, String>): List<Pair<String, String>> =
    listOf("instagram" to "Instagram", "facebook" to "Facebook", "tiktok" to "TikTok", "x" to "X")
        .mapNotNull { (key, label) -> links[key]?.let { label to it } }

/** When we know no links: a Google search for the bar's Instagram, e.g. "Kollege Klub Madison instagram". */
fun socialsSearchUrl(bar: Bar): String {
    val city = Regex("""([^,]+),\s*[A-Z]{2}\b""").find(bar.address)?.groupValues?.get(1)?.trim().orEmpty()
    val query = listOf(bar.name, city, "instagram").filter { it.isNotBlank() }.joinToString(" ")
    return "https://www.google.com/search?q=" + java.net.URLEncoder.encode(query, "UTF-8")
}

/**
 * Puts the price in front of the title when the title doesn't already show one:
 * ("Fireball Shots", 3.0) -> "$3 Fireball Shots", ("Double Rail Mixers", 2.5) -> "$2.50 Double Rail Mixers",
 * ("Wings", 0.5) -> "50¢ Wings". "$1 Any Tap" and deals without a price stay as they are.
 */
fun titleWithPrice(title: String, price: Double?): String {
    if (price == null || price <= 0 || title.contains('$') || title.contains('¢')) return title
    val cents = Math.round(price * 100)
    val label = when {
        cents < 100 -> "$cents¢"
        cents % 100 == 0L -> "$" + (cents / 100)
        else -> "$" + (cents / 100) + "." + (cents % 100).toString().padStart(2, '0')
    }
    return "$label $title"
}

/** A bar the pipeline found and saved in Firestore (bar_status), with where it is. */
data class StoredBar(
    val barId: String,
    val name: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val checkedAt: String,   // when the pipeline last saw it, e.g. "2026-12-01T14:05:00+00:00"
    val description: String = "",                    // one sentence from Gemini
    val categories: List<BarCategory> = emptyList(), // e.g. [SPORTS, ROOFTOP]
    val weeklyHours: List<String> = emptyList(),     // Google's week, e.g. "Monday: 11:00 AM – 2:00 AM"
    val rating: Double = 0.0,                        // Google's stars, e.g. 3.8
    val reviewCount: Int = 0,                        // how many Google reviews, e.g. 13
)

/** Today's line from Google's week: "Friday: 11:00 AM – 2:00 AM" -> "11:00 AM – 2:00 AM" (null if missing). */
fun todaysHoursFrom(weeklyHours: List<String>, today: DayOfWeek = LocalDate.now().dayOfWeek): String? {
    val dayName = today.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.US)
    return weeklyHours.firstOrNull { it.startsWith("$dayName:", ignoreCase = true) }
        ?.substringAfter(":")?.trim()?.takeIf { it.isNotEmpty() }
}

/** "sports" -> SPORTS, "live_music" -> LIVE_MUSIC (the pipeline's names); unknown names are skipped. */
fun barCategoriesFrom(keys: List<String>): List<BarCategory> =
    keys.mapNotNull { key -> BarCategory.entries.firstOrNull { it.name.equals(key, ignoreCase = true) } }.distinct()

/**
 * [bar] with the description and categories the pipeline wrote for it (matched by id or name).
 * The pipeline's categories replace the app's guesses (MockData or Google's types) when it has some.
 */
fun withStoredDetails(bar: Bar, stored: List<StoredBar>): Bar {
    val name = simplifyName(bar.name)
    val match = stored.firstOrNull { it.barId == bar.id }
        ?: stored.firstOrNull { namesMatch(name, simplifyName(it.name)) }
    val categories = match?.categories?.takeIf { it.isNotEmpty() } ?: bar.categories
    val description = match?.description?.takeIf { it.isNotBlank() } ?: bar.description
    // Google's live hours win; the pipeline's saved hours fill in when the app's search had none
    val hours = if (bar.hours.isBlank() || bar.hours == "Hours unavailable") {
        match?.let { todaysHoursFrom(it.weeklyHours) } ?: bar.hours
    } else {
        bar.hours
    }
    // Same for Google's star rating
    val useSavedRating = bar.reviewCount == 0 && (match?.reviewCount ?: 0) > 0
    return bar.copy(
        categories = categories,
        description = description,
        hours = hours,
        rating = if (useSavedRating) match!!.rating else bar.rating,
        reviewCount = if (useSavedRating) match!!.reviewCount else bar.reviewCount,
    )
}

/**
 * Stored bars that [have] doesn't include yet (matched by id or name, like deals), and that the
 * pipeline saw in the last [maxAgeDays] days (so a bar that closed or moved away drops off).
 */
fun missingStoredBars(
    have: List<Bar>,
    stored: List<StoredBar>,
    today: LocalDate = LocalDate.now(),
    maxAgeDays: Long = 14,
): List<StoredBar> {
    val ids = have.map { it.id }.toSet()
    val names = have.map { simplifyName(it.name) }
    val oldest = today.minusDays(maxAgeDays).toString()   // ISO dates compare as text
    return stored
        .filter { it.checkedAt.take(10) >= oldest }
        .filter { s -> s.barId !in ids && names.none { namesMatch(it, simplifyName(s.name)) } }
        .distinctBy { simplifyName(it.name) }
}

/** "Wando's" -> "wandos", "KOLLEGE KLUB" -> "kollegeklub" */
fun simplifyName(name: String): String = name.lowercase().filter { it.isLetterOrDigit() }

private fun namesMatch(a: String, b: String): Boolean =
    a.length >= 4 && b.length >= 4 && (a.contains(b) || b.contains(a))

private val ALL_DAYS = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
private val WEEKDAYS = ALL_DAYS.take(5)
private val WEEKEND = ALL_DAYS.drop(5)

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
