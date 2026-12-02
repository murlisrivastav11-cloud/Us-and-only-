package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.UsAndOnlyRepository
import com.example.data.model.CallSignal
import com.example.data.model.ChatMessage
import com.example.data.model.DailyQuestionEntry
import com.example.data.model.GamePromptTemplate
import com.example.data.model.GameSession
import com.example.data.model.InAppNotification
import com.example.data.model.MemoryCard
import com.example.data.model.PersonalLetter
import com.example.data.model.PrivateRoom
import com.example.data.model.SharedSpaceItem
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalCoroutinesApi::class)
class UsAndOnlyViewModel(
    private val repository: UsAndOnlyRepository,
    val currentUserId: String,
    private val initialDisplayName: String,
    private val initialEmail: String,
    private val initialPhotoUrl: String?
) : ViewModel() {

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _activeNotification = MutableStateFlow<InAppNotification?>(null)
    val activeNotification: StateFlow<InAppNotification?> = _activeNotification.asStateFlow()

    private var lastSeenMessageId: String? = null
    private var lastSeenLetterId: String? = null
    private var lastSeenMemoryId: String? = null
    private var hasSyncedPreJoinForRoom: String? = null

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(
                uid = currentUserId,
                defaultName = initialDisplayName,
                email = initialEmail,
                photoUrl = initialPhotoUrl
            )
        }
    }

    val profileState: StateFlow<UiState<UserProfile?>> = repository.observeUserProfile(currentUserId)
        .asUiState("Failed to load profile")

    private val activeRoomIdFlow: Flow<String> = profileState
        .map { state -> (state as? UiState.Success)?.data?.activeRoomId.orEmpty() }
        .distinctUntilChanged()

    val roomState: StateFlow<UiState<PrivateRoom?>> = activeRoomIdFlow
        .flatMapLatest { roomId ->
            if (roomId.isBlank()) flowOf(null)
            else repository.observeActiveRoom(roomId, currentUserId)
        }
        .map { room ->
            if (room != null && room.memberUids.size == 2 && hasSyncedPreJoinForRoom != room.id) {
                hasSyncedPreJoinForRoom = room.id
                viewModelScope.launch { repository.syncPreJoinDocsForPartner(room) }
            }
            room
        }
        .asUiState("Failed to load private room")

    val messagesState: StateFlow<UiState<List<ChatMessage>>> = activeRoomIdFlow
        .flatMapLatest { roomId ->
            if (roomId.isBlank()) flowOf(emptyList())
            else repository.observeMessages(roomId, currentUserId)
        }
        .map { list ->
            val latest = list.lastOrNull()
            if (latest != null && lastSeenMessageId != null && latest.id != lastSeenMessageId && latest.senderId != currentUserId) {
                _activeNotification.value = InAppNotification(
                    id = latest.id,
                    title = latest.senderName,
                    body = latest.text.take(80),
                    category = "message"
                )
            }
            if (latest != null) lastSeenMessageId = latest.id
            list
        }
        .asUiState("Failed to load messages")

    val unreadCount: StateFlow<Int> = messagesState
        .map { state ->
            val messages = (state as? UiState.Success)?.data.orEmpty()
            messages.count { it.senderId != currentUserId && currentUserId !in it.readBy }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), 0)

    val memoriesState: StateFlow<UiState<List<MemoryCard>>> = activeRoomIdFlow
        .flatMapLatest { roomId ->
            if (roomId.isBlank()) flowOf(emptyList())
            else repository.observeMemories(roomId, currentUserId)
        }
        .map { list ->
            val latest = list.firstOrNull()
            if (latest != null && lastSeenMemoryId != null && latest.id != lastSeenMemoryId && latest.createdBy != currentUserId) {
                _activeNotification.value = InAppNotification(
                    id = latest.id,
                    title = "New Memory Saved",
                    body = latest.title,
                    category = "memory"
                )
            }
            if (latest != null) lastSeenMemoryId = latest.id
            list
        }
        .asUiState("Failed to load memories")

    val lettersState: StateFlow<UiState<List<PersonalLetter>>> = activeRoomIdFlow
        .flatMapLatest { roomId ->
            if (roomId.isBlank()) flowOf(emptyList())
            else repository.observeLetters(roomId, currentUserId)
        }
        .map { list ->
            val latestReceived = list.firstOrNull { it.status == "sent" && it.senderId != currentUserId }
            if (latestReceived != null && lastSeenLetterId != null && latestReceived.id != lastSeenLetterId) {
                _activeNotification.value = InAppNotification(
                    id = latestReceived.id,
                    title = "New Letter from ${latestReceived.senderName}",
                    body = latestReceived.title,
                    category = "letter"
                )
            }
            if (latestReceived != null) lastSeenLetterId = latestReceived.id
            list
        }
        .asUiState("Failed to load letters")

    val dailyQuestionsState: StateFlow<UiState<List<DailyQuestionEntry>>> = activeRoomIdFlow
        .flatMapLatest { roomId ->
            if (roomId.isBlank()) flowOf(emptyList())
            else repository.observeDailyQuestions(roomId, currentUserId)
        }
        .asUiState("Failed to load daily questions")

    val sharedItemsState: StateFlow<UiState<List<SharedSpaceItem>>> = activeRoomIdFlow
        .flatMapLatest { roomId ->
            if (roomId.isBlank()) flowOf(emptyList())
            else repository.observeSharedItems(roomId, currentUserId)
        }
        .asUiState("Failed to load shared space")

    val gameSessionsState: StateFlow<UiState<List<GameSession>>> = activeRoomIdFlow
        .flatMapLatest { roomId ->
            if (roomId.isBlank()) flowOf(emptyList())
            else repository.observeGameSessions(roomId, currentUserId)
        }
        .asUiState("Failed to load games")

    val callSignalsState: StateFlow<UiState<List<CallSignal>>> = activeRoomIdFlow
        .flatMapLatest { roomId ->
            if (roomId.isBlank()) flowOf(emptyList())
            else repository.observeCallSignals(roomId, currentUserId)
        }
        .asUiState("Failed to load call signals")

    fun currentDisplayName(): String {
        return (profileState.value as? UiState.Success)?.data?.name
            ?.takeIf { it.isNotBlank() }
            ?: initialDisplayName.ifBlank { "Me" }
    }

    fun currentRoom(): PrivateRoom? = (roomState.value as? UiState.Success)?.data

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun dismissNotification() {
        _activeNotification.value = null
    }

    fun showFeedback(message: String) {
        _feedbackMessage.value = message
    }

    fun todayDateKey(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }

    // --- ACTIONS ---

    fun createRoom() {
        runAction("Private room created! Share your code with your partner.") {
            repository.createPrivateRoom(currentDisplayName()).map { Unit }
        }
    }

    fun joinRoom(code: String) {
        runAction("Paired! Welcome to your private space.") {
            repository.joinPrivateRoomByCode(code, currentDisplayName()).map { Unit }
        }
    }

    fun leaveRoom() {
        val room = currentRoom() ?: return
        runAction("You left the private room.") {
            repository.leavePrivateRoom(room)
        }
    }

    fun setOnlinePresence(online: Boolean) {
        val roomId = currentRoom()?.id ?: return
        viewModelScope.launch {
            repository.updatePresence(roomId, online)
        }
    }

    fun setTyping(typing: Boolean) {
        val roomId = currentRoom()?.id ?: return
        viewModelScope.launch {
            repository.updateTypingStatus(roomId, typing)
        }
    }

    fun saveCountdown(title: String, targetMs: Long) {
        val roomId = currentRoom()?.id ?: return
        runAction("Countdown updated!") {
            repository.updateCountdown(roomId, title, targetMs)
        }
    }

    fun updateProfile(name: String, bio: String) {
        runAction("Profile updated.") {
            repository.updateUserProfile(name, bio, currentRoom())
        }
    }

    fun sendMessage(text: String, type: String = "text", replyTo: ChatMessage? = null) {
        val room = currentRoom() ?: return
        viewModelScope.launch {
            val result = repository.sendMessage(room, currentDisplayName(), text, type, replyTo)
            result.onFailure { _feedbackMessage.value = it.localizedMessage ?: "Message failed to send." }
            repository.updateTypingStatus(room.id, false)
        }
    }

    fun markMessagesAsRead(messages: List<ChatMessage>) {
        val roomId = currentRoom()?.id ?: return
        val unread = messages.filter { it.senderId != currentUserId && currentUserId !in it.readBy }
        if (unread.isEmpty()) return
        viewModelScope.launch {
            unread.forEach { msg -> repository.markMessageRead(roomId, msg) }
        }
    }

    fun deleteMessage(messageId: String) {
        val roomId = currentRoom()?.id ?: return
        runAction("Message deleted.") {
            repository.deleteOwnMessage(roomId, messageId)
        }
    }

    fun bookmarkMessageToMemory(message: ChatMessage) {
        val room = currentRoom() ?: return
        runAction("Saved to Memories!") {
            repository.saveMessageAsMemory(room, message, currentDisplayName(), todayDateKey())
        }
    }

    fun addMemory(title: String, description: String, date: String) {
        val room = currentRoom() ?: return
        runAction("Memory saved!") {
            repository.addMemory(room, currentDisplayName(), title, description, date)
        }
    }

    fun deleteMemory(memoryId: String) {
        val roomId = currentRoom()?.id ?: return
        runAction("Memory removed.") {
            repository.deleteMemory(roomId, memoryId)
        }
    }

    fun saveLetter(draftId: String?, title: String, content: String, sendNow: Boolean) {
        val room = currentRoom() ?: return
        val msg = if (sendNow) "Letter delivered to your space!" else "Draft saved privately."
        runAction(msg) {
            repository.saveOrSendLetter(room, currentDisplayName(), draftId, title, content, sendNow)
        }
    }

    fun openLetter(letter: PersonalLetter) {
        val roomId = currentRoom()?.id ?: return
        if (letter.opened || letter.senderId == currentUserId || letter.status != "sent") return
        viewModelScope.launch {
            repository.markLetterOpened(roomId, letter.id)
        }
    }

    fun deleteLetter(letterId: String) {
        val roomId = currentRoom()?.id ?: return
        runAction("Letter deleted.") {
            repository.deleteLetter(roomId, letterId)
        }
    }

    fun submitDailyQuestionAnswer(dateKey: String, answer: String, existing: DailyQuestionEntry?) {
        val room = currentRoom() ?: return
        runAction("Your answer is sealed!") {
            repository.submitDailyAnswer(room, dateKey, answer, existing)
        }
    }

    fun addSharedItem(kind: String, title: String, content: String, eventDateMs: Long = 0L) {
        val room = currentRoom() ?: return
        runAction("Added to Shared Space.") {
            repository.addSharedItem(room, currentDisplayName(), kind, title, content, eventDateMs)
        }
    }

    fun toggleTodo(item: SharedSpaceItem) {
        val room = currentRoom() ?: return
        viewModelScope.launch {
            val res = repository.toggleTodoItem(room, item, currentDisplayName())
            res.onFailure { _feedbackMessage.value = it.localizedMessage ?: "Update failed." }
        }
    }

    fun updateSharedNote(itemId: String, title: String, content: String) {
        val room = currentRoom() ?: return
        runAction("Shared note saved.") {
            repository.updateSharedNote(room, itemId, title, content, currentDisplayName())
        }
    }

    fun deleteSharedItem(itemId: String) {
        val roomId = currentRoom()?.id ?: return
        runAction("Removed from Shared Space.") {
            repository.deleteSharedItem(roomId, itemId)
        }
    }

    fun startGameRound(template: GamePromptTemplate) {
        val room = currentRoom() ?: return
        runAction("New game round started!") {
            repository.startGameRound(room, template)
        }
    }

    fun submitGameResponse(sessionId: String, response: String) {
        val room = currentRoom() ?: return
        runAction("Response submitted!") {
            repository.submitGameResponse(room, sessionId, response)
        }
    }

    fun startCallSignal(callType: String) {
        val room = currentRoom() ?: return
        runAction("Call signal sent via Firestore.") {
            repository.createCallSignal(room, currentDisplayName(), callType).map { Unit }
        }
    }

    fun updateCallStatus(callId: String, status: String) {
        val roomId = currentRoom()?.id ?: return
        viewModelScope.launch {
            val res = repository.updateCallSignalStatus(roomId, callId, status)
            res.onFailure { _feedbackMessage.value = it.localizedMessage ?: "Failed to update call." }
        }
    }

    private fun runAction(successMessage: String, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            _busy.value = true
            try {
                val res = block()
                res.onSuccess { _feedbackMessage.value = successMessage }
                    .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Something went wrong." }
            } finally {
                _busy.value = false
            }
        }
    }

    private fun <T> Flow<T>.asUiState(fallbackError: String): StateFlow<UiState<T>> {
        return this
            .map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, fallbackError, rootError)
                emit(UiState.Error(rootError.localizedMessage ?: fallbackError))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )
    }

    private companion object {
        const val TAG = "UsAndOnlyVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
