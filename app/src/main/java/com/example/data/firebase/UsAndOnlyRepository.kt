package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.CallSignal
import com.example.data.model.ChatMessage
import com.example.data.model.CuratedPrompts
import com.example.data.model.DailyQuestionEntry
import com.example.data.model.GamePromptTemplate
import com.example.data.model.GameSession
import com.example.data.model.MemoryCard
import com.example.data.model.PersonalLetter
import com.example.data.model.PrivateRoom
import com.example.data.model.SharedSpaceItem
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom

class UsAndOnlyRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val secureRandom = SecureRandom()

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("You must sign in with Google before accessing Us & Only.")
        }
        return uid
    }

    private fun generateInviteCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString(8) {
            repeat(8) { append(alphabet[secureRandom.nextInt(alphabet.length)]) }
        }
    }

    // --- 1. USER PROFILE ---

    suspend fun ensureUserProfile(
        uid: String,
        defaultName: String,
        email: String,
        photoUrl: String?
    ): Result<UserProfile> {
        val path = "users/$uid"
        return try {
            val currentUid = requireUserId()
            check(currentUid == uid) { "User session mismatch." }
            val ref = db.collection("users").document(uid)
            val snap = ref.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (existing != null) return Result.success(existing)
            }
            val safeName = defaultName.trim().ifBlank { "Us & Only Member" }.take(60)
            val payload = mapOf(
                "userId" to uid,
                "name" to safeName,
                "email" to email.trim().take(120),
                "photoUrl" to photoUrl?.take(500),
                "bio" to "",
                "activeRoomId" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.set(payload).await()
            val created = ref.get().await()
                .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: UserProfile(id = uid, userId = uid, name = safeName, email = email, photoUrl = photoUrl)
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeUserProfile(uid: String): Flow<UserProfile?> = flow {
        val activeUid = requireUserId()
        check(activeUid == uid) { "Cannot observe another user's private profile." }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    suspend fun updateUserProfile(
        name: String,
        bio: String,
        activeRoom: PrivateRoom?
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in."))
        val path = "users/$uid"
        return try {
            requireUserId()
            val cleanName = name.trim().take(60)
            require(cleanName.isNotEmpty()) { "Display name cannot be empty." }
            val cleanBio = bio.trim().take(160)
            db.collection("users").document(uid).update(
                mapOf(
                    "name" to cleanName,
                    "bio" to cleanBio,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            if (activeRoom != null && activeRoom.id.isNotBlank() && uid in activeRoom.memberUids) {
                db.collection("rooms").document(activeRoom.id).update(
                    mapOf(
                        "memberNames.$uid" to cleanName,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- 2. PRIVATE TWO-USER ROOM PAIRING ---

    fun observeActiveRoom(roomId: String, uid: String): Flow<PrivateRoom?> = flow {
        requireUserId()
        if (roomId.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "rooms/$roomId"
        emitAll(
            db.collection("rooms").document(roomId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(PrivateRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    suspend fun createPrivateRoom(displayName: String): Result<PrivateRoom> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in."))
        val roomRef = db.collection("rooms").document()
        val roomId = roomRef.id
        return try {
            requireUserId()
            val safeName = displayName.trim().ifBlank { "Partner 1" }.take(60)
            val inviteCode = generateInviteCode()

            val roomPayload = mapOf(
                "createdBy" to uid,
                "inviteCode" to inviteCode,
                "memberUids" to listOf(uid),
                "memberNames" to mapOf(uid to safeName),
                "typingMap" to mapOf(uid to false),
                "onlineMap" to mapOf(uid to true),
                "status" to "waiting",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            roomRef.set(roomPayload).await()

            val invitePayload = mapOf(
                "roomId" to roomId,
                "createdBy" to uid,
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("inviteCodes").document(inviteCode).set(invitePayload).await()

            db.collection("users").document(uid).update(
                mapOf(
                    "activeRoomId" to roomId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(
                PrivateRoom(
                    id = roomId,
                    createdBy = uid,
                    inviteCode = inviteCode,
                    memberUids = listOf(uid),
                    memberNames = mapOf(uid to safeName),
                    typingMap = mapOf(uid to false),
                    onlineMap = mapOf(uid to true),
                    status = "waiting"
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "rooms/$roomId")
            Result.failure(e)
        }
    }

    suspend fun joinPrivateRoomByCode(rawCode: String, displayName: String): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in."))
        val code = rawCode.trim().uppercase().replace("-", "").replace(" ", "")
        return try {
            requireUserId()
            require(code.length == 8 && code.all { it in 'A'..'Z' || it in '0'..'9' }) {
                "Invitation code must be 8 letters and numbers."
            }
            val safeName = displayName.trim().ifBlank { "Partner 2" }.take(60)
            val codeRef = db.collection("inviteCodes").document(code)
            val codeSnap = codeRef.get().await()
            if (!codeSnap.exists()) {
                return Result.failure(IllegalArgumentException("No private room found for code $code."))
            }
            val active = codeSnap.getBoolean("active") ?: false
            val roomId = codeSnap.getString("roomId").orEmpty()
            val createdBy = codeSnap.getString("createdBy").orEmpty()
            if (!active || roomId.isBlank()) {
                return Result.failure(IllegalStateException("This invite code has already been used or expired."))
            }
            if (createdBy == uid) {
                return Result.failure(IllegalStateException("You created this room! Share this code with your partner instead."))
            }

            // Atomically join using joinCodeProof verified by Firestore security rules
            val roomRef = db.collection("rooms").document(roomId)
            roomRef.update(
                mapOf(
                    "memberUids" to FieldValue.arrayUnion(uid),
                    "memberNames.$uid" to safeName,
                    "typingMap.$uid" to false,
                    "onlineMap.$uid" to true,
                    "status" to "paired",
                    "joinCodeProof" to code,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // Deactivate the invite code so a third user can never redeem it
            try {
                codeRef.update(mapOf("active" to false)).await()
            } catch (_: Exception) {
                // Non-fatal if already deactivated
            }

            db.collection("users").document(uid).update(
                mapOf(
                    "activeRoomId" to roomId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(roomId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "inviteCodes/$code")
            val msg = if (e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                "Unable to join room. It may already have two members or the code is invalid."
            } else {
                e.localizedMessage ?: "Failed to join private room."
            }
            Result.failure(IllegalStateException(msg, e))
        }
    }

    suspend fun leavePrivateRoom(room: PrivateRoom): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in."))
        val path = "rooms/${room.id}"
        return try {
            requireUserId()
            val remainingMembers = room.memberUids.filter { it != uid }
            val updatedNames = room.memberNames.filterKeys { it != uid }
            val updatedTyping = room.typingMap.filterKeys { it != uid }
            val updatedOnline = room.onlineMap.filterKeys { it != uid }
            val newStatus = if (remainingMembers.isEmpty()) "closed" else "waiting"

            if (remainingMembers.isEmpty()) {
                db.collection("rooms").document(room.id).delete().await()
                if (room.inviteCode.length == 8 && room.createdBy == uid) {
                    try {
                        db.collection("inviteCodes").document(room.inviteCode).delete().await()
                    } catch (_: Exception) { }
                }
            } else {
                db.collection("rooms").document(room.id).update(
                    mapOf(
                        "memberUids" to remainingMembers,
                        "memberNames" to updatedNames,
                        "typingMap" to updatedTyping,
                        "onlineMap" to updatedOnline,
                        "status" to newStatus,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            db.collection("users").document(uid).update(
                mapOf(
                    "activeRoomId" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePresence(roomId: String, online: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        if (roomId.isBlank()) return Result.success(Unit)
        val path = "rooms/$roomId"
        return try {
            db.collection("rooms").document(roomId).update(
                mapOf(
                    "onlineMap.$uid" to online,
                    "typingMap.$uid" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateTypingStatus(roomId: String, typing: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        if (roomId.isBlank()) return Result.success(Unit)
        val path = "rooms/$roomId"
        return try {
            db.collection("rooms").document(roomId).update(
                mapOf(
                    "typingMap.$uid" to typing,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCountdown(roomId: String, title: String, targetMs: Long): Result<Unit> {
        val path = "rooms/$roomId"
        return try {
            requireUserId()
            val cleanTitle = title.trim().take(80)
            require(cleanTitle.isNotEmpty()) { "Countdown title cannot be empty." }
            require(targetMs >= 0L) { "Invalid date." }
            db.collection("rooms").document(roomId).update(
                mapOf(
                    "countdownTitle" to cleanTitle,
                    "countdownTargetMs" to targetMs,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- 3. REAL-TIME CHAT MESSAGES ---

    fun observeMessages(roomId: String, uid: String): Flow<List<ChatMessage>> = flow {
        requireUserId()
        val path = "rooms/$roomId/messages"
        emitAll(
            db.collection("rooms").document(roomId).collection("messages")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun sendMessage(
        room: PrivateRoom,
        senderName: String,
        text: String,
        type: String = "text",
        replyTo: ChatMessage? = null
    ): Result<Unit> {
        val path = "rooms/${room.id}/messages"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim().take(2000)
            require(cleanText.isNotEmpty()) { "Message cannot be empty." }
            val safeType = if (type == "emoji") "emoji" else "text"
            val docRef = db.collection("rooms").document(room.id).collection("messages").document()
            val payload = mapOf(
                "senderId" to uid,
                "senderName" to senderName.trim().ifBlank { "Me" }.take(60),
                "text" to cleanText,
                "type" to safeType,
                "memberUids" to room.memberUids.ifEmpty { listOf(uid) }.take(2),
                "readBy" to listOf(uid),
                "replyToId" to replyTo?.id?.takeIf { it.isNotBlank() }?.take(128),
                "replyToText" to replyTo?.text?.take(200),
                "replyToSender" to replyTo?.senderName?.take(60),
                "savedToMemories" to false,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markMessageRead(roomId: String, message: ChatMessage): Result<Unit> {
        val path = "rooms/$roomId/messages/${message.id}"
        return try {
            val uid = requireUserId()
            if (uid in message.readBy) return Result.success(Unit)
            db.collection("rooms").document(roomId).collection("messages").document(message.id)
                .update("readBy", FieldValue.arrayUnion(uid))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteOwnMessage(roomId: String, messageId: String): Result<Unit> {
        val path = "rooms/$roomId/messages/$messageId"
        return try {
            requireUserId()
            db.collection("rooms").document(roomId).collection("messages").document(messageId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveMessageAsMemory(
        room: PrivateRoom,
        message: ChatMessage,
        creatorName: String,
        dateKey: String
    ): Result<Unit> {
        val path = "rooms/${room.id}/memories"
        return try {
            val uid = requireUserId()
            val memRef = db.collection("rooms").document(room.id).collection("memories").document()
            val memPayload = mapOf(
                "title" to "Saved Chat Moment",
                "description" to "Saved from conversation with ${message.senderName}",
                "memoryDate" to dateKey.take(32),
                "sourceMessageText" to message.text.take(500),
                "createdBy" to uid,
                "createdByName" to creatorName.trim().ifBlank { "Me" }.take(60),
                "memberUids" to room.memberUids.ifEmpty { listOf(uid) }.take(2),
                "createdAt" to FieldValue.serverTimestamp()
            )
            memRef.set(memPayload).await()
            db.collection("rooms").document(room.id).collection("messages").document(message.id)
                .update("savedToMemories", true).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- 4. MEMORIES ---

    fun observeMemories(roomId: String, uid: String): Flow<List<MemoryCard>> = flow {
        requireUserId()
        val path = "rooms/$roomId/memories"
        emitAll(
            db.collection("rooms").document(roomId).collection("memories")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(MemoryCard::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun addMemory(
        room: PrivateRoom,
        creatorName: String,
        title: String,
        description: String,
        memoryDate: String
    ): Result<Unit> {
        val path = "rooms/${room.id}/memories"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "Memory title cannot be empty." }
            val cleanDate = memoryDate.trim().ifBlank { "Today" }.take(32)
            val payload = mapOf(
                "title" to cleanTitle,
                "description" to description.trim().take(1500),
                "memoryDate" to cleanDate,
                "createdBy" to uid,
                "createdByName" to creatorName.trim().ifBlank { "Me" }.take(60),
                "memberUids" to room.memberUids.ifEmpty { listOf(uid) }.take(2),
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("rooms").document(room.id).collection("memories").document().set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMemory(roomId: String, memoryId: String): Result<Unit> {
        val path = "rooms/$roomId/memories/$memoryId"
        return try {
            requireUserId()
            db.collection("rooms").document(roomId).collection("memories").document(memoryId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- 5. LETTERS ---

    fun observeLetters(roomId: String, uid: String): Flow<List<PersonalLetter>> = flow {
        requireUserId()
        val path = "rooms/$roomId/letters"
        emitAll(
            db.collection("rooms").document(roomId).collection("letters")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(PersonalLetter::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun saveOrSendLetter(
        room: PrivateRoom,
        senderName: String,
        existingDraftId: String?,
        title: String,
        content: String,
        sendNow: Boolean
    ): Result<Unit> {
        val path = "rooms/${room.id}/letters"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(120)
            val cleanContent = content.trim().take(5000)
            require(cleanTitle.isNotEmpty()) { "Letter subject cannot be empty." }
            require(cleanContent.isNotEmpty()) { "Letter message cannot be empty." }

            val status = if (sendNow) "sent" else "draft"
            val partnerUid = room.partnerUid(uid).orEmpty()
            val visibleMembers = if (sendNow) room.memberUids.ifEmpty { listOf(uid) }.take(2) else listOf(uid)

            if (existingDraftId.isNullOrBlank()) {
                val payload = mapOf(
                    "senderId" to uid,
                    "senderName" to senderName.trim().ifBlank { "Me" }.take(60),
                    "receiverId" to if (sendNow) partnerUid else "",
                    "title" to cleanTitle,
                    "content" to cleanContent,
                    "status" to status,
                    "opened" to false,
                    "memberUids" to visibleMembers,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                db.collection("rooms").document(room.id).collection("letters").document().set(payload).await()
            } else {
                db.collection("rooms").document(room.id).collection("letters").document(existingDraftId)
                    .update(
                        mapOf(
                            "title" to cleanTitle,
                            "content" to cleanContent,
                            "status" to status,
                            "receiverId" to if (sendNow) partnerUid else "",
                            "memberUids" to visibleMembers,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun markLetterOpened(roomId: String, letterId: String): Result<Unit> {
        val path = "rooms/$roomId/letters/$letterId"
        return try {
            requireUserId()
            db.collection("rooms").document(roomId).collection("letters").document(letterId)
                .update(
                    mapOf(
                        "opened" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteLetter(roomId: String, letterId: String): Result<Unit> {
        val path = "rooms/$roomId/letters/$letterId"
        return try {
            requireUserId()
            db.collection("rooms").document(roomId).collection("letters").document(letterId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- 6. DAILY QUESTIONS ---

    fun observeDailyQuestions(roomId: String, uid: String): Flow<List<DailyQuestionEntry>> = flow {
        requireUserId()
        val path = "rooms/$roomId/dailyQuestions"
        emitAll(
            db.collection("rooms").document(roomId).collection("dailyQuestions")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(DailyQuestionEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.dateKey }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun submitDailyAnswer(
        room: PrivateRoom,
        dateKey: String,
        answerText: String,
        existingEntry: DailyQuestionEntry?
    ): Result<Unit> {
        val path = "rooms/${room.id}/dailyQuestions/$dateKey"
        return try {
            val uid = requireUserId()
            val cleanAnswer = answerText.trim().take(1000)
            require(cleanAnswer.isNotEmpty()) { "Answer cannot be empty." }
            val docRef = db.collection("rooms").document(room.id)
                .collection("dailyQuestions").document(dateKey)
            val members = room.memberUids.ifEmpty { listOf(uid) }.take(2)

            if (existingEntry == null) {
                val payload = mapOf(
                    "dateKey" to dateKey,
                    "question" to CuratedPrompts.questionForDate(dateKey),
                    "answers" to mapOf(uid to cleanAnswer),
                    "memberUids" to members,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                docRef.update(
                    mapOf(
                        "answers.$uid" to cleanAnswer,
                        "memberUids" to members,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- 7. SHARED SPACE (NOTES, TODOS, IMPORTANT DATES) ---

    fun observeSharedItems(roomId: String, uid: String): Flow<List<SharedSpaceItem>> = flow {
        requireUserId()
        val path = "rooms/$roomId/sharedItems"
        emitAll(
            db.collection("rooms").document(roomId).collection("sharedItems")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(SharedSpaceItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun addSharedItem(
        room: PrivateRoom,
        userName: String,
        kind: String,
        title: String,
        content: String,
        eventDateMs: Long = 0L
    ): Result<Unit> {
        val path = "rooms/${room.id}/sharedItems"
        return try {
            val uid = requireUserId()
            val safeKind = if (kind in listOf("note", "todo", "date")) kind else "note"
            val cleanTitle = title.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "Title cannot be empty." }
            val payload = mapOf(
                "kind" to safeKind,
                "title" to cleanTitle,
                "content" to content.trim().take(3000),
                "completed" to false,
                "eventDateMs" to eventDateMs.coerceAtLeast(0L),
                "updatedBy" to uid,
                "updatedByName" to userName.trim().ifBlank { "Me" }.take(60),
                "memberUids" to room.memberUids.ifEmpty { listOf(uid) }.take(2),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("rooms").document(room.id).collection("sharedItems").document().set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleTodoItem(room: PrivateRoom, item: SharedSpaceItem, userName: String): Result<Unit> {
        val path = "rooms/${room.id}/sharedItems/${item.id}"
        return try {
            val uid = requireUserId()
            db.collection("rooms").document(room.id).collection("sharedItems").document(item.id)
                .update(
                    mapOf(
                        "completed" to !item.completed,
                        "updatedBy" to uid,
                        "updatedByName" to userName.trim().ifBlank { "Me" }.take(60),
                        "memberUids" to room.memberUids.ifEmpty { listOf(uid) }.take(2),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSharedNote(
        room: PrivateRoom,
        itemId: String,
        title: String,
        content: String,
        userName: String
    ): Result<Unit> {
        val path = "rooms/${room.id}/sharedItems/$itemId"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "Title cannot be empty." }
            db.collection("rooms").document(room.id).collection("sharedItems").document(itemId)
                .update(
                    mapOf(
                        "title" to cleanTitle,
                        "content" to content.trim().take(3000),
                        "updatedBy" to uid,
                        "updatedByName" to userName.trim().ifBlank { "Me" }.take(60),
                        "memberUids" to room.memberUids.ifEmpty { listOf(uid) }.take(2),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSharedItem(roomId: String, itemId: String): Result<Unit> {
        val path = "rooms/$roomId/sharedItems/$itemId"
        return try {
            requireUserId()
            db.collection("rooms").document(roomId).collection("sharedItems").document(itemId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- 8. GAMES ---

    fun observeGameSessions(roomId: String, uid: String): Flow<List<GameSession>> = flow {
        requireUserId()
        val path = "rooms/$roomId/gameSessions"
        emitAll(
            db.collection("rooms").document(roomId).collection("gameSessions")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(GameSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun startGameRound(room: PrivateRoom, template: GamePromptTemplate): Result<Unit> {
        val path = "rooms/${room.id}/gameSessions"
        return try {
            val uid = requireUserId()
            val payload = mapOf(
                "gameType" to template.gameType,
                "prompt" to template.prompt.take(400),
                "optionA" to template.optionA?.take(160),
                "optionB" to template.optionB?.take(160),
                "responses" to emptyMap<String, String>(),
                "createdBy" to uid,
                "memberUids" to room.memberUids.ifEmpty { listOf(uid) }.take(2),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            db.collection("rooms").document(room.id).collection("gameSessions").document().set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitGameResponse(room: PrivateRoom, sessionId: String, responseText: String): Result<Unit> {
        val path = "rooms/${room.id}/gameSessions/$sessionId"
        return try {
            val uid = requireUserId()
            val cleanResp = responseText.trim().take(300)
            require(cleanResp.isNotEmpty()) { "Response cannot be empty." }
            db.collection("rooms").document(room.id).collection("gameSessions").document(sessionId)
                .update(
                    mapOf(
                        "responses.$uid" to cleanResp,
                        "memberUids" to room.memberUids.ifEmpty { listOf(uid) }.take(2),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- 9. OPTIONAL WEBRTC CALL SIGNALING ---

    fun observeCallSignals(roomId: String, uid: String): Flow<List<CallSignal>> = flow {
        requireUserId()
        val path = "rooms/$roomId/callSignals"
        emitAll(
            db.collection("rooms").document(roomId).collection("callSignals")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CallSignal::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun createCallSignal(room: PrivateRoom, callerName: String, callType: String): Result<String> {
        val path = "rooms/${room.id}/callSignals"
        return try {
            val uid = requireUserId()
            val safeType = if (callType == "video") "video" else "audio"
            val docRef = db.collection("rooms").document(room.id).collection("callSignals").document()
            val payload = mapOf(
                "callerId" to uid,
                "callerName" to callerName.trim().ifBlank { "Partner" }.take(60),
                "callType" to safeType,
                "status" to "ringing",
                "memberUids" to room.memberUids.ifEmpty { listOf(uid) }.take(2),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCallSignalStatus(roomId: String, callId: String, newStatus: String): Result<Unit> {
        val path = "rooms/$roomId/callSignals/$callId"
        return try {
            requireUserId()
            require(newStatus in listOf("accepted", "rejected", "ended")) { "Invalid call status." }
            db.collection("rooms").document(roomId).collection("callSignals").document(callId)
                .update(
                    mapOf(
                        "status" to newStatus,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * When a second partner joins a room that already has items created by the creator while waiting,
     * backfill the second member's UID onto non-draft documents so both partners see full history.
     */
    suspend fun syncPreJoinDocsForPartner(room: PrivateRoom) {
        if (room.memberUids.size != 2) return
        val uid = auth.currentUser?.uid ?: return
        if (uid !in room.memberUids) return
        val subcollections = listOf("messages", "memories", "dailyQuestions", "sharedItems", "gameSessions")
        for (sub in subcollections) {
            try {
                val snap = db.collection("rooms").document(room.id).collection(sub)
                    .whereArrayContains("memberUids", uid)
                    .get().await()
                for (doc in snap.documents) {
                    @Suppress("UNCHECKED_CAST")
                    val existingUids = doc.get("memberUids") as? List<String> ?: emptyList()
                    if (existingUids.size < 2) {
                        val updateFields = mutableMapOf<String, Any>("memberUids" to room.memberUids)
                        if (sub == "dailyQuestions" || sub == "sharedItems" || sub == "gameSessions") {
                            updateFields["updatedAt"] = FieldValue.serverTimestamp()
                        }
                        if (sub == "sharedItems") {
                            updateFields["updatedBy"] = uid
                            updateFields["updatedByName"] = room.memberNames[uid] ?: "Me"
                        }
                        try {
                            doc.reference.update(updateFields).await()
                        } catch (_: Exception) { }
                    }
                }
            } catch (_: Exception) { }
        }
    }

    private fun logStreamError(
        error: Throwable,
        operationType: OperationType,
        path: String,
        expectedUid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }
}
