package com.crawl.app.ui.navigation
 
object Routes {
    const val HOME = "home"
    const val BROWSE = "browse"
    const val MAP = "map"
    const val CRAWL_PLANNER = "crawl_planner"
    const val PROFILE = "profile"
    const val BAR_DETAILS = "bar_details"
    const val CRAWL_SUMMARY = "crawl_summary"
    const val CAMERA = "camera"
    const val NOTIFICATIONS = "notifications"
    const val SAVED_CRAWLS = "saved_crawls"
    const val FRIENDS = "friends"
    const val BUILD_CRAWL = "build_crawl"

    const val LOGIN = "login"
    const val PAST_CRAWL = "past_crawl"

    const val ARG_BAR_ID = "barId"
    const val ARG_CRAWL_ID = "crawlId"

    fun barDetails(barId: String) = "$BAR_DETAILS/$barId"
    fun crawlSummary(crawlId: String) = "$CRAWL_SUMMARY/$crawlId"
    fun pastCrawl(crawlId: String) = "$PAST_CRAWL/$crawlId"
    fun crawlPlanner(crawlId: String? = null) =
        if (crawlId == null) CRAWL_PLANNER else "$CRAWL_PLANNER?$ARG_CRAWL_ID=$crawlId"
    fun camera(crawlId: String? = null) =
        if (crawlId.isNullOrBlank()) CAMERA else "$CAMERA?$ARG_CRAWL_ID=$crawlId"
}