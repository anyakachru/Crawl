package com.crawl.app.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * Data repository for saving and retrieving user crawls in Cloud Firestore.
 * Crawls are stored under users/{userId}/crawls/{crawlId}.
 */
class CrawlRepository(
    private val db: FirebaseFirestore = runCatching { Firebase.firestore }.getOrElse {
        Log.w("CrawlRepository", "Firestore not available; using default instance", it)
        FirebaseFirestore.getInstance()
    }
) {
    /** Real-time stream of saved crawls for the specified user */
    fun observeUserCrawls(userId: String): Flow<List<Crawl>> = callbackFlow {
        if (userId.isBlank()) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }

        val listener = db.collection("users")
            .document(userId)
            .collection("crawls")
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) {
                    Log.w("CrawlRepository", "Error observing user crawls for $userId", error)
                    return@addSnapshotListener
                }

                val crawls = snapshot.documents.mapNotNull { doc ->
                    try {
                        doc.toObject(Crawl::class.java)?.copy(id = doc.id)
                    } catch (e: Exception) {
                        Log.w("CrawlRepository", "Failed to deserialize crawl ${doc.id}", e)
                        null
                    }
                }
                trySend(crawls)
            }

        awaitClose { listener.remove() }
    }

    /** Save or update a crawl in Firestore */
    suspend fun saveCrawl(userId: String, crawl: Crawl): Result<Unit> = runCatching {
        if (userId.isBlank()) return@runCatching
        val docId = crawl.id.ifBlank {
            db.collection("users").document(userId).collection("crawls").document().id
        }
        val crawlToSave = crawl.copy(id = docId, createdByUserId = userId)
        db.collection("users")
            .document(userId)
            .collection("crawls")
            .document(docId)
            .set(crawlToSave)
            .await()
    }

    /** Delete a crawl from Firestore */
    suspend fun deleteCrawl(userId: String, crawlId: String): Result<Unit> = runCatching {
        if (userId.isBlank() || crawlId.isBlank()) return@runCatching
        db.collection("users")
            .document(userId)
            .collection("crawls")
            .document(crawlId)
            .delete()
            .await()
    }
}
