package com.crawl.app.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/**
 * Data structure for crowd reports in Firestore collection "crowd_reports".
 */
data class LiveCrowdReport(
    val barId: String,
    val userId: String,
    val level: CrowdLevel,
    val waitMinutes: Int,
    val timestamp: Long,
)

/**
 * Handles persistence and real-time observation of crowd reports.
 */
class CrowdRepository(
    private val db: FirebaseFirestore = runCatching { Firebase.firestore }.getOrElse {
        Log.w(TAG, "Firestore not available; using default instance", it)
        FirebaseFirestore.getInstance()
    }
) {

    /** Submits a new crowd report document to "crowd_reports". */
    fun submitReport(barId: String, level: CrowdLevel, waitMinutes: Int, userId: String) {
        if (barId.isBlank()) return
        try {
            val data = hashMapOf(
                "bar_id" to barId,
                "user_id" to userId,
                "level" to level.name,
                "wait_minutes" to waitMinutes,
                "timestamp" to FieldValue.serverTimestamp()
            )
            db.collection("crowd_reports").add(data)
                .addOnFailureListener { e ->
                    Log.w(TAG, "Failed to submit crowd report for $barId", e)
                }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to submit crowd report for $barId", e)
        }
    }

    /**
     * Real-time flow of the latest crowd override per barId.
     * Evaluates timestamps safely to pick the most recent report per bar.
     */
    fun observeLatestCrowdReports(): Flow<Map<String, Pair<CrowdLevel, Int>>> = callbackFlow {
        val registration = db.collection("crowd_reports").addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.w(TAG, "Error observing crowd reports", error)
                return@addSnapshotListener
            }
            if (snapshot == null) {
                trySend(emptyMap())
                return@addSnapshotListener
            }

            val reportsByBar = mutableMapOf<String, MutableList<LiveCrowdReport>>()

            for (doc in snapshot.documents) {
                val barId = doc.getString("bar_id") ?: continue
                val levelStr = doc.getString("level") ?: continue
                val level = runCatching { CrowdLevel.valueOf(levelStr) }.getOrNull() ?: continue
                val wait = doc.getLong("wait_minutes")?.toInt() ?: 0
                val userId = doc.getString("user_id").orEmpty()
                val timestamp = doc.getTimestamp("timestamp")?.toDate()?.time
                    ?: doc.getLong("timestamp")
                    ?: 0L

                val report = LiveCrowdReport(barId, userId, level, wait, timestamp)
                reportsByBar.getOrPut(barId) { mutableListOf() }.add(report)
            }

            val latestOverrides = mutableMapOf<String, Pair<CrowdLevel, Int>>()
            for ((barId, reports) in reportsByBar) {
                val latest = reports.maxByOrNull { it.timestamp } ?: continue
                latestOverrides[barId] = Pair(latest.level, latest.waitMinutes)
            }

            trySend(latestOverrides)
        }

        awaitClose { registration.remove() }
    }

    private companion object {
        const val TAG = "CrowdRepository"
    }
}
