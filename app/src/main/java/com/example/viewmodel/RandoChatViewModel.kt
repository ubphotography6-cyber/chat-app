package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AdminRecord
import com.example.data.AppConstants
import com.example.data.ChatFilter
import com.example.data.ChatMessage
import com.example.data.ChatThread
import com.example.data.RandoChatRepository
import com.example.data.SafetyReport
import com.example.data.UiState
import com.example.data.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class RandoChatViewModel(
    private val repository: RandoChatRepository,
    val currentUserId: String,
    private val displayNameHint: String?,
    val userEmail: String? = null,
    val isEmailVerified: Boolean = false,
) : ViewModel() {

    val isAdmin: Boolean = isEmailVerified &&
        userEmail.equals(AppConstants.PRIMARY_ADMIN_EMAIL, ignoreCase = true)

    private val _selectedFilter = MutableStateFlow(ChatFilter.ALL)
    val selectedFilter: StateFlow<ChatFilter> = _selectedFilter.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _activeChatId = MutableStateFlow<String?>(null)
    val activeChatId: StateFlow<String?> = _activeChatId.asStateFlow()

    private val _isSearchingQueue = MutableStateFlow(false)
    val isSearchingQueue: StateFlow<Boolean> = _isSearchingQueue.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _matchedChatEvent = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val matchedChatEvent: SharedFlow<String> = _matchedChatEvent.asSharedFlow()

    private var queueJob: Job? = null

    val profileState: StateFlow<UiState<UserProfile?>> = repository.observeProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Profile stream error", root)
            emit(UiState.Error(root.message ?: "Failed to load profile"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading,
        )

    val chatsState: StateFlow<UiState<List<ChatThread>>> = repository.observeChats(currentUserId)
        .map<List<ChatThread>, UiState<List<ChatThread>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Chats stream error", root)
            emit(UiState.Error(root.message ?: "Failed to load chats"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading,
        )

    val activeMessagesState: StateFlow<UiState<List<ChatMessage>>> = _activeChatId
        .flatMapLatest { chatId ->
            if (chatId.isNullOrBlank()) {
                flowOf<UiState<List<ChatMessage>>>(UiState.Success(emptyList()))
            } else {
                repository.observeMessages(currentUserId, chatId)
                    .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val root = firestoreError ?: error
                        Log.w(TAG, "Messages stream error", root)
                        emit(UiState.Error(root.message ?: "Failed to load messages"))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading,
        )

    val safetyReportsState: StateFlow<UiState<List<SafetyReport>>> =
        if (!isAdmin) {
            MutableStateFlow<UiState<List<SafetyReport>>>(UiState.Success(emptyList())).asStateFlow()
        } else {
            repository.observeSafetyReports(currentUserId)
                .map<List<SafetyReport>, UiState<List<SafetyReport>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    emit(UiState.Error((firestoreError ?: error).message ?: "Failed to load reports"))
                }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                    initialValue = UiState.Loading,
                )
        }

    val allUsersState: StateFlow<UiState<List<UserProfile>>> =
        if (!isAdmin) {
            MutableStateFlow<UiState<List<UserProfile>>>(UiState.Success(emptyList())).asStateFlow()
        } else {
            repository.observeAllUsers(currentUserId)
                .map<List<UserProfile>, UiState<List<UserProfile>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    emit(UiState.Error((firestoreError ?: error).message ?: "Failed to load users"))
                }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                    initialValue = UiState.Loading,
                )
        }

    val adminRecordsState: StateFlow<UiState<List<AdminRecord>>> =
        if (!isAdmin) {
            MutableStateFlow<UiState<List<AdminRecord>>>(UiState.Success(emptyList())).asStateFlow()
        } else {
            repository.observeAdminRecords(currentUserId)
                .map<List<AdminRecord>, UiState<List<AdminRecord>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    emit(UiState.Error((firestoreError ?: error).message ?: "Failed to load admins"))
                }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                    initialValue = UiState.Loading,
                )
        }

    init {
        viewModelScope.launch {
            repository.ensureUserInitialized(currentUserId, displayNameHint)
                .onFailure { _events.tryEmit("Unable to initialize workspace: ${it.localizedMessage ?: "error"}") }
        }
    }

    fun selectFilter(filter: ChatFilter) {
        _selectedFilter.value = filter
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun openChat(chatId: String) {
        _activeChatId.value = chatId
        viewModelScope.launch {
            repository.markChatRead(currentUserId, chatId)
        }
    }

    fun closeChat() {
        _activeChatId.value = null
    }

    fun updateLookingFor(gender: String, minAge: Long, maxAge: Long) {
        viewModelScope.launch {
            repository.updateLookingFor(currentUserId, gender, minAge, maxAge)
                .onFailure { _events.tryEmit("Could not save preferences") }
        }
    }

    fun startQueueSearch(gender: String, minAge: Long, maxAge: Long) {
        queueJob?.cancel()
        _isSearchingQueue.value = true
        queueJob = viewModelScope.launch {
            delay(2100L)
            val result = repository.createMatchFromQueue(currentUserId, gender, minAge, maxAge)
            _isSearchingQueue.value = false
            result.onSuccess { newChatId ->
                _events.tryEmit("Matched! Say hello.")
                _matchedChatEvent.tryEmit(newChatId)
            }.onFailure {
                _events.tryEmit("Matchmaking failed. Please try again.")
            }
        }
    }

    fun cancelQueueSearch() {
        queueJob?.cancel()
        queueJob = null
        _isSearchingQueue.value = false
    }

    fun toggleFavorite(chat: ChatThread) {
        viewModelScope.launch {
            val next = !chat.favorited
            repository.toggleFavorite(currentUserId, chat.id, next)
                .onSuccess {
                    _events.tryEmit(if (next) "Added ${chat.peerName} to Favorites" else "Removed from Favorites")
                }
                .onFailure { _events.tryEmit("Could not update favorite") }
        }
    }

    fun setBlocked(chatId: String, peerName: String, blocked: Boolean) {
        viewModelScope.launch {
            repository.setBlocked(currentUserId, chatId, blocked)
                .onSuccess {
                    _events.tryEmit(if (blocked) "$peerName blocked" else "$peerName unblocked")
                }
                .onFailure { _events.tryEmit("Could not update block status") }
        }
    }

    fun updateChatWallpaper(chatId: String, wallpaperKey: String) {
        viewModelScope.launch {
            repository.updateChatWallpaper(currentUserId, chatId, wallpaperKey)
                .onSuccess { _events.tryEmit("Wallpaper updated") }
                .onFailure { _events.tryEmit("Could not update wallpaper") }
        }
    }

    fun sendTextMessage(
        chatId: String,
        senderName: String,
        text: String,
        replyTo: ChatMessage?,
    ) {
        if (text.isBlank()) return
        viewModelScope.launch {
            repository.sendMessage(
                userId = currentUserId,
                chatId = chatId,
                senderName = senderName,
                text = text,
                messageType = "text",
                replyToId = replyTo?.id.orEmpty(),
                replySender = replyTo?.senderName.orEmpty(),
                replyText = replyTo?.let {
                    if (it.messageType == "audio") "Voice message (00:${it.audioDurationSec.toString().padStart(2, '0')})"
                    else it.text
                }.orEmpty(),
            ).onFailure { _events.tryEmit("Failed to send message") }
        }
    }

    fun sendVoiceMessage(chatId: String, senderName: String, durationSec: Long) {
        viewModelScope.launch {
            repository.sendMessage(
                userId = currentUserId,
                chatId = chatId,
                senderName = senderName,
                text = "Voice message",
                messageType = "audio",
                audioDurationSec = durationSec.coerceIn(1L, 59L),
            ).onFailure { _events.tryEmit("Failed to send voice note") }
        }
    }

    fun sendPhotoMessage(chatId: String, senderName: String, photoUrls: List<String>) {
        if (photoUrls.isEmpty()) return
        viewModelScope.launch {
            repository.sendMessage(
                userId = currentUserId,
                chatId = chatId,
                senderName = senderName,
                text = "$senderName sent photos",
                messageType = "photos",
                photoUrls = photoUrls,
                photosConsented = true,
            ).onFailure { _events.tryEmit("Failed to send photo") }
        }
    }

    fun respondToPhotoConsent(chatId: String, messageId: String, accept: Boolean) {
        viewModelScope.launch {
            repository.updatePhotoConsent(
                userId = currentUserId,
                chatId = chatId,
                messageId = messageId,
                consented = accept,
                dismissed = !accept,
            ).onFailure { _events.tryEmit("Could not update photo preference") }
        }
    }

    fun clearChat(chatId: String) {
        viewModelScope.launch {
            repository.clearChat(currentUserId, chatId)
                .onSuccess { _events.tryEmit("Chat cleared") }
                .onFailure { _events.tryEmit("Failed to clear chat") }
        }
    }

    fun deleteChat(chatId: String, onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.deleteChat(currentUserId, chatId)
                .onSuccess {
                    _events.tryEmit("Chat deleted")
                    onDeleted()
                }
                .onFailure { _events.tryEmit("Failed to delete chat") }
        }
    }

    fun submitReport(chatId: String, peerName: String, reason: String, details: String) {
        viewModelScope.launch {
            repository.submitReport(currentUserId, chatId, peerName, reason, details)
                .onSuccess { _events.tryEmit("Report submitted. Thank you for keeping RandoChat safe.") }
                .onFailure { _events.tryEmit("Could not submit report") }
        }
    }

    fun saveProfile(
        nickname: String,
        age: Long,
        gender: String,
        intent: String,
        zodiac: String,
        bio: String,
        interests: List<String>,
        avatarUrl: String,
        onSaved: () -> Unit,
    ) {
        viewModelScope.launch {
            repository.updateProfile(
                userId = currentUserId,
                nickname = nickname,
                age = age,
                gender = gender,
                intent = intent,
                zodiac = zodiac,
                bio = bio,
                interests = interests,
                avatarUrl = avatarUrl,
            ).onSuccess {
                _events.tryEmit("Profile saved")
                onSaved()
            }.onFailure { _events.tryEmit("Failed to save profile") }
        }
    }

    fun updateSettings(
        darkTheme: Boolean? = null,
        wallpaperKey: String? = null,
        readReceiptsEnabled: Boolean? = null,
        photoConsentRequired: Boolean? = null,
    ) {
        viewModelScope.launch {
            repository.updateSettings(
                userId = currentUserId,
                darkTheme = darkTheme,
                wallpaperKey = wallpaperKey,
                readReceiptsEnabled = readReceiptsEnabled,
                photoConsentRequired = photoConsentRequired,
            ).onFailure { _events.tryEmit("Could not update settings") }
        }
    }

    fun updateSafetyReportStatus(reportId: String, status: String) {
        if (!isAdmin) return
        viewModelScope.launch {
            repository.updateSafetyReportStatus(reportId, status)
                .onSuccess { _events.tryEmit("Report marked $status") }
                .onFailure { _events.tryEmit("Failed to update report") }
        }
    }

    fun deleteSafetyReport(reportId: String) {
        if (!isAdmin) return
        viewModelScope.launch {
            repository.deleteSafetyReport(reportId)
                .onSuccess { _events.tryEmit("Report removed") }
                .onFailure { _events.tryEmit("Failed to remove report") }
        }
    }

    fun addAdmin(uid: String, email: String) {
        if (!isAdmin) return
        viewModelScope.launch {
            repository.addAdminRecord(uid, email)
                .onSuccess { _events.tryEmit("Admin added") }
                .onFailure { _events.tryEmit(it.message ?: "Failed to add admin") }
        }
    }

    fun removeAdmin(uid: String) {
        if (!isAdmin) return
        viewModelScope.launch {
            repository.removeAdminRecord(uid)
                .onSuccess { _events.tryEmit("Admin removed") }
                .onFailure { _events.tryEmit("Failed to remove admin") }
        }
    }

    override fun onCleared() {
        super.onCleared()
        queueJob?.cancel()
    }

    companion object {
        private const val TAG = "RandoChatVM"
        private const val STOP_TIMEOUT_MS = 5000L
    }
}
