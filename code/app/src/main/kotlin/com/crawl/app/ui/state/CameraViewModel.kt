package com.crawl.app.ui.state

import androidx.lifecycle.ViewModel
import com.crawl.app.data.MockData
import com.crawl.app.data.Review

class CameraViewModel : ViewModel() {

    fun addPhotoPost(photoUrl: String, caption: String) {
        val newReview = Review(
            id = "r_${System.currentTimeMillis()}",
            barId = "kk",
            userId = MockData.currentUser.id,
            rating = 5,
            text = caption,
            postedAgo = "Just now",
            photoUrl = photoUrl
        )
        SharedFeedStore.addReview(newReview)
    }
}
