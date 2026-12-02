package com.crawl.app.ui.state

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.crawl.app.data.Crawl
import com.crawl.app.data.InAppNotification
import com.crawl.app.data.MockData
import com.crawl.app.data.Review
import com.crawl.app.data.UserRepository
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

object SharedFeedStore {
    private val _reviews = MutableStateFlow(MockData.reviews)
    val reviews: StateFlow<List<Review>> = _reviews.asStateFlow()

    fun addReview(review: Review) {
        _reviews.value = listOf(review) + _reviews.value
    }
}

data class HomeUiState(
    // The two banner pages are dismissed separately: X on one page keeps the other.
    val isPlanBannerDismissed: Boolean = false,
    val isBuildBannerDismissed: Boolean = false,
    val trendingCrawls: List<Crawl> = MockData.trendingCrawls(),
    val feedReviews: List<Review> = emptyList(),
    val showAddFriendsDialog: Boolean = false,
    val showCreatePostDialog: Boolean = false,
    val showNotificationsDialog: Boolean = false,
    val notifications: List<InAppNotification> = emptyList()
)

class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val userRepository = UserRepository()
    private val auth = FirebaseAuth.getInstance()
    private var notifJob: Job? = null

    private val _isPlanBannerDismissed = MutableStateFlow(prefs.getBoolean(KEY_HERO_DISMISSED, false))
    private val _isBuildBannerDismissed = MutableStateFlow(prefs.getBoolean(KEY_BUILD_BANNER_DISMISSED, false))
    private val _showAddFriendsDialog = MutableStateFlow(false)
    private val _showCreatePostDialog = MutableStateFlow(false)
    private val _showNotificationsDialog = MutableStateFlow(false)
    private val _notifications = MutableStateFlow<List<InAppNotification>>(emptyList())

    val uiState: StateFlow<HomeUiState> = combine(
        _isPlanBannerDismissed,
        _isBuildBannerDismissed,
        SharedFeedStore.reviews,
        _showAddFriendsDialog,
        _showCreatePostDialog,
        _showNotificationsDialog,
        _notifications
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        HomeUiState(
            isPlanBannerDismissed = values[0] as Boolean,
            isBuildBannerDismissed = values[1] as Boolean,
            trendingCrawls = MockData.trendingCrawls(),
            feedReviews = values[2] as List<Review>,
            showAddFriendsDialog = values[3] as Boolean,
            showCreatePostDialog = values[4] as Boolean,
            showNotificationsDialog = values[5] as Boolean,
            notifications = values[6] as List<InAppNotification>
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HomeUiState(
            isPlanBannerDismissed = prefs.getBoolean(KEY_HERO_DISMISSED, false),
            isBuildBannerDismissed = prefs.getBoolean(KEY_BUILD_BANNER_DISMISSED, false),
            feedReviews = SharedFeedStore.reviews.value
        )
    )

    init {
        startObservingNotifications()
        auth.addAuthStateListener { startObservingNotifications() }
    }

    private fun startObservingNotifications() {
        val uid = auth.currentUser?.uid.orEmpty()
        notifJob?.cancel()
        if (uid.isBlank()) {
            _notifications.value = emptyList()
            return
        }
        notifJob = viewModelScope.launch {
            userRepository.observeNotifications(uid).collect { list ->
                _notifications.value = list
            }
        }
    }

    fun showNotificationsDialog() {
        _showNotificationsDialog.value = true
    }

    fun hideNotificationsDialog() {
        _showNotificationsDialog.value = false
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
        _notifications.value
            .filter { !it.read }
            .forEach { userRepository.markNotificationRead(uid, it.id) }
    }

    /** X on the "Where's the night taking you?" page. */
    fun dismissPlanBanner() {
        prefs.edit().putBoolean(KEY_HERO_DISMISSED, true).apply()
        _isPlanBannerDismissed.value = true
    }

    /** X on the "Let Crawl build your crawl" page. */
    fun dismissBuildBanner() {
        prefs.edit().putBoolean(KEY_BUILD_BANNER_DISMISSED, true).apply()
        _isBuildBannerDismissed.value = true
    }

    fun showAddFriendsDialog() {
        _showAddFriendsDialog.value = true
    }

    fun hideAddFriendsDialog() {
        _showAddFriendsDialog.value = false
    }

    fun showCreatePostDialog() {
        _showCreatePostDialog.value = true
    }

    fun hideCreatePostDialog() {
        _showCreatePostDialog.value = false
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
        SharedFeedStore.addReview(newReview)
        hideCreatePostDialog()
    }

    companion object {
        private const val PREFS_NAME = "crawl_prefs"
        private const val KEY_HERO_DISMISSED = "hero_dismissed" // the Plan a Crawl page
        private const val KEY_BUILD_BANNER_DISMISSED = "build_banner_dismissed"
    }
}