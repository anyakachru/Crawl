package com.crawl.app.ui.state

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import com.crawl.app.data.Crawl
import com.crawl.app.data.MockData
import com.crawl.app.data.Review
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class HomeUiState(
    val isHeroDismissed: Boolean = false,
    val trendingCrawls: List<Crawl> = MockData.trendingCrawls(),
    val feedReviews: List<Review> = MockData.reviews,
    val showAddFriendsDialog: Boolean = false,
    val showCreatePostDialog: Boolean = false
)

class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _uiState = MutableStateFlow(
        HomeUiState(isHeroDismissed = prefs.getBoolean(KEY_HERO_DISMISSED, false))
    )
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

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
