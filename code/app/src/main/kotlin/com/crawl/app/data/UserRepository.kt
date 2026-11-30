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
 * Handles persistence for user-specific data (favorites, profile settings, friends)
 * under the Firestore collection "users/{uid}".
 */
class UserRepository(
    private val db: FirebaseFirestore = runCatching { Firebase.firestore }.getOrElse {
        Log.w(TAG, "Firestore not available; using default instance", it)
        FirebaseFirestore.getInstance()
    }
) {

    /** Saves or updates user profile info in Firestore users/{uid}. */
    fun saveUserProfile(
        uid: String,
        displayName: String,
        username: String,
        email: String,
        onSuccess: () -> Unit = {},
        onFailure: (Exception) -> Unit = {}
    ) {
        if (uid.isBlank()) return
        val cleanName = displayName.ifBlank { email.substringBefore("@") }
        val cleanUsername = username.ifBlank { "@${email.substringBefore("@")}" }
        val searchKey = "$cleanName $cleanUsername $email".lowercase().trim()

        val userDoc = mapOf(
            "id" to uid,
            "uid" to uid,
            "displayName" to cleanName,
            "username" to cleanUsername,
            "email" to email,
            "searchKey" to searchKey,
            "updatedAt" to FieldValue.serverTimestamp()
        )

        db.collection("users").document(uid)
            .set(userDoc, SetOptions.merge())
            .addOnSuccessListener {
                Log.d(TAG, "saveUserProfile SUCCESS for uid=$uid")
                onSuccess()
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "saveUserProfile FAILURE for uid=$uid", e)
                onFailure(e)
            }
    }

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

    /** Searches Firestore users collection for matching display name, username, or email. */
    fun searchUsers(query: String, currentUid: String): Flow<List<UserProfile>> = callbackFlow {
        val q = query.trim().lowercase()
        if (q.isBlank()) {
            trySend(emptyList())
            awaitClose {}
            return@callbackFlow
        }

        val registration = db.collection("users")
            .orderBy("searchKey")
            .startAt(q)
            .endAt(q + "\uf8ff")
            .limit(20)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(TAG, "Error searching users for query '$q': ${error.message}", error)
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val results = snapshot.documents.mapNotNull { doc ->
                        val uid = doc.getString("id") ?: doc.getString("uid") ?: doc.id
                        if (uid == currentUid) return@mapNotNull null
                        val displayName = doc.getString("displayName").orEmpty()
                        val username = doc.getString("username").orEmpty()
                        val email = doc.getString("email").orEmpty()
                        val searchKey = doc.getString("searchKey").orEmpty()
                        val friendIds = (doc.get("friendIds") as? List<*>)?.filterIsInstance<String>().orEmpty()
                        UserProfile(
                            id = uid,
                            displayName = displayName.ifBlank { email.substringBefore("@") },
                            username = username.ifBlank { "@${email.substringBefore("@")}" },
                            email = email,
                            searchKey = searchKey,
                            friendIds = friendIds
                        )
                    }
                    trySend(results)
                } else {
                    trySend(emptyList())
                }
            }
        awaitClose { registration.remove() }
    }

    /** Observes real-time friend list details for a given user. */
    fun observeFriends(uid: String): Flow<List<UserProfile>> = callbackFlow {
        if (uid.isBlank()) {
            trySend(emptyList())
            awaitClose {}
            return@callbackFlow
        }

        val userDocRef = db.collection("users").document(uid)
        val registration = userDocRef.addSnapshotListener { snapshot, error ->
            if (error != null || snapshot == null || !snapshot.exists()) {
                trySend(emptyList())
                return@addSnapshotListener
            }
            val friendIds = (snapshot.get("friendIds") as? List<*>)?.filterIsInstance<String>().orEmpty()
            if (friendIds.isEmpty()) {
                trySend(emptyList())
                return@addSnapshotListener
            }

            db.collection("users")
                .whereIn("id", friendIds.take(30))
                .get()
                .addOnSuccessListener { friendSnapshots ->
                    val friends = friendSnapshots.documents.map { doc ->
                        val fUid = doc.getString("id") ?: doc.getString("uid") ?: doc.id
                        val displayName = doc.getString("displayName").orEmpty()
                        val username = doc.getString("username").orEmpty()
                        val email = doc.getString("email").orEmpty()
                        val searchKey = doc.getString("searchKey").orEmpty()
                        val fFriendIds = (doc.get("friendIds") as? List<*>)?.filterIsInstance<String>().orEmpty()
                        UserProfile(
                            id = fUid,
                            displayName = displayName.ifBlank { email.substringBefore("@") },
                            username = username.ifBlank { "@${email.substringBefore("@")}" },
                            email = email,
                            searchKey = searchKey,
                            friendIds = fFriendIds
                        )
                    }
                    trySend(friends)
                }
                .addOnFailureListener {
                    trySend(emptyList())
                }
        }
        awaitClose { registration.remove() }
    }

    /** Adds a friend UID to the user's friendIds array in Firestore and sends a notification. */
    fun addFriend(
        currentUid: String,
        friendUid: String,
        currentDisplayName: String = "A user",
        onSuccess: () -> Unit = {},
        onFailure: (Exception) -> Unit = {}
    ) {
        if (currentUid.isBlank() || friendUid.isBlank()) return
        db.collection("users").document(currentUid)
            .set(mapOf("friendIds" to FieldValue.arrayUnion(friendUid)), SetOptions.merge())
            .addOnSuccessListener {
                // Write notification document to friend's notifications in Firestore
                val notification = mapOf(
                    "type" to "FRIEND_ADDED",
                    "fromUserId" to currentUid,
                    "title" to "New Friend",
                    "message" to "$currentDisplayName added you as a friend!",
                    "timestamp" to FieldValue.serverTimestamp(),
                    "read" to false
                )
                db.collection("users").document(friendUid)
                    .collection("notifications")
                    .add(notification)

                onSuccess()
            }
            .addOnFailureListener { e -> onFailure(e) }
    }

    /** Checks if a username is already taken by another user in Firestore. */
    fun checkUsernameAvailable(username: String, callback: (Boolean) -> Unit) {
        val clean = username.trim().lowercase()
        if (clean.isBlank()) {
            callback(true)
            return
        }
        db.collection("users")
            .whereEqualTo("username", clean)
            .limit(1)
            .get()
            .addOnSuccessListener { snapshot ->
                callback(snapshot.isEmpty)
            }
            .addOnFailureListener {
                callback(true)
            }
    }

    /** Removes a friend UID from the user's friendIds array in Firestore. */
    fun removeFriend(
        currentUid: String,
        friendUid: String,
        onSuccess: () -> Unit = {},
        onFailure: (Exception) -> Unit = {}
    ) {
        if (currentUid.isBlank() || friendUid.isBlank()) return
        db.collection("users").document(currentUid)
            .set(mapOf("friendIds" to FieldValue.arrayRemove(friendUid)), SetOptions.merge())
            .addOnSuccessListener { onSuccess() }
            .addOnFailureListener { e -> onFailure(e) }
    }

    private companion object {
        const val TAG = "UserRepository"
    }
}
