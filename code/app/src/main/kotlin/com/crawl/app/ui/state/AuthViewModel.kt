package com.crawl.app.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.crawl.app.data.AuthRepository
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class AuthViewModel(
    private val repository: AuthRepository = AuthRepository()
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

            result.onSuccess {
                onSuccess()
            }.onFailure { e ->
                _errorMessage.value = e.localizedMessage ?: "Failed to sign in."
            }
        }
    }

    fun signUp(email: String, pass: String, displayName: String? = null, onSuccess: () -> Unit = {}) {
        if (email.isBlank() || pass.isBlank()) {
            _errorMessage.value = "Email and password cannot be empty."
            return
        }
        if (pass.length < 6) {
            _errorMessage.value = "Password must be at least 6 characters."
            return
        }

        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            val result = repository.signUp(email, pass, displayName)
            _isLoading.value = false

            result.onSuccess {
                onSuccess()
            }.onFailure { e ->
                _errorMessage.value = e.localizedMessage ?: "Failed to create account."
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
