package com.crawl.app.ui.state

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.crawl.app.data.LiveDeal
import com.crawl.app.data.LiveDealsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn

/**
 * Live deals from Firestore for every screen.
 * If Firebase isn't set up (no google-services.json), this quietly provides an
 * empty list, and screens fall back to MockData deals instead of crashing.
 */
class DealsViewModel : ViewModel() {

    val liveDeals: StateFlow<List<LiveDeal>> =
        (createRepository()?.observeDeals() ?: flowOf(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private fun createRepository(): LiveDealsRepository? =
        try {
            LiveDealsRepository()
        } catch (e: IllegalStateException) {
            Log.w("DealsViewModel", "Firebase not configured; using mock deals", e)
            null
        }
}