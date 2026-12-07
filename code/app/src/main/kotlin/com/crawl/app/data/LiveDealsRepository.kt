package com.crawl.app.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * Reads the deals the LLM pipeline published to Firestore.
 * The listener pushes updates live, and Firestore caches them on the phone,
 * so deals still show offline after the first load.
 */
class LiveDealsRepository(private val db: FirebaseFirestore = Firebase.firestore) {

    fun observeDeals(): Flow<List<LiveDeal>> = callbackFlow {
        val registration = db.collection("deals").addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.w(TAG, "Couldn't load live deals; keeping what we have", error)
                return@addSnapshotListener
            }
            trySend(snapshot?.documents?.mapNotNull { it.toLiveDeal() }.orEmpty())
        }
        awaitClose { registration.remove() }
    }

    /** Each bar's social links from bar_status (written by the pipeline). */
    fun observeSocials(): Flow<List<BarSocials>> = callbackFlow {
        val registration = db.collection("bar_status").addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.w(TAG, "Couldn't load bar socials; keeping what we have", error)
                return@addSnapshotListener
            }
            trySend(snapshot?.documents?.mapNotNull { it.toBarSocials() }.orEmpty())
        }
        awaitClose { registration.remove() }
    }

    /** Every bar the pipeline saved with a location (one read when the bar list loads). */
    suspend fun loadStoredBars(): List<StoredBar> =
        db.collection("bar_status").get().await().documents.mapNotNull { it.toStoredBar() }

    private companion object {
        const val TAG = "LiveDealsRepository"
    }
}

private fun DocumentSnapshot.toStoredBar(): StoredBar? {
    val latitude = getDouble("latitude") ?: return null
    val longitude = getDouble("longitude") ?: return null
    val name = getString("name") ?: return null
    val categoryKeys = (get("categories") as? List<*>)?.filterIsInstance<String>().orEmpty()
    return StoredBar(
        barId = id,
        name = name,
        address = getString("address").orEmpty(),
        latitude = latitude,
        longitude = longitude,
        checkedAt = getString("checked_at").orEmpty(),
        description = getString("description").orEmpty(),
        categories = barCategoriesFrom(categoryKeys),
        weeklyHours = (get("hours") as? List<*>)?.filterIsInstance<String>().orEmpty(),
        rating = getDouble("rating") ?: 0.0,
        reviewCount = getLong("rating_count")?.toInt() ?: 0,
    )
}

private fun DocumentSnapshot.toBarSocials(): BarSocials? {
    val links = (get("socials") as? Map<*, *>)
        ?.mapNotNull { (key, value) -> if (key is String && value is String) key to value else null }
        ?.toMap()
    if (links.isNullOrEmpty()) return null
    return BarSocials(barId = id, barName = getString("name").orEmpty(), links = links)
}

private fun DocumentSnapshot.toLiveDeal(): LiveDeal? {
    val barId = getString("bar_id") ?: return null
    val title = getString("title") ?: return null
    return LiveDeal(
        id = id,
        barId = barId,
        barName = getString("bar_name").orEmpty(),
        title = title,
        description = getString("description").orEmpty(),
        days = (get("days") as? List<*>)?.filterIsInstance<String>().orEmpty(),
        startTime = getString("start_time"),
        endTime = getString("end_time"),
        price = getDouble("price"),
        sourceUrl = getString("source_url").orEmpty(),
        updatedAt = getString("updated_at").orEmpty(),
    )
}