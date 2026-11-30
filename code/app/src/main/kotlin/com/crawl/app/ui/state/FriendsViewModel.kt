package com.crawl.app.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.crawl.app.data.AuthRepository
import com.crawl.app.data.UserProfile
import com.crawl.app.data.UserRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class FriendsViewModel(
    private val userRepository: UserRepository = UserRepository(),
    private val authRepository: AuthRepository = AuthRepository()
) : ViewModel() {

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _searchResults = MutableStateFlow<List<UserProfile>>(emptyList())
    val searchResults: StateFlow<List<UserProfile>> = _searchResults.asStateFlow()

    private val _friends = MutableStateFlow<List<UserProfile>>(emptyList())
    val friends: StateFlow<List<UserProfile>> = _friends.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private var searchJob: Job? = null
    private var friendsJob: Job? = null

    val currentUid: String
        get() = authRepository.currentUser?.uid.orEmpty()

    init {
        observeFriendsList()
    }

    fun observeFriendsList() {
        val uid = currentUid
        if (uid.isBlank()) return
        friendsJob?.cancel()
        friendsJob = viewModelScope.launch {
            userRepository.observeFriends(uid).collect { friendList ->
                _friends.value = friendList
            }
        }
    }

    fun onQueryChange(newQuery: String) {
        _query.value = newQuery
        searchJob?.cancel()

        if (newQuery.isBlank()) {
            _searchResults.value = emptyList()
            _isLoading.value = false
            return
        }

        searchJob = viewModelScope.launch {
            _isLoading.value = true
            userRepository.searchUsers(newQuery, currentUid).collect { results ->
                _searchResults.value = results
                _isLoading.value = false
            }
        }
    }

    fun addFriend(friendUid: String) {
        val uid = currentUid
        if (uid.isBlank() || friendUid.isBlank()) return
        val currentName = authRepository.currentUser?.displayName.orEmpty().ifBlank { "A Crawl user" }
        userRepository.addFriend(
            currentUid = uid,
            friendUid = friendUid,
            currentDisplayName = currentName,
            onSuccess = {
                observeFriendsList()
            }
        )
    }

    fun removeFriend(friendUid: String) {
        val uid = currentUid
        if (uid.isBlank() || friendUid.isBlank()) return
        userRepository.removeFriend(
            currentUid = uid,
            friendUid = friendUid,
            onSuccess = {
                observeFriendsList()
            }
        )
    }
}

