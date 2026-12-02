package com.crawl.app.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.crawl.app.data.AuthRepository
import com.crawl.app.data.InAppNotification
import com.crawl.app.data.UserRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class NotificationViewModel(
    private val userRepository: UserRepository = UserRepository(),
    private val authRepository: AuthRepository = AuthRepository()
) : ViewModel() {

    private val _notifications = MutableStateFlow<List<InAppNotification>>(emptyList())
    val notifications: StateFlow<List<InAppNotification>> = _notifications.asStateFlow()

    private var notificationsJob: Job? = null

    val currentUid: String
        get() = authRepository.currentUser?.uid.orEmpty()

    init {
        observeNotifications()
    }

    fun observeNotifications() {
        val uid = currentUid
        if (uid.isBlank()) return
        notificationsJob?.cancel()
        notificationsJob = viewModelScope.launch {
            userRepository.observeNotifications(uid).collect { list ->
                _notifications.value = list
            }
        }
    }

    fun sendCrawlInvitation(friendUid: String, crawlTitle: String, crawlId: String = "") {
        val uid = currentUid
        val senderName = authRepository.currentUser?.displayName.orEmpty().ifBlank { "A friend" }
        userRepository.sendCrawlInvitation(
            friendUid = friendUid,
            currentUid = uid,
            senderName = senderName,
            crawlTitle = crawlTitle,
            crawlId = crawlId
        )
    }

    fun acceptCrawlInvitation(notification: InAppNotification) {
        val uid = currentUid
        val acceptorName = authRepository.currentUser?.displayName.orEmpty().ifBlank { "A user" }
        userRepository.acceptCrawlInvitation(
            notification = notification,
            currentUid = uid,
            acceptorName = acceptorName
        )
    }
}
