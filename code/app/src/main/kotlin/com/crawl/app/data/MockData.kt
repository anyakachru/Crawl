package com.crawl.app.data

/*
 * MockData.kt  (AC-06)
 *
 * Single source of dummy data for the whole team. Every screen should read
 * from here (never hard-code a bar inside a screen) so that Home, Browse,
 * Map, Bar Details, Crawl Planner, Crawl Summary, and Profile all show the
 * same bars, deals, reviews, and users.
 *
 * NOTE: Bar names are real Madison bars so the demo feels familiar, but
 * addresses/coordinates are approximate and ALL specials, ratings, crowd
 * levels, and reviews are made up for testing. "Skyline Social" is fictional.
 *
 * When we add a real backend (e.g. Firebase), the models below stay the same
 * and only the functions at the bottom of MockData need to change.
 */

// ---------------------------------------------------------------------------
// Models
// ---------------------------------------------------------------------------

enum class CrowdLevel(val label: String) {
    LOW("Low"),
    MEDIUM("Medium"),
    HIGH("High"),
}

enum class BarCategory(val label: String) {
    HAPPY_HOUR("Happy Hour"),
    ROOFTOP("Rooftop"),
    DANCE("Dancing"),
    SPORTS("Sports Bar"),
    DIVE("Dive"),
    LIVE_MUSIC("Live Music"),
    PATIO("Patio"),
}

data class Bar(
    val id: String,
    val name: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val hours: String,
    val categories: List<BarCategory>,
    val rating: Double,          // 0.0 - 5.0
    val reviewCount: Int,
    val priceLevel: Int,         // 1 = $, 2 = $$, 3 = $$$
    val crowdLevel: CrowdLevel,
    val waitMinutes: Int,        // current estimated line wait
    val popularDrinks: List<String>,
    val description: String,
    val imageUrls: List<String> = emptyList(), // empty -> UI shows placeholder
    val isFeatured: Boolean = false,
    // How close (meters) a user has to be to count as "at" this bar. Bigger bars
    // or ones with patios can use a bigger circle. See BarPresence.kt.
    val presenceRadiusMeters: Int = DEFAULT_PRESENCE_RADIUS_METERS,
    // How many app users are checked in here right now (0 if none / unknown).
    val peopleHere: Int = 0,
    // How many users tapped "Report Crowd" here in the last hour.
    val recentReports: Int = 0,
    // False = nobody is checked in and nobody reported, so crowdLevel is meaningless:
    // the map pin uses the no-data color and the crowd badge is hidden.
    val hasCrowdData: Boolean = false,
)

data class Deal(
    val id: String,
    val barId: String,
    val title: String,
    val description: String,
    val dayOfWeek: String,       // "Thursday", or "Daily"
    val timeWindow: String,      // "8 PM - 10 PM"
)

data class Review(
    val id: String,
    val barId: String,
    val userId: String,
    val rating: Int,             // 1 - 5
    val text: String,
    val postedAgo: String,       // display string, e.g. "2h ago"
    val photoUrl: String? = null,
)

data class UserProfile(
    val id: String = "",
    val displayName: String = "",
    val username: String = "",
    val avatarUrl: String? = null,
    val favoriteBarIds: List<String> = emptyList(),
    val savedCrawlIds: List<String> = emptyList(),
    val email: String = "",
    val searchKey: String = "",
    val friendIds: List<String> = emptyList(),
)

/** A user's live "how busy is it" report (Crowd Report dialog, AC-09). */
data class CrowdReport(
    val id: String,
    val barId: String,
    val userId: String,
    val level: CrowdLevel,
    val waitMinutes: Int,
    val reportedAgo: String,     // display string, e.g. "12m ago"
)

/** Community photo of a drink or the crowd (camera feature). */
data class BarPhoto(
    val id: String,
    val barId: String,
    val userId: String,
    val caption: String,
    val imageUrl: String? = null, // null -> placeholder until camera upload exists
    val postedAgo: String,
)



// ---------------------------------------------------------------------------
// Data
// ---------------------------------------------------------------------------

object MockData {

    val bars: List<Bar> = listOf(
        Bar(
            id = "kk",
            name = "Kollege Klub",
            address = "529 N Lake St, Madison, WI",
            latitude = 43.0763, longitude = -89.3966,
            hours = "11 AM - 2:30 AM",
            categories = listOf(BarCategory.DANCE, BarCategory.HAPPY_HOUR),
            rating = 4.3, reviewCount = 212, priceLevel = 1,
            crowdLevel = CrowdLevel.HIGH, waitMinutes = 25,
            popularDrinks = listOf("Long Island", "Vodka Lemonade", "Busch Light Pitcher"),
            description = "Classic campus staple near Langdon. Packed on weekends.",
            isFeatured = true,
        ),
        Bar(
            id = "wandos",
            name = "Wando's",
            address = "602 University Ave, Madison, WI",
            latitude = 43.0731, longitude = -89.3996,
            hours = "11 AM - 2 AM",
            categories = listOf(BarCategory.SPORTS, BarCategory.HAPPY_HOUR),
            rating = 4.1, reviewCount = 188, priceLevel = 1,
            crowdLevel = CrowdLevel.MEDIUM, waitMinutes = 10,
            popularDrinks = listOf("Fishbowl", "Spotted Cow", "Rum & Coke"),
            description = "Sports on every screen and fishbowls for the group.",
            isFeatured = true,
        ),
        Bar(
            id = "doubleu",
            name = "The Double U",
            address = "620 University Ave, Madison, WI",
            latitude = 43.0729, longitude = -89.4001,
            hours = "8 PM - 2:30 AM",
            categories = listOf(BarCategory.DANCE),
            rating = 3.9, reviewCount = 140, priceLevel = 2,
            crowdLevel = CrowdLevel.HIGH, waitMinutes = 30,
            popularDrinks = listOf("Vodka Cran", "Tequila Soda", "White Claw"),
            description = "Late-night dance floor right on University.",
            isFeatured = true,
        ),
        Bar(
            id = "chasers",
            name = "Chasers",
            address = "319 W Gorham St, Madison, WI",
            latitude = 43.0745, longitude = -89.3917,
            hours = "4 PM - 2:30 AM",
            categories = listOf(BarCategory.DANCE, BarCategory.SPORTS),
            rating = 4.0, reviewCount = 121, priceLevel = 1,
            crowdLevel = CrowdLevel.MEDIUM, waitMinutes = 15,
            popularDrinks = listOf("Bomb Shot", "Vodka Red Bull", "Miller Lite"),
            description = "Two floors, cheap shots, and a big game-day crowd.",
        ),
        Bar(
            id = "redrock",
            name = "Red Rock Saloon",
            address = "222 W Gorham St, Madison, WI",
            latitude = 43.0752, longitude = -89.3901,
            hours = "7 PM - 2:30 AM",
            categories = listOf(BarCategory.LIVE_MUSIC, BarCategory.DANCE),
            rating = 4.2, reviewCount = 97, priceLevel = 2,
            crowdLevel = CrowdLevel.LOW, waitMinutes = 0,
            popularDrinks = listOf("Whiskey Coke", "Tall Boy", "Margarita"),
            description = "Country bar with line dancing and live bands.",
            isFeatured = true,
        ),
        Bar(
            id = "mondays",
            name = "Mondays",
            address = "523 State St, Madison, WI",
            latitude = 43.0748, longitude = -89.3955,
            hours = "12 PM - 2 AM",
            categories = listOf(BarCategory.DIVE, BarCategory.HAPPY_HOUR),
            rating = 4.0, reviewCount = 76, priceLevel = 1,
            crowdLevel = CrowdLevel.LOW, waitMinutes = 0,
            popularDrinks = listOf("PBR", "Jameson Shot", "Gin & Tonic"),
            description = "Low-key State Street dive, good for starting the night.",
        ),
        Bar(
            id = "nittygritty",
            name = "Nitty Gritty",
            address = "223 N Frances St, Madison, WI",
            latitude = 43.0721, longitude = -89.3963,
            hours = "11 AM - 2 AM",
            categories = listOf(BarCategory.SPORTS, BarCategory.PATIO),
            rating = 4.4, reviewCount = 164, priceLevel = 2,
            crowdLevel = CrowdLevel.MEDIUM, waitMinutes = 5,
            popularDrinks = listOf("Birthday Beer", "Spotted Cow", "Burger + Pint"),
            description = "Birthday-party favorite with food and a patio.",
        ),
        Bar(
            id = "whiskeyjacks",
            name = "Whiskey Jack's",
            address = "552 State St, Madison, WI",
            latitude = 43.0749, longitude = -89.3962,
            hours = "8 PM - 2:30 AM",
            categories = listOf(BarCategory.DANCE),
            rating = 3.8, reviewCount = 88, priceLevel = 2,
            crowdLevel = CrowdLevel.HIGH, waitMinutes = 20,
            popularDrinks = listOf("Fireball Shot", "Vodka Sprite", "Bud Light"),
            description = "Saloon-style dance bar on State Street.",
        ),
        Bar(
            id = "dannys",
            name = "Danny's Pub",
            address = "320 State St, Madison, WI",
            latitude = 43.0747, longitude = -89.3920,
            hours = "3 PM - 2 AM",
            categories = listOf(BarCategory.DIVE),
            rating = 4.1, reviewCount = 65, priceLevel = 1,
            crowdLevel = CrowdLevel.LOW, waitMinutes = 0,
            popularDrinks = listOf("Old Fashioned", "High Life", "Rail Mixer"),
            description = "No-frills pub with a jukebox and cheap drinks.",
        ),
        Bar(
            id = "skyline",
            name = "Skyline Social",
            address = "100 W Mifflin St, Madison, WI",
            latitude = 43.0760, longitude = -89.3870,
            hours = "4 PM - 1 AM",
            categories = listOf(BarCategory.ROOFTOP, BarCategory.PATIO, BarCategory.HAPPY_HOUR),
            rating = 4.5, reviewCount = 54, priceLevel = 3,
            crowdLevel = CrowdLevel.MEDIUM, waitMinutes = 10,
            popularDrinks = listOf("Espresso Martini", "Aperol Spritz", "Old Fashioned"),
            description = "Fictional rooftop bar with Capitol views (placeholder data).",
            isFeatured = true,
        ),
        Bar(
            id = "big10",
            name = "Big Ten Pub",
            address = "1330 Regent St, Madison, WI",
            latitude = 43.0673, longitude = -89.4085,
            hours = "11 AM - 2 AM",
            categories = listOf(BarCategory.SPORTS, BarCategory.HAPPY_HOUR),
            rating = 4.4, reviewCount = 155, priceLevel = 1,
            crowdLevel = CrowdLevel.HIGH, waitMinutes = 20,
            popularDrinks = listOf("Spotted Cow", "Tailgate Pitcher", "Badger Shot"),
            description = "Regent Street game day classic right by Camp Randall.",
            isFeatured = true,
        ),
        Bar(
            id = "sconnies",
            name = "Sconnie Bar",
            address = "1421 Regent St, Madison, WI",
            latitude = 43.0672, longitude = -89.4105,
            hours = "11 AM - 2:30 AM",
            categories = listOf(BarCategory.SPORTS, BarCategory.PATIO),
            rating = 4.3, reviewCount = 142, priceLevel = 1,
            crowdLevel = CrowdLevel.HIGH, waitMinutes = 25,
            popularDrinks = listOf("Badger Bomb", "Miller Lite Pitcher", "Sconnie Burger"),
            description = "Huge game day patio on Regent St.",
            isFeatured = true,
        ),
        Bar(
            id = "luckys",
            name = "Lucky's 13 Pub",
            address = "1313 Regent St, Madison, WI",
            latitude = 43.0674, longitude = -89.4080,
            hours = "11 AM - 2 AM",
            categories = listOf(BarCategory.SPORTS, BarCategory.HAPPY_HOUR),
            rating = 4.2, reviewCount = 110, priceLevel = 2,
            crowdLevel = CrowdLevel.HIGH, waitMinutes = 15,
            popularDrinks = listOf("Lucky's Ale", "Cheese Curds", "Bloody Mary"),
            description = "Favorite Regent St spot for pre-game drinks and food.",
            isFeatured = true,
        ),
        Bar(
            id = "camprandall",
            name = "Camp Randall Stadium",
            address = "1440 Monroe St, Madison, WI",
            latitude = 43.0700, longitude = -89.4124,
            hours = "Open on Game Days",
            categories = listOf(BarCategory.SPORTS),
            rating = 4.9, reviewCount = 520, priceLevel = 2,
            crowdLevel = CrowdLevel.HIGH, waitMinutes = 0,
            popularDrinks = listOf("Jump Around!", "Beer", "Popcorn"),
            description = "Home of Wisconsin Badgers football! Final destination for game day.",
            isFeatured = true,
        ),
        Bar(
            id = "brats",
            name = "State Street Brats",
            address = "603 State St, Madison, WI",
            latitude = 43.0746, longitude = -89.3970,
            hours = "11 AM - 2:30 AM",
            categories = listOf(BarCategory.SPORTS, BarCategory.PATIO, BarCategory.HAPPY_HOUR),
            rating = 4.4, reviewCount = 195, priceLevel = 1,
            crowdLevel = CrowdLevel.MEDIUM, waitMinutes = 10,
            popularDrinks = listOf("Brats & Pitchers", "Spotted Cow", "Red Death"),
            description = "Iconic State Street sports bar & grill with two floors and outdoor patio.",
            isFeatured = true,
        ),
    )

    val deals: List<Deal> = listOf(
        Deal("d1", "kk", "$3 Rail Mixers", "All rail mixers $3.", "Thursday", "8 PM - 10 PM"),
        Deal("d2", "kk", "Half-Price Pitchers", "Domestic pitchers half off.", "Tuesday", "9 PM - Close"),
        Deal("d3", "wandos", "$10 Fishbowls", "Any fishbowl for $10.", "Friday", "4 PM - 8 PM"),
        Deal("d4", "doubleu", "No Cover Before 10", "Skip the cover if you arrive early.", "Saturday", "8 PM - 10 PM"),
        Deal("d5", "chasers", "$2 Bomb Shots", "Bomb shots $2 all night.", "Wednesday", "All night"),
        Deal("d6", "redrock", "Line Dance Lessons", "Free lessons, $4 tall boys.", "Thursday", "7 PM - 9 PM"),
        Deal("d7", "mondays", "Happy Hour", "$1 off taps and wells.", "Daily", "4 PM - 7 PM"),
        Deal("d8", "nittygritty", "Burger + Beer", "Burger and a pint for $12.", "Monday", "5 PM - 9 PM"),
        Deal("d9", "whiskeyjacks", "$5 Doubles", "Double rail mixers for $5.", "Friday", "9 PM - 11 PM"),
        Deal("d10", "skyline", "Sunset Spritz", "$6 spritzes on the roof.", "Daily", "4 PM - 6 PM"),
    )

    val users: List<UserProfile> = listOf(
        UserProfile(
            id = "u1",
            displayName = "Bucky Badger",
            username = "@bucky",
            favoriteBarIds = listOf("kk", "redrock", "skyline"),
            savedCrawlIds = listOf("c1", "c3", "c4"),
        ),
        UserProfile(
            id = "u2",
            displayName = "Jamie Lee",
            username = "@jamielee",
            favoriteBarIds = listOf("wandos", "nittygritty"),
            savedCrawlIds = listOf("c2"),
        ),
        UserProfile(
            id = "u3",
            displayName = "Sam Ortiz",
            username = "@samo",
            favoriteBarIds = listOf("doubleu", "chasers"),
            savedCrawlIds = emptyList(),
        ),
    )

    /** The logged-in user for all screens (Profile, favorites, etc.). */
    val currentUser: UserProfile get() = users.first()

    val reviews: List<Review> = listOf(
        Review("r1", "kk", "u2", 5, "Line moved fast tonight, music was great.", "1h ago"),
        Review("r2", "kk", "u3", 4, "Super packed after 11 but worth it.", "3h ago"),
        Review("r3", "wandos", "u1", 4, "Fishbowls never miss.", "2d ago"),
        Review("r4", "doubleu", "u2", 3, "30 min line, dance floor was fun once in.", "5h ago"),
        Review("r5", "redrock", "u1", 5, "Line dancing lesson was a blast.", "1d ago"),
        Review("r6", "nittygritty", "u3", 5, "Best burgers on campus.", "4d ago"),
        Review("r7", "skyline", "u2", 4, "Great view, pricier drinks.", "6h ago"),
        Review("r8", "chasers", "u1", 4, "Cheap shots, good crowd on game day.", "2d ago"),
    )

    val crowdReports: List<CrowdReport> = listOf(
        CrowdReport("cr1", "kk", "u2", CrowdLevel.HIGH, 25, "8m ago"),
        CrowdReport("cr2", "kk", "u3", CrowdLevel.HIGH, 30, "35m ago"),
        CrowdReport("cr3", "doubleu", "u1", CrowdLevel.HIGH, 30, "15m ago"),
        CrowdReport("cr4", "wandos", "u3", CrowdLevel.MEDIUM, 10, "20m ago"),
        CrowdReport("cr5", "redrock", "u2", CrowdLevel.LOW, 0, "40m ago"),
        CrowdReport("cr6", "skyline", "u1", CrowdLevel.MEDIUM, 10, "1h ago"),
    )

    val photos: List<BarPhoto> = listOf(
        BarPhoto("p1", "kk", "u2", "Long Island season", postedAgo = "1h ago"),
        BarPhoto("p2", "wandos", "u1", "Fishbowl for 4", postedAgo = "2d ago"),
        BarPhoto("p3", "redrock", "u3", "Line dancing night", postedAgo = "1d ago"),
        BarPhoto("p4", "skyline", "u2", "Capitol at sunset", postedAgo = "6h ago"),
        BarPhoto("p5", "doubleu", "u1", "Packed dance floor", postedAgo = "5h ago"),
    )

    val crawls: List<Crawl> = listOf(
        Crawl(
            id = "c_founders",
            name = "Founder's Favorites",
            createdByUserId = "u1",
            date = "Fri, Nov 13",
            stops = listOf(
                CrawlStop("doubleu", 1, "8:00 PM", 60, 10),
                CrawlStop("brats", 2, "9:15 PM", 75, 15),
                CrawlStop("chasers", 3, "10:45 PM", 90, 15),
            ),
            isTrending = true,
        ),
        Crawl(
            id = "c_gameday",
            name = "Pre-Game Day Tailgate Crawl",
            createdByUserId = "u1",
            date = "Sat, Nov 7",
            stops = listOf(
                CrawlStop("sconnies", 1, "9:00 AM", 60, 10),
                CrawlStop("luckys", 2, "10:10 AM", 60, 10),
                CrawlStop("big10", 3, "11:20 AM", 60, 10),
                CrawlStop("camprandall", 4, "12:30 PM", 180, 10),
            ),
            isTrending = true,
        ),
        Crawl(
            id = "c1",
            name = "Classic Langdon Loop",
            createdByUserId = "u1",
            date = "Fri, Oct 23",
            stops = listOf(
                CrawlStop("mondays", 1, "9:00 PM", 45, 10),
                CrawlStop("wandos", 2, "9:50 PM", 60, 15),
                CrawlStop("kk", 3, "11:00 PM", 90, 20),
            ),
            isTrending = true,
        ),
        Crawl(
            id = "c3",
            name = "Boots & Dance Floors",
            createdByUserId = "u1",
            date = "Thu, Oct 29",
            stops = listOf(
                CrawlStop("skyline", 1, "8:30 PM", 45, 20),
                CrawlStop("redrock", 2, "9:25 PM", 75, 15),
                CrawlStop("whiskeyjacks", 3, "10:50 PM", 60, 15),
                CrawlStop("doubleu", 4, "12:00 AM", 60, 15),
            ),
            isTrending = true,
        ),
        // Completed crawl for the Crawl Summary screen (AC-11).
        // The last stop was skipped, so visited != all stops.
        Crawl(
            id = "c4",
            name = "Last Friday",
            createdByUserId = "u1",
            date = "Fri, Oct 16",
            stops = listOf(
                CrawlStop("mondays", 1, "9:15 PM", 40, 9, visited = true),
                CrawlStop("chasers", 2, "10:05 PM", 70, 14, visited = true),
                CrawlStop("kk", 3, "11:25 PM", 80, 22, visited = true),
                CrawlStop("doubleu", 4, "12:55 AM", 45, 15, visited = false),
            ),
            status = CrawlStatus.COMPLETED,
        ),
    )

    // -----------------------------------------------------------------------
    // Lookup helpers (use these instead of filtering lists inside screens)
    // -----------------------------------------------------------------------

    fun getBar(id: String): Bar? = bars.find { it.id == id }

    fun getUser(id: String): UserProfile? = users.find { it.id == id }

    fun getCrawl(id: String): Crawl? = crawls.find { it.id == id }

    fun featuredBars(): List<Bar> = bars.filter { it.isFeatured }

    fun trendingCrawls(): List<Crawl> = crawls.filter { it.isTrending }

    fun completedCrawls(): List<Crawl> = crawls.filter { it.status == CrawlStatus.COMPLETED }

    fun crowdReportsForBar(barId: String): List<CrowdReport> =
        crowdReports.filter { it.barId == barId }

    fun photosForBar(barId: String): List<BarPhoto> = photos.filter { it.barId == barId }

    fun isFavorite(barId: String, user: UserProfile = currentUser): Boolean =
        barId in user.favoriteBarIds

    /** Shared "$", "$$", "$$$" label so every screen formats price the same. */
    fun priceLabel(bar: Bar): String = "$".repeat(bar.priceLevel.coerceIn(1, 3))

    fun dealsForBar(barId: String): List<Deal> = deals.filter { it.barId == barId }

    fun reviewsForBar(barId: String): List<Review> = reviews.filter { it.barId == barId }

    fun favoriteBars(user: UserProfile = currentUser): List<Bar> =
        user.favoriteBarIds.mapNotNull { getBar(it) }

    fun savedCrawls(user: UserProfile = currentUser): List<Crawl> =
        user.savedCrawlIds.mapNotNull { getCrawl(it) }

    /** Bars in crawl order, skipping any unknown ids. */
    fun barsInCrawl(crawl: Crawl): List<Bar> =
        crawl.stops.sortedBy { it.order }.mapNotNull { getBar(it.barId) }

    /**
     * Search used by Browse. Matches bar name, address, popular drinks, or
     * category label (case-insensitive). Pass empty categories for "all".
     */
    fun searchBars(
        query: String,
        categories: Set<BarCategory> = emptySet()
    ): List<Bar> {
        val q = query.trim().lowercase()

        return bars.filter { bar ->
            val matchesCategory =
                categories.isEmpty() || bar.categories.any { it in categories }

            val matchesQuery =
                q.isEmpty() ||
                bar.name.lowercase().contains(q) ||
                bar.address.lowercase().contains(q) ||
                bar.popularDrinks.any { it.lowercase().contains(q) } ||
                bar.categories.any { it.label.lowercase().contains(q) }

            matchesCategory && matchesQuery
        }
    }
}