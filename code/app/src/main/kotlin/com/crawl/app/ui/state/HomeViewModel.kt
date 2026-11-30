package com.crawl.app.ui.state

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.crawl.app.data.Crawl
import com.crawl.app.data.MockData
import com.crawl.app.data.Review
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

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
    val showCreatePostDialog: Boolean = false
)

class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _isPlanBannerDismissed = MutableStateFlow(prefs.getBoolean(KEY_HERO_DISMISSED, false))
    private val _isBuildBannerDismissed = MutableStateFlow(prefs.getBoolean(KEY_BUILD_BANNER_DISMISSED, false))
    private val _showAddFriendsDialog = MutableStateFlow(false)
    private val _showCreatePostDialog = MutableStateFlow(false)

    val uiState: StateFlow<HomeUiState> = combine(
        _isPlanBannerDismissed,
        _isBuildBannerDismissed,
        SharedFeedStore.reviews,
        _showAddFriendsDialog,
        _showCreatePostDialog
    ) { planDismissed, buildDismissed, reviews, addFriends, createPost ->
        HomeUiState(
            isPlanBannerDismissed = planDismissed,
            isBuildBannerDismissed = buildDismissed,
            trendingCrawls = MockData.trendingCrawls(),
            feedReviews = reviews,
            showAddFriendsDialog = addFriends,
            showCreatePostDialog = createPost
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

    /** X on the "Where's the night taking you?" page. */
    fun dismissPlanBanner() {
        prefs.edit().putBoolean(KEY_HERO_DISMISSED, true).apply()
        _uiState.value = _uiState.value.copy(isPlanBannerDismissed = true)
    }

    /** X on the "Let Crawl build your crawl" page. */
    fun dismissBuildBanner() {
        prefs.edit().putBoolean(KEY_BUILD_BANNER_DISMISSED, true).apply()
        _uiState.value = _uiState.value.copy(isBuildBannerDismissed = true)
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