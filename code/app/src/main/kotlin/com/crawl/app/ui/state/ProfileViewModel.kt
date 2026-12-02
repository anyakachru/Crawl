package com.crawl.app.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.crawl.app.data.AuthRepository
import com.crawl.app.data.MockData
import com.crawl.app.data.UserRepository
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ProfileUiState(
    val displayName: String = "",
    val username: String = "",
    val email: String = "",
    val avatarUri: String? = null,
    val isAnonymous: Boolean = true,
    val isLoggedIn: Boolean = false,
    val showAccountSheet: Boolean = false,
    val showAboutSheet: Boolean = false,
    val showAccessibilitySheet: Boolean = false,
    val showAuthDialog: Boolean = false
)

class ProfileViewModel(
    private val authRepository: AuthRepository = AuthRepository(),
    private val userRepository: UserRepository = UserRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            authRepository.authState.collect { firebaseUser ->
                updateStateFromUser(firebaseUser)
            }
        }
    }

    private fun updateStateFromUser(user: FirebaseUser?) {
        val mockUser = MockData.currentUser
        val activeDisplayName = user?.displayName?.ifBlank { null } ?: mockUser.displayName
        val activeEmail = user?.email ?: if (user?.isAnonymous == true) "Guest User" else "${mockUser.username.removePrefix("@")}@wisc.edu"
        val activeUsername = if (user != null && !user.isAnonymous && user.email != null) {
            "@" + user.email?.substringBefore("@").orEmpty()
        } else {
            mockUser.username
        }

        _uiState.value = _uiState.value.copy(
            displayName = activeDisplayName,
            username = activeUsername,
            email = activeEmail,
            isAnonymous = user?.isAnonymous ?: true,
            isLoggedIn = user != null
        )
    }

    fun updateProfile(newDisplayName: String, newUsername: String, newEmail: String, newAvatarUri: String?) {
        _uiState.value = _uiState.value.copy(
            displayName = newDisplayName,
            username = newUsername,
            email = newEmail,
            avatarUri = newAvatarUri,
            showAccountSheet = false
        )

        val currentUser = authRepository.currentUser
        if (currentUser != null && !currentUser.isAnonymous) {
            userRepository.saveUserProfile(
                uid = currentUser.uid,
                displayName = newDisplayName,
                username = newUsername,
                email = newEmail
            )
        }
    }

    fun showAccountSheet() {
        _uiState.value = _uiState.value.copy(showAccountSheet = true)
    }

    fun hideAccountSheet() {
        _uiState.value = _uiState.value.copy(showAccountSheet = false)
    }

    fun showAboutSheet() {
        _uiState.value = _uiState.value.copy(showAboutSheet = true)
    }

    fun hideAboutSheet() {
        _uiState.value = _uiState.value.copy(showAboutSheet = false)
    }

    fun showAccessibilitySheet() {
        _uiState.value = _uiState.value.copy(showAccessibilitySheet = true)
    }

    fun hideAccessibilitySheet() {
        _uiState.value = _uiState.value.copy(showAccessibilitySheet = false)
    }

    fun showAuthDialog() {
        _uiState.value = _uiState.value.copy(showAuthDialog = true)
    }

    fun hideAuthDialog() {
        _uiState.value = _uiState.value.copy(showAuthDialog = false)
    }

    fun signOut() {
        authRepository.signOut()
        _uiState.value = _uiState.value.copy(showAccountSheet = false)
    }
}
