package com.crawl.app.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.util.Date

/*
 * PresenceRepository.kt
 *
 * Firestore side of automatic check-ins (logic is in BarPresence.kt).
 *
 * Collection "bar_presence", one document per user (the id is their uid):
 *     { bar_id: "kk", last_seen: <server time> }
 * A user can only be at one bar, so checking in somewhere new just overwrites
 * their document, and leaving deletes it. No coordinates are stored.
 */
class PresenceRepository(
    private val db: FirebaseFirestore = runCatching { Firebase.firestore }.getOrElse {
        Log.w(TAG, "Firestore not available; using default instance", it)
        FirebaseFirestore.getInstance()
    }
) {
    private val collection get() = db.collection(COLLECTION)

    fun checkIn(userId: String, barId: String) {
        if (userId.isBlank() || barId.isBlank()) return
        collection.document(userId)
            .set(mapOf("bar_id" to barId, "last_seen" to FieldValue.serverTimestamp()))
            .addOnFailureListener { Log.w(TAG, "Check-in at $barId failed", it) }
    }

    fun checkOut(userId: String) {
        if (userId.isBlank()) return
        collection.document(userId).delete()
            .addOnFailureListener { Log.w(TAG, "Check-out failed", it) }
    }

    /**
     * Every recent check-in as (barId, lastSeenMillis). Old ones are skipped by
     * the query; ones that go stale while we're listening are dropped by
     * headcountsByBar().
     */
    fun observeCheckIns(): Flow<List<Pair<String, Long>>> = callbackFlow {
        val since = Timestamp(Date(System.currentTimeMillis() - PRESENCE_EXPIRES_MS))
        val registration = collection
            .whereGreaterThan("last_seen", since)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(TAG, "Error observing check-ins", error)
                    return@addSnapshotListener
                }
                val checkIns = snapshot?.documents.orEmpty().mapNotNull { doc ->
                    val barId = doc.getString("bar_id") ?: return@mapNotNull null
                    // Our own write shows up before the server has stamped it, so use the estimate.
                    val lastSeen = doc.getTimestamp("last_seen", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: return@mapNotNull null
                    barId to lastSeen.toDate().time
                }
                trySend(checkIns)
            }
        awaitClose { registration.remove() }
    }

    private companion object {
        const val TAG = "PresenceRepository"
        const val COLLECTION = "bar_presence"
    }
}
