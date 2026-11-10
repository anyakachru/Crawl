package com.crawl.app.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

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

    private companion object {
        const val TAG = "LiveDealsRepository"
    }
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