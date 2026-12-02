package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    val bio: String? = null,
    val activeRoomId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class InviteCodeDoc(
    @DocumentId val code: String = "",
    val roomId: String = "",
    val createdBy: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PrivateRoom(
    @DocumentId val id: String = "",
    val createdBy: String = "",
    val inviteCode: String = "",
    val joinCodeProof: String? = null,
    val memberUids: List<String> = emptyList(),
    val memberNames: Map<String, String> = emptyMap(),
    val typingMap: Map<String, Boolean> = emptyMap(),
    val onlineMap: Map<String, Boolean> = emptyMap(),
    val status: String = "waiting",
    val countdownTitle: String? = null,
    val countdownTargetMs: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun partnerUid(myUid: String): String? = memberUids.firstOrNull { it != myUid }
    fun partnerName(myUid: String): String {
        val pUid = partnerUid(myUid) ?: return "Waiting for partner"
        return memberNames[pUid]?.takeIf { it.isNotBlank() } ?: "Your Partner"
    }
    fun partnerOnline(myUid: String): Boolean {
        val pUid = partnerUid(myUid) ?: return false
        return onlineMap[pUid] == true
    }
    fun partnerTyping(myUid: String): Boolean {
        val pUid = partnerUid(myUid) ?: return false
        return typingMap[pUid] == true
    }
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val text: String = "",
    val type: String = "text",
    val memberUids: List<String> = emptyList(),
    val readBy: List<String> = emptyList(),
    val replyToId: String? = null,
    val replyToText: String? = null,
    val replyToSender: String? = null,
    val savedToMemories: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MemoryCard(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val memoryDate: String = "",
    val sourceMessageText: String? = null,
    val createdBy: String = "",
    val createdByName: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PersonalLetter(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val receiverId: String = "",
    val title: String = "",
    val content: String = "",
    val status: String = "draft",
    val opened: Boolean = false,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DailyQuestionEntry(
    @DocumentId val id: String = "",
    val dateKey: String = "",
    val question: String = "",
    val answers: Map<String, String> = emptyMap(),
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SharedSpaceItem(
    @DocumentId val id: String = "",
    val kind: String = "note", // "note", "todo", "date"
    val title: String = "",
    val content: String = "",
    val completed: Boolean = false,
    val eventDateMs: Long = 0L,
    val updatedBy: String = "",
    val updatedByName: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GameSession(
    @DocumentId val id: String = "",
    val gameType: String = "truth_or_dare",
    val prompt: String = "",
    val optionA: String? = null,
    val optionB: String? = null,
    val responses: Map<String, String> = emptyMap(),
    val createdBy: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CallSignal(
    @DocumentId val id: String = "",
    val callerId: String = "",
    val callerName: String = "",
    val callType: String = "audio",
    val status: String = "ringing",
    val sdpOffer: String? = null,
    val sdpAnswer: String? = null,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class InAppNotification(
    val id: String,
    val title: String,
    val body: String,
    val category: String
)

data class GamePromptTemplate(
    val gameType: String,
    val prompt: String,
    val optionA: String? = null,
    val optionB: String? = null
)

object CuratedPrompts {
    val dailyQuestions = listOf(
        "What small moment today made you think of us?",
        "Which memory of us always makes you smile instantly?",
        "If we could teleport anywhere together for 24 hours, where would we go?",
        "What song feels most like our story right now?",
        "What is one simple ritual you want us to keep forever?",
        "What is something you appreciated about your partner this week?",
        "What cozy weekend plan sounds perfect to you right now?",
        "What is a dream or goal you want us to cheer each other on for?",
        "What food should we cook or order on our next movie night?",
        "What is a compliment you have been meaning to give lately?",
        "If we wrote a letter to our future selves one year from today, what would it say?",
        "What little habit of your partner secretly makes your day better?",
        "What book, show, or movie should we experience together next?",
        "What is the best conversation we have ever had?"
    )

    val truthOrDare = listOf(
        GamePromptTemplate("truth_or_dare", "TRUTH: What was your very first impression of me?"),
        GamePromptTemplate("truth_or_dare", "TRUTH: What is a favorite tiny detail you notice about me?"),
        GamePromptTemplate("truth_or_dare", "TRUTH: What is one thing you are most excited for us to do this year?"),
        GamePromptTemplate("truth_or_dare", "DARE: Write a 2-sentence poem about our favorite hangout spot."),
        GamePromptTemplate("truth_or_dare", "DARE: Send three emojis that describe how you feel right now and explain them."),
        GamePromptTemplate("truth_or_dare", "DARE: Plan our next surprise coffee or snack date in one sentence.")
    )

    val wouldYouRather = listOf(
        GamePromptTemplate("would_you_rather", "Where should our dream getaway be?", "Cozy mountain cabin with fireplace", "Oceanfront villa at sunset"),
        GamePromptTemplate("would_you_rather", "Pick our ideal Sunday morning:", "Slow homemade pancakes at home", "Exploring a hidden city cafe"),
        GamePromptTemplate("would_you_rather", "Choose our night-in vibe:", "Sci-fi movie marathon & popcorn", "Board games & late-night playlist"),
        GamePromptTemplate("would_you_rather", "Pick a superpower for us both:", "Instant teleportation anywhere", "Pausing time for extra hours together"),
        GamePromptTemplate("would_you_rather", "Which adventure first?", "Road trip along scenic cliffs", "Train journey across Europe")
    )

    val quickQuiz = listOf(
        GamePromptTemplate("quick_quiz", "Which season matches our vibe best?", "Golden Autumn", "Starry Summer"),
        GamePromptTemplate("quick_quiz", "Who is more likely to stay up past midnight talking?", "Me", "You"),
        GamePromptTemplate("quick_quiz", "Ideal comfort treat together?", "Warm brownies & ice cream", "Crispy fries & milkshakes"),
        GamePromptTemplate("quick_quiz", "Who takes longer to pick a movie?", "Definitely me", "Definitely you")
    )

    val dailyChallenges = listOf(
        GamePromptTemplate("daily_challenge", "Challenge: Send a genuine note naming 3 things you admire about your partner today."),
        GamePromptTemplate("daily_challenge", "Challenge: Save one favorite past message into our Memories tab."),
        GamePromptTemplate("daily_challenge", "Challenge: Add one new dream activity to our Shared To-Do list."),
        GamePromptTemplate("daily_challenge", "Challenge: Write a short 3-line Letter and deliver it tonight.")
    )

    fun questionForDate(dateKey: String): String {
        val hash = dateKey.fold(0) { acc, c -> (acc * 31 + c.code) and 0x7fffffff }
        return dailyQuestions[hash % dailyQuestions.size]
    }
}
