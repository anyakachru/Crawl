package com.crawl.app.ui.state

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.crawl.app.data.BarSocials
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

    private val repository = createRepository()

    val liveDeals: StateFlow<List<LiveDeal>> =
        (repository?.observeDeals() ?: flowOf(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Social links for bars, shown on a bar's page when it has no deals. */
    val barSocials: StateFlow<List<BarSocials>> =
        (repository?.observeSocials() ?: flowOf(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private fun createRepository(): LiveDealsRepository? =
        try {
            LiveDealsRepository()
        } catch (e: IllegalStateException) {
            Log.w("DealsViewModel", "Firebase not configured; using mock deals", e)
            null
        }
}