package com.crawl.app.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/**
 * Handles persistence for user-specific data (favorites, profile settings)
 * under the Firestore collection "users/{uid}".
 */
class UserRepository(
    private val db: FirebaseFirestore = runCatching { Firebase.firestore }.getOrElse {
        Log.w(TAG, "Firestore not available; using default instance", it)
        FirebaseFirestore.getInstance()
    }
) {

    /** Real-time flow of a user's favorite bar IDs from users/{uid}. */
    fun observeFavorites(uid: String): Flow<Set<String>> = callbackFlow {
        if (uid.isBlank()) {
            Log.d(TAG, "observeFavorites called with blank uid")
            trySend(emptySet())
            awaitClose {}
            return@callbackFlow
        }

        Log.d(TAG, "Attaching observeFavorites listener for uid=$uid")
        val docRef = db.collection("users").document(uid)
        val registration = docRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.w(TAG, "Error observing favorites for user $uid: ${error.message}", error)
                return@addSnapshotListener
            }
            if (snapshot != null && snapshot.exists()) {
                val list = (snapshot.get("favoriteBarIds") as? List<*>)
                    ?.filterIsInstance<String>()
                    .orEmpty()
                Log.d(TAG, "observeFavorites snapshot received for uid=$uid: $list")
                trySend(list.toSet())
            } else {
                Log.d(TAG, "observeFavorites snapshot exists=false for uid=$uid")
                trySend(emptySet())
            }
        }
        awaitClose { registration.remove() }
    }

    /** Toggles a bar in the user's favoriteBarIds array atomically using arrayUnion / arrayRemove. */
    fun toggleFavorite(
        uid: String,
        barId: String,
        isCurrentlyFavorite: Boolean,
        onSuccess: () -> Unit = {},
        onFailure: (Exception) -> Unit = {}
    ) {
        if (uid.isBlank() || barId.isBlank()) {
            Log.w(TAG, "toggleFavorite skipped due to blank uid ($uid) or barId ($barId)")
            return
        }
        Log.d(TAG, "toggleFavorite writing to users/$uid for barId=$barId, isCurrentlyFavorite=$isCurrentlyFavorite")
        val docRef = db.collection("users").document(uid)
        try {
            val update = if (isCurrentlyFavorite) {
                mapOf(
                    "favoriteBarIds" to FieldValue.arrayRemove(barId),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            } else {
                mapOf(
                    "favoriteBarIds" to FieldValue.arrayUnion(barId),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            docRef.set(update, SetOptions.merge())
                .addOnSuccessListener {
                    Log.d(TAG, "toggleFavorite SUCCESS for uid=$uid, barId=$barId")
                    onSuccess()
                }
                .addOnFailureListener { e ->
                    Log.e(TAG, "toggleFavorite FAILURE for uid=$uid, barId=$barId", e)
                    onFailure(e)
                }
        } catch (e: Exception) {
            Log.e(TAG, "toggleFavorite EXCEPTION for uid=$uid, barId=$barId", e)
            onFailure(e)
        }
    }

    private companion object {
        const val TAG = "UserRepository"
    }
}
