package com.crawl.app.ui.state

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.crawl.app.data.AuthRepository
import com.crawl.app.data.Crawl
import com.crawl.app.data.CrawlMemoriesRepository
import com.crawl.app.data.CrawlRepository
import com.crawl.app.data.CrawlStop
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter

// Generated with assistance of Gemini agent.

class CrawlViewModel(
    private val crawlRepository: CrawlRepository = CrawlRepository(),
    private val authRepository: AuthRepository = AuthRepository(),
    private val crawlMemoriesRepository: CrawlMemoriesRepository = CrawlMemoriesRepository()
) : ViewModel() {

    private val _savedCrawls = MutableStateFlow<List<Crawl>>(emptyList())
    val savedCrawls: StateFlow<List<Crawl>> = _savedCrawls.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _crawlMemories = MutableStateFlow<List<File>>(emptyList())
    val crawlMemories: StateFlow<List<File>> = _crawlMemories.asStateFlow()

    private var crawlsJob: Job? = null
    private var activeMemoriesCrawlId: String? = null

    init {
        observeUserCrawls()
    }

    private fun observeUserCrawls() {
        viewModelScope.launch {
            authRepository.authState.collect { user ->
                crawlsJob?.cancel()
                val uid = user?.uid
                if (!uid.isNullOrBlank()) {
                    crawlsJob = viewModelScope.launch {
                        crawlRepository.observeUserCrawls(uid).collect { firestoreCrawls ->
                            _savedCrawls.value = firestoreCrawls
                        }
                    }
                } else {
                    _savedCrawls.value = emptyList()
                    _crawlMemories.value = emptyList()
                    activeMemoriesCrawlId = null
                }
            }
        }
    }

    fun loadMemories(context: Context, crawlId: String) {
        val uid = authRepository.currentUser?.uid
        if (uid.isNullOrBlank() || crawlId.isBlank()) {
            _crawlMemories.value = emptyList()
            activeMemoriesCrawlId = null
            return
        }
        activeMemoriesCrawlId = crawlId
        viewModelScope.launch {
            val photos = crawlMemoriesRepository.getPhotos(context, uid, crawlId)
            if (activeMemoriesCrawlId == crawlId) {
                _crawlMemories.value = photos
            }
        }
    }

    fun saveMemoryPhoto(
        context: Context,
        crawlId: String,
        tempUri: Uri,
        onResult: (Boolean) -> Unit
    ) {
        val uid = authRepository.currentUser?.uid
        if (uid.isNullOrBlank() || crawlId.isBlank()) {
            onResult(false)
            return
        }
        viewModelScope.launch {
            val result = crawlMemoriesRepository.savePhoto(context, uid, crawlId, tempUri)
            val success = result.isSuccess
            if (success) {
                loadMemories(context, crawlId)
            }
            onResult(success)
        }
    }

    fun clearMemories() {
        _crawlMemories.value = emptyList()
        activeMemoriesCrawlId = null
    }

    fun saveCrawl(name: String, barIds: List<String>, existingCrawlId: String? = null, onSuccess: () -> Unit = {}) {
        val uid = authRepository.currentUser?.uid ?: return

        val dateText = LocalDate.now().format(DateTimeFormatter.ofPattern("EEE, MMM d"))
        val stops = barIds.mapIndexed { index, barId ->
            CrawlStop(
                barId = barId,
                order = index + 1,
                arrivalTime = "",
                estimatedStayMinutes = 45,
                estimatedCost = 10
            )
        }

        val crawl = Crawl(
            id = existingCrawlId.orEmpty(),
            name = name,
            createdByUserId = uid,
            date = dateText,
            stops = stops
        )

        viewModelScope.launch {
            _isLoading.value = true
            crawlRepository.saveCrawl(uid, crawl)
            _isLoading.value = false
            onSuccess()
        }
    }

    fun deleteCrawl(context: Context, crawlId: String) {
        val uid = authRepository.currentUser?.uid ?: return
        viewModelScope.launch {
            crawlRepository.deleteCrawl(uid, crawlId)
            crawlMemoriesRepository.deleteCrawlMemories(context, uid, crawlId)
            if (activeMemoriesCrawlId == crawlId) {
                clearMemories()
            }
        }
    }
}
