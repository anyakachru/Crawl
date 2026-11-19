package com.crawl.app.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.auth.userProfileChangeRequest
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * Data layer for Firebase Authentication.
 * Exposes the active FirebaseUser and handles sign-up, sign-in, and sign-out.
 */
class AuthRepository(
    private val auth: FirebaseAuth = runCatching { Firebase.auth }.getOrElse {
        Log.w("AuthRepository", "Firebase Auth could not be initialized; using mock/null auth", it)
        FirebaseAuth.getInstance()
    },
    private val userRepository: UserRepository = UserRepository()
) {
    val currentUser: FirebaseUser?
        get() = runCatching { auth.currentUser }.getOrNull()

    val isLoggedIn: Boolean
        get() = currentUser != null

    /** Real-time flow of the logged-in user state. */
    val authState: Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            val user = firebaseAuth.currentUser
            if (user != null && !user.isAnonymous) {
                val email = user.email.orEmpty()
                val displayName = user.displayName ?: email.substringBefore("@")
                val username = "@${email.substringBefore("@")}"
                userRepository.saveUserProfile(
                    uid = user.uid,
                    displayName = displayName,
                    username = username,
                    email = email
                )
            }
            trySend(user)
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    suspend fun signIn(email: String, password: String): Result<FirebaseUser> = runCatching {
        val result = auth.signInWithEmailAndPassword(email.trim(), password).await()
        val user = result.user ?: error("Sign in succeeded but returned null user")
        val cleanEmail = user.email.orEmpty()
        val name = user.displayName ?: cleanEmail.substringBefore("@")
        userRepository.saveUserProfile(
            uid = user.uid,
            displayName = name,
            username = "@${cleanEmail.substringBefore("@")}",
            email = cleanEmail
        )
        user
    }

    suspend fun signUp(email: String, password: String, displayName: String? = null): Result<FirebaseUser> = runCatching {
        val result = auth.createUserWithEmailAndPassword(email.trim(), password).await()
        val user = result.user ?: error("Sign up succeeded but returned null user")

        val finalName = displayName?.trim()?.ifBlank { null } ?: email.substringBefore("@")
        val profileUpdates = userProfileChangeRequest {
            this.displayName = finalName
        }
        user.updateProfile(profileUpdates).await()

        userRepository.saveUserProfile(
            uid = user.uid,
            displayName = finalName,
            username = "@${email.trim().substringBefore("@")}",
            email = email.trim()
        )
        user
    }

    suspend fun signInAnonymously(): Result<FirebaseUser> = runCatching {
        val result = auth.signInAnonymously().await()
        result.user ?: error("Anonymous sign in returned null user")
    }

    fun signOut() {
        runCatching { auth.signOut() }
    }
}
