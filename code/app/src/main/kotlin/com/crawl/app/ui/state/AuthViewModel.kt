package com.crawl.app.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.crawl.app.data.AuthRepository
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

import com.crawl.app.data.UserRepository

class AuthViewModel(
    private val repository: AuthRepository = AuthRepository(),
    private val userRepository: UserRepository = UserRepository()
) : ViewModel() {

    private val _currentUser = MutableStateFlow<FirebaseUser?>(repository.currentUser)
    val currentUser: StateFlow<FirebaseUser?> = _currentUser.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    val isLoggedIn: Boolean
        get() = _currentUser.value != null

    init {
        viewModelScope.launch {
            repository.authState.collect { user ->
                _currentUser.value = user
            }
        }
    }

    fun signIn(email: String, pass: String, onSuccess: () -> Unit = {}) {
        if (email.isBlank() || pass.isBlank()) {
            _errorMessage.value = "Email and password cannot be empty."
            return
        }

        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            val result = repository.signIn(email, pass)
            _isLoading.value = false

            result.onSuccess { user ->
                userRepository.saveUserProfile(
                    uid = user.uid,
                    displayName = user.displayName.orEmpty(),
                    username = "@" + user.email?.substringBefore("@").orEmpty(),
                    email = user.email.orEmpty()
                )
                onSuccess()
            }.onFailure { e ->
                _errorMessage.value = e.localizedMessage ?: "Failed to sign in."
            }
        }
    }

    fun validatePassword(pass: String): String? {
        if (pass.length < 8) return "Password must be at least 8 characters long."
        if (!pass.any { it.isUpperCase() }) return "Password must contain at least one uppercase letter (A-Z)."
        if (!pass.any { it.isLowerCase() }) return "Password must contain at least one lowercase letter (a-z)."
        if (!pass.any { it.isDigit() }) return "Password must contain at least one number (0-9)."
        if (!pass.any { !it.isLetterOrDigit() }) return "Password must contain at least one special character (!@#$%^&*)."
        return null
    }

    fun signUp(email: String, pass: String, displayName: String? = null, onSuccess: () -> Unit = {}) {
        if (email.isBlank() || pass.isBlank()) {
            _errorMessage.value = "Email and password cannot be empty."
            return
        }
        val passError = validatePassword(pass)
        if (passError != null) {
            _errorMessage.value = passError
            return
        }

        val requestedUsername = "@" + email.trim().substringBefore("@")

        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null

            userRepository.checkUsernameAvailable(requestedUsername) { isAvailable ->
                if (!isAvailable) {
                    _isLoading.value = false
                    _errorMessage.value = "Username $requestedUsername is already registered by another account."
                    return@checkUsernameAvailable
                }

                viewModelScope.launch {
                    val result = repository.signUp(email, pass, displayName)
                    _isLoading.value = false

                    result.onSuccess { user ->
                        userRepository.saveUserProfile(
                            uid = user.uid,
                            displayName = displayName.orEmpty(),
                            username = requestedUsername,
                            email = user.email.orEmpty()
                        )
                        onSuccess()
                    }.onFailure { e ->
                        _errorMessage.value = e.localizedMessage ?: "Failed to create account."
                    }
                }
            }
        }
    }

    fun signInAnonymously(onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            val result = repository.signInAnonymously()
            _isLoading.value = false

            result.onSuccess {
                onSuccess()
            }.onFailure { e ->
                _errorMessage.value = e.localizedMessage ?: "Guest login failed."
            }
        }
    }

    fun signOut() {
        repository.signOut()
        _currentUser.value = null
    }

    fun clearError() {
        _errorMessage.value = null
    }
}
