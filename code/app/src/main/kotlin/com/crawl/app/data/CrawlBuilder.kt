package com.crawl.app.data

import kotlin.random.Random

/*
 * CrawlBuilder.kt  ("Let Crawl build your crawl")
 *
 * Picks bars for a recommended crawl from what the user asked for:
 *   - how many bars
 *   - the vibe (Dancing, Sports Bar, Patio, ...)
 *   - where they're starting, and (optionally) where they want to end up
 *   - how far they're willing to walk in total
 *
 * How it chooses:
 *   1. Only bars near the route are considered (near the start, or near the
 *      line from start to end). If that's too few, the search area grows.
 *   2. Bars that match the vibe go first. If not enough match, the rest of the
 *      crawl is filled with the best-rated nearby bars (and we tell the user).
 *   3. The route is built one stop at a time: the next bar is one that's a
 *      short walk from the current one, well rated, and (if there's an end
 *      area) a bit closer to the end each time. If the next bar would go past
 *      the walking limit, the crawl stops there (fewer bars, and we say so).
 *
 * Plain Kotlin (no Android), so it's easy to unit test.
 */

/** A part of Madison the user can start or end in. */
data class CrawlArea(val id: String, val name: String, val latitude: Double, val longitude: Double)

/** Areas shown as choices on the Build Crawl screen. Add more here. */
val MADISON_AREAS = listOf(
    CrawlArea("state_st", "State Street", 43.0747, -89.3930),
    CrawlArea("langdon", "Langdon / Campus", 43.0767, -89.3958),
    CrawlArea("capitol", "Capitol Square", 43.0747, -89.3841),
    CrawlArea("regent", "Regent St / Camp Randall", 43.0680, -89.4100),
    CrawlArea("east", "East Wash / Willy St", 43.0800, -89.3700),
)

/** The choices the user made on the Build Crawl screen. */
data class CrawlRequest(
    val stops: Int,
    val vibes: Set<BarCategory>,       // empty = any vibe
    val startLat: Double,
    val startLng: Double,
    val endLat: Double? = null,        // null = end anywhere
    val endLng: Double? = null,
    val maxWalkMeters: Double? = null, // total walking between bars; null = no limit
)

/** A recommended crawl. */
data class BuiltCrawl(
    val bars: List<Bar>,
    /** Walking distance (meters) to each bar: [0] is from the start point, the rest are between bars. */
    val legMeters: List<Double>,
    /** True if the crawl has fewer bars than asked because more wouldn't fit in the walking limit. */
    val cutShortByDistance: Boolean = false,
) {
    /** Walking between bars (not counting getting to the first one). */
    val metersBetweenBars: Double get() = legMeters.drop(1).sum()

    /** Rough length of the night: time at each bar plus walking between them. */
    val estimatedMinutes: Int
        get() = bars.size * MINUTES_PER_BAR + (metersBetweenBars / WALK_METERS_PER_MINUTE).toInt()
}

// ---- Tuning knobs ----------------------------------------------------------
const val MINUTES_PER_BAR = 45
const val WALK_METERS_PER_MINUTE = 80.0

/** First try bars within this distance of the route, then widen. */
private val SEARCH_WIDTHS_METERS = listOf(800.0, 1_600.0, 3_200.0)

/** Avoid walks longer than this between two bars when there's another choice. */
private const val MAX_LEG_METERS = 1_200.0

/** Each rating star above 3.5 counts like being this many meters closer. */
private const val METERS_PER_RATING_STAR = 250.0

/** When filling in, a bar that matches the vibe counts like being this much closer. */
private const val VIBE_MATCH_BONUS_METERS = 600.0
// ----------------------------------------------------------------------------

/**
 * Builds a recommended crawl, or null if there are no bars at all.
 * [vibesOf] says which vibes a bar has (by default its categories).
 * [shuffle] picks among the top few choices at each stop instead of always the
 * best one, so "Shuffle" gives a different crawl.
 */
fun buildCrawl(
    bars: List<Bar>,
    request: CrawlRequest,
    vibesOf: (Bar) -> Set<BarCategory> = { it.categories.toSet() },
    shuffle: Boolean = false,
    random: Random = Random.Default,
): BuiltCrawl? {
    if (bars.isEmpty() || request.stops <= 0) return null

    fun matchesVibe(bar: Bar) = request.vibes.isEmpty() || vibesOf(bar).any { it in request.vibes }

    // 1. Bars near the route, widening the search until there are enough.
    val nearby = SEARCH_WIDTHS_METERS
        .map { width -> bars.filter { metersFromRoute(it, request) <= width } }
        .firstOrNull { inRange -> inRange.count(::matchesVibe) >= request.stops }
        ?: bars.filter { metersFromRoute(it, request) <= SEARCH_WIDTHS_METERS.last() }.ifEmpty { bars }

    // 2. Vibe matches first; fill in with the rest only if needed.
    val matching = nearby.filter(::matchesVibe)
    val pool = if (matching.size >= request.stops) matching else nearby
    val stops = minOf(request.stops, pool.size)

    // 3. Pick stops one at a time.
    val chosen = mutableListOf<Bar>()
    val legs = mutableListOf<Double>()
    var curLat = request.startLat
    var curLng = request.startLng
    var walkLeft = request.maxWalkMeters ?: Double.MAX_VALUE // walking to the first bar doesn't count
    var cutShort = false

    for (index in 0 until stops) {
        val remaining = pool.filter { it !in chosen }.filter { bar ->
            index == 0 || distanceMeters(curLat, curLng, bar.latitude, bar.longitude) <= walkLeft
        }
        if (remaining.isEmpty()) {
            cutShort = true
            break
        }
        // Pull toward the end area gets stronger with each stop.
        val endPull = (index + 1).toDouble() / stops

        fun cost(bar: Bar): Double {
            val walk = distanceMeters(curLat, curLng, bar.latitude, bar.longitude)
            var cost = walk
            if (index > 0 && walk > MAX_LEG_METERS) cost += 5 * (walk - MAX_LEG_METERS) // long walks are a last resort
            if (request.endLat != null && request.endLng != null) {
                cost += endPull * distanceMeters(bar.latitude, bar.longitude, request.endLat, request.endLng)
            }
            cost -= (bar.rating.takeIf { it > 0 } ?: 3.5).minus(3.5) * METERS_PER_RATING_STAR
            if (pool !== matching && matchesVibe(bar)) cost -= VIBE_MATCH_BONUS_METERS
            return cost
        }

        val ranked = remaining.sortedBy(::cost)
        val next = if (shuffle) ranked.take(3).random(random) else ranked.first()
        val walk = distanceMeters(curLat, curLng, next.latitude, next.longitude)
        if (index > 0) walkLeft -= walk
        legs += walk
        chosen += next
        curLat = next.latitude
        curLng = next.longitude
    }

    return BuiltCrawl(bars = chosen, legMeters = legs, cutShortByDistance = cutShort)
}

/** Distance from a bar to the start point, or to the start-to-end line if there's an end. */
private fun metersFromRoute(bar: Bar, request: CrawlRequest): Double {
    val endLat = request.endLat
    val endLng = request.endLng
    if (endLat == null || endLng == null) {
        return distanceMeters(request.startLat, request.startLng, bar.latitude, bar.longitude)
    }
    // Closest point on the start-end line (flat-earth math is fine across a city).
    val dx = endLng - request.startLng
    val dy = endLat - request.startLat
    val lengthSq = dx * dx + dy * dy
    val t = if (lengthSq == 0.0) 0.0
    else (((bar.longitude - request.startLng) * dx + (bar.latitude - request.startLat) * dy) / lengthSq).coerceIn(0.0, 1.0)
    return distanceMeters(bar.latitude, bar.longitude, request.startLat + t * dy, request.startLng + t * dx)
}

/**
 * Vibes we can tell from Google's place types (e.g. "sports_bar"), for bars
 * that aren't in MockData. Google doesn't tag things like "dive" or "rooftop",
 * so those only come from our own data.
 */
fun categoriesFromPlaceTypes(types: List<String>): List<BarCategory> = buildList {
    if ("sports_bar" in types) add(BarCategory.SPORTS)
    if ("night_club" in types || "dance_hall" in types) add(BarCategory.DANCE)
    if ("beer_garden" in types) add(BarCategory.PATIO)
    if ("live_music_venue" in types || "concert_hall" in types) add(BarCategory.LIVE_MUSIC)
}
