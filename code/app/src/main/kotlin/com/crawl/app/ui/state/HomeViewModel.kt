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
//
object SharedFeedStore {
    private val _reviews = MutableStateFlow(MockData.reviews)
    val reviews: StateFlow<List<Review>> = _reviews.asStateFlow()

    fun addReview(review: Review) {
        _reviews.value = listOf(review) + _reviews.value
    }
}

data class HomeUiState(
    val isHeroDismissed: Boolean = false,
    val trendingCrawls: List<Crawl> = MockData.trendingCrawls(),
    val feedReviews: List<Review> = emptyList(),
    val showAddFriendsDialog: Boolean = false,
    val showCreatePostDialog: Boolean = false
)

class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _isHeroDismissed = MutableStateFlow(prefs.getBoolean(KEY_HERO_DISMISSED, false))
    private val _showAddFriendsDialog = MutableStateFlow(false)
    private val _showCreatePostDialog = MutableStateFlow(false)

    val uiState: StateFlow<HomeUiState> = combine(
        _isHeroDismissed,
        SharedFeedStore.reviews,
        _showAddFriendsDialog,
        _showCreatePostDialog
    ) { heroDismissed, reviews, addFriends, createPost ->
        HomeUiState(
            isHeroDismissed = heroDismissed,
            trendingCrawls = MockData.trendingCrawls(),
            feedReviews = reviews,
            showAddFriendsDialog = addFriends,
            showCreatePostDialog = createPost
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HomeUiState(
            isHeroDismissed = prefs.getBoolean(KEY_HERO_DISMISSED, false),
            feedReviews = SharedFeedStore.reviews.value
        )
    )

    fun dismissHeroBanner() {
        prefs.edit().putBoolean(KEY_HERO_DISMISSED, true).apply()
        _isHeroDismissed.value = true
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
        private const val KEY_HERO_DISMISSED = "hero_dismissed"
    }
}
