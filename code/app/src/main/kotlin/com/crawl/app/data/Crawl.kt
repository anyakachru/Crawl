package com.crawl.app.data

enum class CrawlStatus { PLANNED, COMPLETED }

data class CrawlStop(
    val barId: String = "",
    val order: Int = 1,              // 1-based position in the crawl
    val arrivalTime: String = "",     // display string, e.g. "9:00 PM" (Summary timeline)
    val estimatedStayMinutes: Int = 45,
    val estimatedCost: Int = 10,      // dollars per person, TODO default subject to change?
    val visited: Boolean = false, // only meaningful for COMPLETED crawls
)

data class Crawl(
    val id: String = "",
    val name: String = "",
    val createdByUserId: String = "",
    val date: String = "",            // display string, e.g. "Fri, Oct 23"
    val stops: List<CrawlStop> = emptyList(),
    val status: CrawlStatus = CrawlStatus.PLANNED,
    val isTrending: Boolean = false,
) {
    val orderedStops: List<CrawlStop> get() = stops.sortedBy { it.order }
    val totalMinutes: Int get() = stops.sumOf { it.estimatedStayMinutes }
    val totalCost: Int get() = stops.sumOf { it.estimatedCost }
    val visitedStops: List<CrawlStop> get() = orderedStops.filter { it.visited }
    val spentSoFar: Int get() = visitedStops.sumOf { it.estimatedCost }
}
