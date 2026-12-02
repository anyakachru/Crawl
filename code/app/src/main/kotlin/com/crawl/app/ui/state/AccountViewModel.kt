package com.crawl.app.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.crawl.app.data.AuthRepository
import com.crawl.app.data.UserRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AccountUiState(
    val displayName: String = "",
    val username: String = "",
    val email: String = "",
    val avatarUri: String? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

class AccountViewModel(
    private val authRepository: AuthRepository = AuthRepository(),
    private val userRepository: UserRepository = UserRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(AccountUiState())
    val uiState: StateFlow<AccountUiState> = _uiState.asStateFlow()

    fun initUserData(displayName: String, username: String, email: String, avatarUri: String?) {
        _uiState.update {
            it.copy(
                displayName = displayName,
                username = username,
                email = email,
                avatarUri = avatarUri
            )
        }
    }

    fun setDisplayName(name: String) {
        _uiState.update { it.copy(displayName = name) }
    }

    fun setUsername(username: String) {
        _uiState.update { it.copy(username = username) }
    }

    fun setEmail(email: String) {
        _uiState.update { it.copy(email = email) }
    }

    fun setAvatarUri(uri: String?) {
        _uiState.update { it.copy(avatarUri = uri) }
    }

    fun saveChanges(onSuccess: () -> Unit) {
        val state = _uiState.value
        val uid = authRepository.currentUser?.uid ?: return
        if (state.displayName.isBlank() || state.username.isBlank() || state.email.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Fields cannot be empty.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            userRepository.saveUserProfile(
                uid = uid,
                displayName = state.displayName,
                username = state.username,
                email = state.email,
                onSuccess = {
                    _uiState.update { it.copy(isLoading = false) }
                    onSuccess()
                },
                onFailure = { e ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "Failed to save profile.") }
                }
            )
        }
    }

    fun logOut(onLogOut: () -> Unit) {
        authRepository.signOut()
        onLogOut()
    }
}
