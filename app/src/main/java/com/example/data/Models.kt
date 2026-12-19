package com.example.data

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
    val nickname: String = "Appu kl",
    val age: Long = 18L,
    val gender: String = "Man",
    val intent: String = "Make new friends",
    val zodiac: String = "Leo",
    val bio: String = "Always up for a friendly conversation, music swaps, and travel stories.",
    val interests: List<String> = listOf("Travel", "Coffee", "Photography", "Music"),
    val avatarUrl: String = "",
    val lookingForGender: String = "Woman",
    val minAge: Long = 18L,
    val maxAge: Long = 28L,
    val darkTheme: Boolean = false,
    val wallpaperKey: String = "doodle_warm",
    val readReceiptsEnabled: Boolean = true,
    val photoConsentRequired: Boolean = true,
    val seedInitialized: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ChatThread(
    @DocumentId val id: String = "",
    val userId: String = "",
    val peerName: String = "Anonymous",
    val peerAge: Long = 24L,
    val peerGender: String = "Woman",
    val peerIntent: String = "Make new friends",
    val peerZodiac: String = "Libra",
    val peerBio: String = "",
    val peerInterests: List<String> = emptyList(),
    val peerAvatarKey: String = "",
    val peerPhotoUrls: List<String> = emptyList(),
    val peerOnline: Boolean = true,
    val peerTyping: Boolean = false,
    val lastMessage: String = "",
    val lastMessageType: String = "text",
    val lastMessageTimeLabel: String = "Now",
    val lastMessageOutgoing: Boolean = false,
    val lastMessageRead: Boolean = true,
    val unreadCount: Long = 0L,
    val favorited: Boolean = false,
    val blocked: Boolean = false,
    val wallpaperKey: String = "default",
    val sortOrder: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val senderRole: String = "peer",
    val senderName: String = "",
    val text: String = "",
    val messageType: String = "text",
    val audioDurationSec: Long = 0L,
    val replyToId: String = "",
    val replySender: String = "",
    val replyText: String = "",
    val photoUrls: List<String> = emptyList(),
    val photosConsented: Boolean = false,
    val photosDismissed: Boolean = false,
    val readReceipt: String = "read",
    val timeLabel: String = "",
    val sortOrder: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class UserReport(
    @DocumentId val id: String = "",
    val userId: String = "",
    val chatId: String = "",
    val peerName: String = "",
    val reason: String = "",
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class MatchTicket(
    @DocumentId val id: String = "",
    val userId: String = "",
    val lookingForGender: String = "Woman",
    val minAge: Long = 18L,
    val maxAge: Long = 28L,
    val status: String = "searching",
    val matchedChatId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SafetyReport(
    @DocumentId val id: String = "",
    val userId: String = "",
    val chatId: String = "",
    val peerName: String = "",
    val reason: String = "",
    val details: String = "",
    val status: String = "open",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AdminRecord(
    @DocumentId val id: String = "",
    val email: String = "",
    val addedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

enum class ChatFilter(val label: String) {
    ALL("All"),
    UNREAD("Unread"),
    FAVORITES("Favorites"),
}

enum class WallpaperPreset(val key: String, val label: String) {
    DOODLE_WARM("doodle_warm", "Classic Doodle"),
    SAGE("sage", "Quiet Sage"),
    DUSK("dusk", "Twilight Blue"),
    SUNSET("sunset", "Warm Peach"),
}

object AppConstants {
    const val PRIMARY_ADMIN_EMAIL = "unniunni907@gmail.com"
    val GENDERS_LOOKING_FOR = listOf("All genders", "Man", "Woman")
    val GENDERS_PROFILE = listOf("Man", "Woman", "Non-binary")
    val INTENTS = listOf("Make new friends", "Casual chat", "Deep talks", "Language exchange")
    val ZODIAC_SIGNS = listOf(
        "Aries", "Taurus", "Gemini", "Cancer", "Leo", "Virgo",
        "Libra", "Scorpio", "Sagittarius", "Capricorn", "Aquarius", "Pisces",
    )
    val ALL_INTERESTS = listOf(
        "Travel", "Coffee", "Photography", "Reading", "Latin music", "Cooking",
        "Hiking", "Indie films", "Gaming", "Art", "Fitness", "Music",
        "Podcasts", "Cycling", "Cooking", "Vinyl",
    ).distinct()
    val REPORT_REASONS = listOf(
        "Spam or scam",
        "Harassment or hate",
        "Inappropriate photos",
        "Fake profile or underage",
        "Other safety concern",
    )
    val QUICK_EMOJIS = listOf("😊", "😂", "❤️", "👋", "☕", "🎶", "🔥", "✨", "🙌", "📸", "🌴", "😅")
}
