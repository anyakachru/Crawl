package com.crawl.app.data

/*
 * BarPresence.kt  (automatic crowd levels)
 *
 * Every bar has a circle around it (Bar.presenceRadiusMeters). While the app
 * is open, users who agreed to share check-ins are counted at the bar whose
 * circle they're standing in. The number of people counted at a bar becomes
 * its crowd level (LOW / MEDIUM / HIGH) using the thresholds below.
 *
 * Only the bar id leaves the phone, never the user's coordinates.
 *
 * This file is plain Kotlin (no Firebase or Android), so it's easy to unit test.
 * Firestore reads and writes live in PresenceRepository.kt.
 */

/** Default size of a bar's circle. Override per bar with Bar.presenceRadiusMeters. */
const val DEFAULT_PRESENCE_RADIUS_METERS = 40

// ---- Tuning knobs --------------------------------------------------------
// Only people with the app open AND sharing turned on are counted, so these
// numbers are much smaller than the real crowd. Raise them as the app grows.

/** 0..EMPTY_MAX_PEOPLE people -> no crowd data yet (no-data map pin). */
const val EMPTY_MAX_PEOPLE = 0

/** EMPTY_MAX_PEOPLE+1..LOW_MAX_PEOPLE people -> LOW (green pin) */
const val LOW_MAX_PEOPLE = 4

/** LOW_MAX_PEOPLE+1..MEDIUM_MAX_PEOPLE people -> MEDIUM (yellow). More than that -> HIGH (red). */
const val MEDIUM_MAX_PEOPLE = 11

/** You have to stay inside a bar's circle this long to count (so walking past doesn't). */
const val DWELL_MS = 3 * 60_000L

/** While you stay at a bar, your check-in is refreshed this often. */
const val HEARTBEAT_MS = 5 * 60_000L

/** A check-in older than this no longer counts (app closed, phone died, etc). */
const val PRESENCE_EXPIRES_MS = 12 * 60_000L

/** A "Report Crowd" tap counts for this long, then it's too old to trust. */
const val REPORT_EXPIRES_MS = 60 * 60_000L

/**
 * You can only "Report Crowd" when you're this close to a bar: its check-in
 * circle plus this much extra, since GPS inside a building can be off by 20-50 m.
 */
const val REPORT_EXTRA_METERS = 25

/** Once checked in, you have to get this much further out to count as "left" (stops GPS jitter flip-flopping). */
const val EXIT_BUFFER_METERS = 15
// --------------------------------------------------------------------------

/** True if too few people are checked in to say how busy a bar is. */
fun hasNoCrowdData(people: Int): Boolean = people <= EMPTY_MAX_PEOPLE

/** How busy a bar is, given how many app users are there right now. */
fun crowdLevelForHeadcount(people: Int): CrowdLevel = when {
    people <= LOW_MAX_PEOPLE -> CrowdLevel.LOW
    people <= MEDIUM_MAX_PEOPLE -> CrowdLevel.MEDIUM
    else -> CrowdLevel.HIGH
}

/**
 * The bar whose circle the user is standing in, or null if none.
 * If circles overlap (State St), the closest bar wins.
 * [currentBarId] is the bar the user is already checked in at; it gets a
 * slightly bigger circle so GPS jitter at the edge doesn't check them out.
 */
fun barUserIsAt(lat: Double, lng: Double, bars: List<Bar>, currentBarId: String? = null): String? =
    bars
        .map { bar -> bar to distanceMeters(lat, lng, bar.latitude, bar.longitude) }
        .filter { (bar, meters) ->
            val radius = bar.presenceRadiusMeters + if (bar.id == currentBarId) EXIT_BUFFER_METERS else 0
            meters <= radius
        }
        .minByOrNull { (_, meters) -> meters }
        ?.first?.id

/** How many fresh check-ins each bar has. Each check-in is (barId, lastSeenMillis), one per user. */
fun headcountsByBar(checkIns: List<Pair<String, Long>>, now: Long): Map<String, Int> =
    checkIns
        .filter { (_, lastSeen) -> now - lastSeen <= PRESENCE_EXPIRES_MS }
        .groupingBy { (barId, _) -> barId }
        .eachCount()

/** One key per reporter, so each user's reports collapse to their newest. Signed-out reports each count once. */
private fun reporterKey(report: LiveCrowdReport): String = report.userId.ifBlank { "anon-${report.timestamp}" }

/**
 * The crowd level from recent "Report Crowd" taps at one bar, or null if there
 * are none. Only each user's newest report counts, reports older than
 * REPORT_EXPIRES_MS are ignored, and the rest are averaged (Low=0, Medium=1, High=2).
 */
fun crowdLevelFromReports(reports: List<LiveCrowdReport>, now: Long): CrowdLevel? {
    val recent = reports
        .filter { now - it.timestamp <= REPORT_EXPIRES_MS }
        .groupBy(::reporterKey)
        .map { (_, mine) -> mine.maxBy { it.timestamp } }
    if (recent.isEmpty()) return null
    val average = recent.map { it.level.ordinal }.average()
    return CrowdLevel.entries[Math.round(average).toInt().coerceIn(0, CrowdLevel.entries.size - 1)]
}

/** How many users' reports are still recent enough to count (matches crowdLevelFromReports). */
fun recentReportCount(reports: List<LiveCrowdReport>, now: Long): Int =
    reports.filter { now - it.timestamp <= REPORT_EXPIRES_MS }.distinctBy(::reporterKey).size

/**
 * A bar's crowd level from both sources, or null when there's no real data.
 * Check-ins can only undercount (most people there don't have the app), so
 * when both exist we show the busier of the two.
 */
fun combinedCrowdLevel(peopleHere: Int, fromReports: CrowdLevel?): CrowdLevel? {
    val fromCheckIns = if (hasNoCrowdData(peopleHere)) null else crowdLevelForHeadcount(peopleHere)
    return listOfNotNull(fromCheckIns, fromReports).maxByOrNull { it.ordinal }
}

/** How far (meters) a point is from a bar. */
fun metersFromBar(lat: Double, lng: Double, bar: Bar): Double =
    distanceMeters(lat, lng, bar.latitude, bar.longitude)

/** Farthest (meters) you can be from [bar] and still report its crowd. */
fun reportRangeMeters(bar: Bar): Int = bar.presenceRadiusMeters + REPORT_EXTRA_METERS

/** True if someone at this spot is close enough to [bar] to report its crowd. */
fun canReportCrowdAt(lat: Double, lng: Double, bar: Bar): Boolean =
    metersFromBar(lat, lng, bar) <= reportRangeMeters(bar)

/** What the app should tell Firestore after a new location. */
sealed interface PresenceAction {
    data object Nothing : PresenceAction
    data class CheckIn(val barId: String) : PresenceAction
    data object CheckOut : PresenceAction
}

/**
 * Decides when to check the user in or out as their location changes.
 *  - Inside a bar's circle for DWELL_MS -> CheckIn(bar)
 *  - Still there HEARTBEAT_MS later -> CheckIn(bar) again (refreshes the timestamp)
 *  - Left the circle -> CheckOut
 */
class PresenceTracker {
    /** The bar we're currently counted at, or null. */
    var checkedInBarId: String? = null
        private set

    private var candidateBarId: String? = null
    private var candidateSince = 0L
    private var lastCheckInAt = 0L

    /** [barId] is the bar the user is standing at (from barUserIsAt), or null. */
    fun onLocation(barId: String?, now: Long): PresenceAction {
        if (barId != candidateBarId) {
            candidateBarId = barId
            candidateSince = now
        }

        if (checkedInBarId != null && barId != checkedInBarId) {
            checkedInBarId = null
            return PresenceAction.CheckOut
        }

        if (barId == null || now - candidateSince < DWELL_MS) return PresenceAction.Nothing

        val isNewCheckIn = checkedInBarId != barId
        if (isNewCheckIn || now - lastCheckInAt >= HEARTBEAT_MS) {
            checkedInBarId = barId
            lastCheckInAt = now
            return PresenceAction.CheckIn(barId)
        }
        return PresenceAction.Nothing
    }

    /** Sharing was turned off: forget everything. */
    fun reset() {
        checkedInBarId = null
        candidateBarId = null
    }
}
