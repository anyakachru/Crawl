package com.crawl.app.ui.state

import androidx.lifecycle.ViewModel
import com.cs407.crawl.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class AboutCrawlUiState(
    val appName: String = "Crawl",
    val versionName: String = BuildConfig.VERSION_NAME,
    val description: String = "Crawl is an app made to bring the Wisconsin bar crawl scene to your phone. See which Madison bars are busy, how long the lines are, and what deals are running tonight, all in one place.",
    val goal: String = "Crawl's goal is to help students spend less time deciding where to go and more time enjoying the night, by putting live crowd levels, deals, and a shared crawl plan in one place.",
    val teamMembers: List<String> = listOf(
        "Amrita Sundaram",
        "Anya Kachru",
        "Arnav Garg",
        "Kamron Williams",
        "Nishka Shah"
    ),
    val logoClickCount: Int = 0,
    val showEasterEgg: Boolean = false
)

class AboutCrawlViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(AboutCrawlUiState())
    val uiState: StateFlow<AboutCrawlUiState> = _uiState.asStateFlow()

    fun onLogoClicked() {
        _uiState.update { state ->
            val newCount = state.logoClickCount + 1
            state.copy(
                logoClickCount = newCount,
                showEasterEgg = newCount >= 5
            )
        }
    }

    fun dismissEasterEgg() {
        _uiState.update { it.copy(showEasterEgg = false) }
    }
}
