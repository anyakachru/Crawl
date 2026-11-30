package com.crawl.app.ui.state

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.crawl.app.data.Crawl
import com.crawl.app.data.MockData
import com.crawl.app.data.Review
import com.crawl.app.data.InAppNotification
import com.crawl.app.data.UserRepository
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class HomeUiState(
    val isHeroDismissed: Boolean = false,
    val trendingCrawls: List<Crawl> = MockData.trendingCrawls(),
    val feedReviews: List<Review> = MockData.reviews,
    val showAddFriendsDialog: Boolean = false,
    val showCreatePostDialog: Boolean = false,
    val showNotificationsDialog: Boolean = false,
    val notifications: List<InAppNotification> = emptyList(),
)

class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val userRepository = UserRepository()
    private val auth = FirebaseAuth.getInstance()
    private var notifJob: Job? = null

    private val _uiState = MutableStateFlow(
        HomeUiState(isHeroDismissed = prefs.getBoolean(KEY_HERO_DISMISSED, false))
    )
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        startObservingNotifications()
        auth.addAuthStateListener { startObservingNotifications() }
    }

    private fun startObservingNotifications() {
        val uid = auth.currentUser?.uid.orEmpty()
        notifJob?.cancel()
        if (uid.isBlank()) {
            _uiState.value = _uiState.value.copy(notifications = emptyList())
            return
        }
        notifJob = viewModelScope.launch {
            userRepository.observeNotifications(uid).collect { list ->
                _uiState.value = _uiState.value.copy(notifications = list)
            }
        }
    }

    fun showNotificationsDialog() {
        _uiState.value = _uiState.value.copy(showNotificationsDialog = true)
    }

    fun hideNotificationsDialog() {
        _uiState.value = _uiState.value.copy(showNotificationsDialog = false)
    }

    fun markNotificationRead(notificationId: String) {
        val uid = auth.currentUser?.uid.orEmpty()
        if (uid.isNotBlank() && notificationId.isNotBlank()) {
            userRepository.markNotificationRead(uid, notificationId)
        }
    }

    fun markAllNotificationsRead() {
        val uid = auth.currentUser?.uid.orEmpty()
        if (uid.isBlank()) return
        _uiState.value.notifications
            .filter { !it.read }
            .forEach { userRepository.markNotificationRead(uid, it.id) }
    }

    fun dismissHeroBanner() {
        prefs.edit().putBoolean(KEY_HERO_DISMISSED, true).apply()
        _uiState.value = _uiState.value.copy(isHeroDismissed = true)
    }

    fun showAddFriendsDialog() {
        _uiState.value = _uiState.value.copy(showAddFriendsDialog = true)
    }

    fun hideAddFriendsDialog() {
        _uiState.value = _uiState.value.copy(showAddFriendsDialog = false)
    }

    fun showCreatePostDialog() {
        _uiState.value = _uiState.value.copy(showCreatePostDialog = true)
    }

    fun hideCreatePostDialog() {
        _uiState.value = _uiState.value.copy(showCreatePostDialog = false)
    }

    fun createPost(text: String, photoUrl: String?) {
        val newReview = Review(
            id = "r_${System.currentTimeMillis()}",
            barId = "kk",
            userId = MockData.currentUser.id,
            rating = 5,
            text = text,
            postedAgo = "Just now",
            photoUrl = photoUrl
        )
        val currentReviews = _uiState.value.feedReviews
        _uiState.value = _uiState.value.copy(
            feedReviews = listOf(newReview) + currentReviews,
            showCreatePostDialog = false
        )
    }

    companion object {
        private const val PREFS_NAME = "crawl_prefs"
        private const val KEY_HERO_DISMISSED = "hero_dismissed"
    }
}
