package com.crawl.app.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class StoredBarsTest {
    private fun bar(id: String, name: String) =
        Bar(id, name, "", 0.0, 0.0, "", emptyList(), 0.0, 0, 1, CrowdLevel.LOW, 0, emptyList(), "")

    private fun stored(id: String, name: String, checkedAt: String = "2026-11-30T14:00:00+00:00") =
        StoredBar(id, name, "", 43.07, -89.39, checkedAt)

    private val today = LocalDate.of(2026, 12, 1)

    @Test
    fun barsTheSearchMissedAreAdded() {
        val have = listOf(bar("ChIJkk", "The Kollege Klub"), bar("wandos", "Wando's"))
        val fromPipeline = listOf(stored("ChIJkk", "The Kollege Klub"), stored("ChIJwa", "Wando's"),
                                  stored("ChIJuu", "The Double U"))
        assertEquals(listOf("The Double U"), missingStoredBars(have, fromPipeline, today).map { it.name })
    }

    @Test
    fun barsThePipelineHasNotSeenLatelyAreLeftOut() {
        val old = stored("ChIJold", "Closed Bar", checkedAt = "2026-10-01T14:00:00+00:00")
        assertEquals(emptyList<StoredBar>(), missingStoredBars(emptyList(), listOf(old), today))
    }
}
