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

data class LoginUiState(
    val isSignUp: Boolean = false,
    val email: String = "",
    val password: String = "",
    val displayName: String = "",
    val passwordVisible: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

class LoginViewModel(
    private val authRepository: AuthRepository = AuthRepository(),
    private val userRepository: UserRepository = UserRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun setSignUp(isSignUp: Boolean) {
        _uiState.update { it.copy(isSignUp = isSignUp, errorMessage = null) }
    }

    fun setEmail(email: String) {
        _uiState.update { it.copy(email = email) }
    }

    fun setPassword(password: String) {
        _uiState.update { it.copy(password = password) }
    }

    fun setDisplayName(displayName: String) {
        _uiState.update { it.copy(displayName = displayName) }
    }

    fun togglePasswordVisible() {
        _uiState.update { it.copy(passwordVisible = !it.passwordVisible) }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun validatePassword(pass: String): String? {
        if (pass.length < 8) return "Password must be at least 8 characters long."
        if (!pass.any { it.isUpperCase() }) return "Password must contain at least one uppercase letter (A-Z)."
        if (!pass.any { it.isLowerCase() }) return "Password must contain at least one lowercase letter (a-z)."
        if (!pass.any { it.isDigit() }) return "Password must contain at least one number (0-9)."
        if (!pass.any { !it.isLetterOrDigit() }) return "Password must contain at least one special character (!@#$%^&*)."
        return null
    }

    fun signIn(onSuccess: () -> Unit) {
        val state = _uiState.value
        if (state.email.isBlank() || state.password.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Email and password cannot be empty.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = authRepository.signIn(state.email, state.password)
            _uiState.update { it.copy(isLoading = false) }

            result.onSuccess { user ->
                userRepository.saveUserProfile(
                    uid = user.uid,
                    displayName = user.displayName.orEmpty(),
                    username = "@" + user.email?.substringBefore("@").orEmpty(),
                    email = user.email.orEmpty()
                )
                onSuccess()
            }.onFailure { e ->
                _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "Failed to sign in.") }
            }
        }
    }

    fun signUp(onSuccess: () -> Unit) {
        val state = _uiState.value
        if (state.email.isBlank() || state.password.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Email and password cannot be empty.") }
            return
        }
        val passError = validatePassword(state.password)
        if (passError != null) {
            _uiState.update { it.copy(errorMessage = passError) }
            return
        }

        val requestedUsername = "@" + state.email.trim().substringBefore("@")

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }

            userRepository.checkUsernameAvailable(requestedUsername) { isAvailable ->
                if (!isAvailable) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = "Username $requestedUsername is already registered by another account."
                        )
                    }
                    return@checkUsernameAvailable
                }

                viewModelScope.launch {
                    val result = authRepository.signUp(state.email, state.password, state.displayName.ifBlank { null })
                    _uiState.update { it.copy(isLoading = false) }

                    result.onSuccess { user ->
                        userRepository.saveUserProfile(
                            uid = user.uid,
                            displayName = state.displayName.ifBlank { user.displayName.orEmpty() },
                            username = requestedUsername,
                            email = user.email.orEmpty()
                        )
                        onSuccess()
                    }.onFailure { e ->
                        _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "Failed to create account.") }
                    }
                }
            }
        }
    }

    fun signInAnonymously(onSuccess: () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = authRepository.signInAnonymously()
            _uiState.update { it.copy(isLoading = false) }

            result.onSuccess {
                onSuccess()
            }.onFailure { e ->
                _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "Guest login failed.") }
            }
        }
    }
}
