package com.example.ui

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppSettings
import com.example.data.AuthRepository
import com.example.data.BlockedUser
import com.example.data.CallLogEntry
import com.example.data.CallSession
import com.example.data.ChatMessage
import com.example.data.ChatThread
import com.example.data.ContactItem
import com.example.data.NexoraRepository
import com.example.data.PrivateUser
import com.example.data.PublicProfile
import com.example.data.SettingsDataStore
import com.example.data.UiState
import com.example.data.friendlyErrorMessage
import com.example.notifications.CallNotificationManager
import com.example.webrtc.ActiveCallUiState
import com.example.webrtc.WebRtcCallManager
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class NexoraViewModel(
    val currentUserId: String,
    private val repository: NexoraRepository,
    private val authRepository: AuthRepository,
    private val settingsStore: SettingsDataStore,
    private val webRtcCallManager: WebRtcCallManager,
    private val notificationManager: CallNotificationManager,
) : ViewModel() {

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _searchResults = MutableStateFlow<UiState<List<PublicProfile>>>(UiState.Success(emptyList()))
    val searchResults: StateFlow<UiState<List<PublicProfile>>> = _searchResults.asStateFlow()

    private val _activeIncomingSession = MutableStateFlow<CallSession?>(null)
    val activeIncomingSession: StateFlow<CallSession?> = _activeIncomingSession.asStateFlow()

    val callState: StateFlow<ActiveCallUiState> = webRtcCallManager.callState

    val settings: StateFlow<AppSettings> = settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AppSettings())

    val privateUser: StateFlow<PrivateUser?> = repository.observePrivateUser(currentUserId)
        .catch { e -> handleStreamError(e, "privateUser") }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val publicProfile: StateFlow<PublicProfile?> = repository.observePublicProfile(currentUserId)
        .catch { e -> handleStreamError(e, "publicProfile") }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val chatsState: StateFlow<UiState<List<ChatThread>>> = repository.observeChats(currentUserId)
        .toUiState("chats")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val contactsState: StateFlow<UiState<List<ContactItem>>> = repository.observeContacts(currentUserId)
        .toUiState("contacts")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val blockedUsers: StateFlow<List<BlockedUser>> = repository.observeBlockedUsers(currentUserId)
        .catch { e -> handleStreamError(e, "blocked") }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val callLogsState: StateFlow<UiState<List<CallLogEntry>>> = repository.observeCallLogs(currentUserId)
        .toUiState("callLogs")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val cacheStats: StateFlow<Pair<Int, Int>> = combine(
        repository.cachedChatCount,
        repository.cachedMessageCount,
    ) { chats, msgs -> chats to msgs }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0 to 0)

    val totalUnreadCount: StateFlow<Int> = chatsState.map { state ->
        if (state is UiState.Success) state.data.sumOf { it.unreadCount(currentUserId) } else 0
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)

    private val notifiedCallIds = mutableSetOf<String>()
    private val lastChatPreviewMap = mutableMapOf<String, String>()

    init {
        viewModelScope.launch {
            repository.setOnlineStatus(currentUserId, true)
        }
        viewModelScope.launch {
            repository.observeIncomingCalls(currentUserId)
                .catch { e -> handleStreamError(e, "incomingCalls") }
                .collect { sessions ->
                    val latest = sessions.firstOrNull()
                    if (latest != null) {
                        _activeIncomingSession.value = latest
                        if (notifiedCallIds.add(latest.id)) {
                            notificationManager.showIncomingCallNotification(
                                callId = latest.id,
                                callerName = latest.callerName.ifBlank { "Nexora User" },
                                isVideo = latest.callType == "video",
                                settings = settings.value,
                            )
                        }
                        webRtcCallManager.showIncomingCall(latest, currentUserId)
                    } else {
                        _activeIncomingSession.value?.let { old ->
                            notificationManager.cancelCallNotification(old.id)
                        }
                        _activeIncomingSession.value = null
                    }
                }
        }
        viewModelScope.launch {
            chatsState.collect { state ->
                if (state is UiState.Success) {
                    state.data.forEach { thread ->
                        val prev = lastChatPreviewMap[thread.id]
                        val curr = thread.lastMessageText
                        if (prev != null && curr != prev &&
                            thread.lastMessageSenderId != currentUserId &&
                            curr.isNotBlank() &&
                            !thread.mutedFor(currentUserId)
                        ) {
                            notificationManager.showMessageNotification(
                                chatId = thread.id,
                                senderName = thread.peerName(currentUserId),
                                messageText = curr,
                                settings = settings.value,
                            )
                        }
                        lastChatPreviewMap[thread.id] = curr
                    }
                }
            }
        }
        searchUsers("")
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    private fun postStatus(msg: String) {
        _statusMessage.value = msg
    }

    // ---------------- Profile & Account ----------------

    fun updateProfile(displayName: String, about: String, photoUrl: String? = null) {
        viewModelScope.launch {
            repository.updateProfile(displayName, about, photoUrl)
                .onSuccess { postStatus("Profile updated.") }
                .onFailure { postStatus(friendlyErrorMessage(it)) }
        }
    }

    fun changeUsername(newUsername: String) {
        val currentUsername = publicProfile.value?.username.orEmpty()
        viewModelScope.launch {
            repository.changeUsername(newUsername, currentUsername)
                .onSuccess { postStatus("Username updated to @$it") }
                .onFailure { postStatus(friendlyErrorMessage(it)) }
        }
    }

    fun updateSettings(syncPrivacy: Boolean = false, transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch {
            settingsStore.update(transform)
            if (syncPrivacy) {
                repository.syncPrivacyToPublicProfile(transform(settings.value))
            }
        }
    }

    fun signOut(context: Context) {
        viewModelScope.launch {
            webRtcCallManager.cleanupMediaAndSignaling()
            authRepository.signOut(context)
        }
    }

    fun switchAccount(context: Context) {
        viewModelScope.launch {
            webRtcCallManager.cleanupMediaAndSignaling()
            authRepository.switchGoogleAccount(context)
                .onFailure { postStatus(friendlyErrorMessage(it)) }
        }
    }

    fun deleteAccount(context: Context) {
        viewModelScope.launch {
            webRtcCallManager.cleanupMediaAndSignaling()
            authRepository.deleteCurrentAccount(context)
                .onSuccess { postStatus("Account deleted.") }
                .onFailure { postStatus(friendlyErrorMessage(it, "Please sign in again before deleting your account.")) }
        }
    }

    // ---------------- Discovery & Contacts ----------------

    fun searchUsers(query: String) {
        viewModelScope.launch {
            _searchResults.value = UiState.Loading
            repository.searchUsersByUsername(query)
                .onSuccess { _searchResults.value = UiState.Success(it) }
                .onFailure { _searchResults.value = UiState.Error(friendlyErrorMessage(it)) }
        }
    }

    fun addContact(profile: PublicProfile) {
        viewModelScope.launch {
            repository.addContact(profile)
                .onSuccess { postStatus("Added ${profile.displayName} to contacts.") }
                .onFailure { postStatus(friendlyErrorMessage(it)) }
        }
    }

    fun removeContact(contactUid: String, name: String) {
        viewModelScope.launch {
            repository.removeContact(contactUid)
                .onSuccess { postStatus("Removed $name from contacts.") }
                .onFailure { postStatus(friendlyErrorMessage(it)) }
        }
    }

    fun blockUser(targetUid: String, name: String, username: String) {
        viewModelScope.launch {
            repository.blockUser(targetUid, name, username)
                .onSuccess { postStatus("$name has been blocked.") }
                .onFailure { postStatus(friendlyErrorMessage(it)) }
        }
    }

    fun unblockUser(targetUid: String, name: String) {
        viewModelScope.launch {
            repository.unblockUser(targetUid)
                .onSuccess { postStatus("$name unblocked.") }
                .onFailure { postStatus(friendlyErrorMessage(it)) }
        }
    }

    fun reportUser(targetUid: String, reason: String) {
        viewModelScope.launch {
            repository.reportUser(targetUid, reason)
                .onSuccess { postStatus("Report submitted. Thank you for helping keep Nexora safe.") }
                .onFailure { postStatus(friendlyErrorMessage(it)) }
        }
    }

    fun sendFeedback(category: String, message: String) {
        viewModelScope.launch {
            repository.sendFeedback(category, message, "1.0.0")
                .onSuccess { postStatus("Feedback sent. Thank you!") }
                .onFailure { postStatus(friendlyErrorMessage(it)) }
        }
    }

    // ---------------- Chats & Messaging ----------------

    fun openChatWith(peer: PublicProfile, onReady: (String) -> Unit) {
        val me = publicProfile.value ?: return
        viewModelScope.launch {
            repository.ensureChatExists(me, peer)
                .onSuccess { chatId -> onReady(chatId) }
                .onFailure { postStatus(friendlyErrorMessage(it)) }
        }
    }

    fun observeChat(chatId: String): Flow<ChatThread?> =
        repository.observeChat(chatId, currentUserId)
            .catch { e -> handleStreamError(e, "chat_$chatId") }

    fun observeMessages(chatId: String, limit: Long): Flow<UiState<List<ChatMessage>>> =
        repository.observeMessages(chatId, currentUserId, limit)
            .toUiState("messages_$chatId")

    fun observePeerProfile(peerUid: String): Flow<PublicProfile?> =
        repository.observePublicProfile(peerUid)
            .catch { e -> handleStreamError(e, "peer_$peerUid") }

    fun sendTextMessage(
        chatId: String,
        recipientId: String,
        text: String,
        replyTo: ChatMessage? = null,
        replySenderName: String? = null,
        forwarded: Boolean = false,
    ) {
        viewModelScope.launch {
            repository.sendMessage(
                chatId = chatId,
                recipientId = recipientId,
                type = "text",
                text = text,
                replyToId = replyTo?.id,
                replyToPreview = replyTo?.text?.take(120),
                replyToSender = replySenderName,
                forwarded = forwarded,
            ).onFailure { postStatus(friendlyErrorMessage(it)) }
        }
    }

    fun sendImageMessage(context: Context, chatId: String, recipientId: String, uri: Uri, caption: String = "") {
        viewModelScope.launch {
            postStatus("Preparing photo…")
            repository.compressImageToBase64(context, uri)
                .onSuccess { base64 ->
                    repository.sendMessage(
                        chatId = chatId,
                        recipientId = recipientId,
                        type = "image",
                        text = caption.ifBlank { "Photo" },
                        mediaData = base64,
                        mimeType = "image/jpeg",
                    ).onSuccess { postStatus("Photo sent.") }
                        .onFailure { postStatus(friendlyErrorMessage(it)) }
                }
                .onFailure { postStatus("Unable to process selected image.") }
        }
    }

    fun sendDocumentMessage(context: Context, chatId: String, recipientId: String, uri: Uri) {
        viewModelScope.launch {
            var displayName = "Document"
            var sizeBytes = 0L
            runCatching {
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (cursor.moveToFirst()) {
                        if (nameIdx >= 0) displayName = cursor.getString(nameIdx) ?: "Document"
                        if (sizeIdx >= 0) sizeBytes = cursor.getLong(sizeIdx)
                    }
                }
            }
            val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
            repository.sendMessage(
                chatId = chatId,
                recipientId = recipientId,
                type = "document",
                text = displayName,
                fileName = displayName,
                fileSizeBytes = sizeBytes,
                mimeType = mime,
            ).onSuccess { postStatus("Document shared: $displayName") }
                .onFailure { postStatus(friendlyErrorMessage(it)) }
        }
    }

    fun markChatRead(chatId: String, messages: List<ChatMessage>) {
        viewModelScope.launch {
            repository.markChatRead(chatId, messages, settings.value.readReceiptsEnabled)
        }
    }

    fun setTyping(chatId: String, typing: Boolean) {
        viewModelScope.launch { repository.setTyping(chatId, typing) }
    }

    fun deleteMessage(chatId: String, messageId: String) {
        viewModelScope.launch {
            repository.deleteMessageForAll(chatId, messageId)
                .onFailure { postStatus(friendlyErrorMessage(it)) }
        }
    }

    fun togglePin(chat: ChatThread) {
        viewModelScope.launch {
            repository.toggleChatFlag(chat.id, "pinnedBy", chat.pinnedFor(currentUserId))
                .onFailure { postStatus(friendlyErrorMessage(it)) }
        }
    }

    fun toggleArchive(chat: ChatThread) {
        viewModelScope.launch {
            repository.toggleChatFlag(chat.id, "archivedBy", chat.archivedFor(currentUserId))
                .onFailure { postStatus(friendlyErrorMessage(it)) }
        }
    }

    fun toggleMute(chat: ChatThread) {
        viewModelScope.launch {
            repository.toggleChatFlag(chat.id, "mutedBy", chat.mutedFor(currentUserId))
                .onFailure { postStatus(friendlyErrorMessage(it)) }
        }
    }

    fun clearChatHistory(chatId: String) {
        viewModelScope.launch {
            repository.clearChatHistory(chatId)
                .onSuccess { postStatus("Chat history cleared.") }
                .onFailure { postStatus(friendlyErrorMessage(it)) }
        }
    }

    // ---------------- Calling (WebRTC) ----------------

    fun startCall(peer: PublicProfile, isVideo: Boolean) {
        val me = publicProfile.value ?: return
        webRtcCallManager.startOutgoingCall(me, peer, isVideo, settings.value)
    }

    fun startCallByUid(peerUid: String, fallbackName: String, fallbackUsername: String, fallbackPhoto: String, isVideo: Boolean) {
        viewModelScope.launch {
            val peer = repository.getPublicProfile(peerUid) ?: PublicProfile(
                userId = peerUid,
                displayName = fallbackName,
                username = fallbackUsername,
                photoUrl = fallbackPhoto,
            )
            startCall(peer, isVideo)
        }
    }

    fun acceptIncomingCall() {
        val session = _activeIncomingSession.value ?: return
        notificationManager.cancelCallNotification(session.id)
        webRtcCallManager.acceptIncomingCall(session, currentUserId, settings.value)
    }

    fun declineIncomingCall() {
        val session = _activeIncomingSession.value ?: return
        notificationManager.cancelCallNotification(session.id)
        webRtcCallManager.declineIncomingCall(session.id)
        _activeIncomingSession.value = null
    }

    fun endCall() = webRtcCallManager.endCall()
    fun toggleMic() = webRtcCallManager.toggleMicMute()
    fun toggleSpeaker() = webRtcCallManager.toggleSpeaker()
    fun toggleCamera() = webRtcCallManager.toggleCamera()
    fun switchCamera() = webRtcCallManager.switchCamera()

    fun deleteCallLog(logId: String) {
        viewModelScope.launch {
            repository.deleteCallLog(logId)
                .onFailure { postStatus(friendlyErrorMessage(it)) }
        }
    }

    fun clearLocalCache() {
        viewModelScope.launch {
            repository.clearLocalCache()
            postStatus("Local cache cleared.")
        }
    }

    fun attachLocalRenderer(renderer: org.webrtc.SurfaceViewRenderer) = webRtcCallManager.attachLocalRenderer(renderer)
    fun attachRemoteRenderer(renderer: org.webrtc.SurfaceViewRenderer) = webRtcCallManager.attachRemoteRenderer(renderer)
    fun detachRenderers() = webRtcCallManager.detachRenderers()

    override fun onCleared() {
        super.onCleared()
        webRtcCallManager.cleanupMediaAndSignaling()
    }

    private fun <T> Flow<T>.toUiState(tag: String): Flow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w("NexoraVM", "Error in $tag", rootError)
                emit(UiState.Error(friendlyErrorMessage(rootError)))
            }

    private fun handleStreamError(error: Throwable, tag: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        Log.w("NexoraVM", "Stream error in $tag", firestoreError ?: error)
    }
}
