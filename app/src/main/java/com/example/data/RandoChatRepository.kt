package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class RandoChatRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUserId: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        if (expectedUserId != null && uid != expectedUserId) {
            throw IllegalStateException("Signed-in user changed; refusing cross-user operation.")
        }
        return uid
    }

    private fun nowTimeLabel(): String =
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())

    private fun Map<String, Any?>.clean(): Map<String, Any> =
        filterValues { it != null }.mapValues { it.value!! }

    // --- Observers ---

    fun observeProfile(userId: String): Flow<UserProfile?> =
        db.collection("users").document(userId)
            .snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) null
                else snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(firestoreError ?: error, OperationType.GET, "users/$userId")
                }
                throw error
            }

    fun observeChats(userId: String): Flow<List<ChatThread>> =
        db.collection("users").document(userId).collection("chats")
            .orderBy("sortOrder", Query.Direction.DESCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(ChatThread::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(firestoreError ?: error, OperationType.LIST, "users/$userId/chats")
                }
                throw error
            }

    fun observeMessages(userId: String, chatId: String): Flow<List<ChatMessage>> =
        db.collection("users").document(userId)
            .collection("chats").document(chatId)
            .collection("messages")
            .orderBy("sortOrder", Query.Direction.ASCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(
                        firestoreError ?: error,
                        OperationType.LIST,
                        "users/$userId/chats/$chatId/messages",
                    )
                }
                throw error
            }

    // --- Initial setup & seeding ---

    suspend fun ensureUserInitialized(userId: String, displayNameHint: String?): Result<Unit> {
        val userDoc = db.collection("users").document(userId)
        return try {
            val uid = requireUserId(userId)
            val snap = userDoc.get().await()
            if (!snap.exists()) {
                val safeNickname = displayNameHint?.trim()?.take(40)?.ifBlank { null } ?: "Appu kl"
                val profilePayload = mapOf(
                    "userId" to uid,
                    "nickname" to safeNickname,
                    "age" to 18L,
                    "gender" to "Man",
                    "intent" to "Make new friends",
                    "zodiac" to "Leo",
                    "bio" to "Always up for a friendly conversation, music swaps, and travel stories.",
                    "interests" to listOf("Travel", "Coffee", "Photography", "Music"),
                    "avatarUrl" to "",
                    "lookingForGender" to "Woman",
                    "minAge" to 18L,
                    "maxAge" to 28L,
                    "darkTheme" to false,
                    "wallpaperKey" to WallpaperPreset.DOODLE_WARM.key,
                    "readReceiptsEnabled" to true,
                    "photoConsentRequired" to true,
                    "seedInitialized" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).clean()
                userDoc.set(profilePayload).await()
                seedStarterChats(uid)
            } else {
                val seeded = snap.getBoolean("seedInitialized") ?: false
                if (!seeded) {
                    seedStarterChats(uid)
                    userDoc.update(
                        mapOf(
                            "seedInitialized" to true,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, userDoc.path)
            Result.failure(e)
        }
    }

    private suspend fun seedStarterChats(userId: String) {
        val batch = db.batch()
        SeedData.initialChats.forEach { seed ->
            val chatRef = db.collection("users").document(userId).collection("chats").document(seed.id)
            val chatPayload = mapOf(
                "userId" to userId,
                "peerName" to seed.peerName,
                "peerAge" to seed.peerAge,
                "peerGender" to seed.peerGender,
                "peerIntent" to seed.peerIntent,
                "peerZodiac" to seed.peerZodiac,
                "peerBio" to seed.peerBio,
                "peerInterests" to seed.peerInterests,
                "peerAvatarKey" to seed.peerAvatarKey,
                "peerPhotoUrls" to seed.peerPhotoKeys,
                "peerOnline" to seed.peerOnline,
                "peerTyping" to seed.peerTyping,
                "lastMessage" to seed.lastMessage,
                "lastMessageType" to seed.lastMessageType,
                "lastMessageTimeLabel" to seed.lastMessageTimeLabel,
                "lastMessageOutgoing" to seed.lastMessageOutgoing,
                "lastMessageRead" to seed.lastMessageRead,
                "unreadCount" to seed.unreadCount,
                "favorited" to seed.favorited,
                "blocked" to false,
                "wallpaperKey" to "default",
                "sortOrder" to seed.sortOrder,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).clean()
            batch.set(chatRef, chatPayload)

            seed.messages.forEach { msg ->
                val msgRef = chatRef.collection("messages").document(msg.id)
                val msgPayload = mapOf(
                    "userId" to userId,
                    "senderRole" to msg.senderRole,
                    "senderName" to msg.senderName,
                    "text" to msg.text,
                    "messageType" to msg.messageType,
                    "audioDurationSec" to msg.audioDurationSec,
                    "replyToId" to msg.replyToId,
                    "replySender" to msg.replySender,
                    "replyText" to msg.replyText,
                    "photoUrls" to msg.photoKeys,
                    "photosConsented" to msg.photosConsented,
                    "photosDismissed" to false,
                    "readReceipt" to msg.readReceipt,
                    "timeLabel" to msg.timeLabel,
                    "sortOrder" to msg.sortOrder,
                    "createdAt" to FieldValue.serverTimestamp(),
                ).clean()
                batch.set(msgRef, msgPayload)
            }
        }
        batch.commit().await()
    }

    // --- Profile & Preferences ---

    suspend fun updateProfile(
        userId: String,
        nickname: String,
        age: Long,
        gender: String,
        intent: String,
        zodiac: String,
        bio: String,
        interests: List<String>,
        avatarUrl: String,
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val safeNickname = nickname.trim().take(40).ifBlank { "Anonymous" }
            val safeAge = age.coerceIn(18L, 99L)
            val safeGender = if (gender in AppConstants.GENDERS_PROFILE) gender else "Man"
            db.collection("users").document(uid).update(
                mapOf(
                    "nickname" to safeNickname,
                    "age" to safeAge,
                    "gender" to safeGender,
                    "intent" to intent.trim().take(60),
                    "zodiac" to zodiac.trim().take(30),
                    "bio" to bio.trim().take(240),
                    "interests" to interests.take(16),
                    "avatarUrl" to avatarUrl.take(1000),
                    "updatedAt" to FieldValue.serverTimestamp(),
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

    suspend fun updateLookingFor(
        userId: String,
        gender: String,
        minAge: Long,
        maxAge: Long,
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val safeGender = if (gender in AppConstants.GENDERS_LOOKING_FOR) gender else "All genders"
            val safeMin = minAge.coerceIn(18L, 99L)
            val safeMax = maxAge.coerceIn(safeMin, 99L)
            db.collection("users").document(uid).update(
                mapOf(
                    "lookingForGender" to safeGender,
                    "minAge" to safeMin,
                    "maxAge" to safeMax,
                    "updatedAt" to FieldValue.serverTimestamp(),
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

    suspend fun updateSettings(
        userId: String,
        darkTheme: Boolean? = null,
        wallpaperKey: String? = null,
        readReceiptsEnabled: Boolean? = null,
        photoConsentRequired: Boolean? = null,
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val payload = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            if (darkTheme != null) payload["darkTheme"] = darkTheme
            if (wallpaperKey != null) payload["wallpaperKey"] = wallpaperKey.take(40)
            if (readReceiptsEnabled != null) payload["readReceiptsEnabled"] = readReceiptsEnabled
            if (photoConsentRequired != null) payload["photoConsentRequired"] = photoConsentRequired
            db.collection("users").document(uid).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Matchmaking ---

    suspend fun createMatchFromQueue(
        userId: String,
        lookingForGender: String,
        minAge: Long,
        maxAge: Long,
    ): Result<String> {
        val ticketId = "t_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val ticketPath = "users/$userId/queue/$ticketId"
        return try {
            val uid = requireUserId(userId)
            val safeGender = if (lookingForGender in AppConstants.GENDERS_LOOKING_FOR) lookingForGender else "All genders"
            val safeMin = minAge.coerceIn(18L, 99L)
            val safeMax = maxAge.coerceIn(safeMin, 99L)

            val candidate = SeedData.matchPool.firstOrNull { seed ->
                (safeGender == "All genders" || seed.peerGender.equals(safeGender, ignoreCase = true))
            } ?: SeedData.matchPool.random()

            val chatId = "chat_match_${UUID.randomUUID().toString().replace("-", "").take(10)}"
            val ticketRef = db.collection("users").document(uid).collection("queue").document(ticketId)
            val chatRef = db.collection("users").document(uid).collection("chats").document(chatId)
            val msgRef = chatRef.collection("messages").document("m_init")

            val peerAge = candidate.peerAge.coerceIn(safeMin, safeMax)
            val sortOrder = System.currentTimeMillis() / 1000L

            val batch = db.batch()
            batch.set(
                ticketRef,
                mapOf(
                    "userId" to uid,
                    "lookingForGender" to safeGender,
                    "minAge" to safeMin,
                    "maxAge" to safeMax,
                    "status" to "matched",
                    "matchedChatId" to chatId,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.set(
                chatRef,
                mapOf(
                    "userId" to uid,
                    "peerName" to candidate.peerName,
                    "peerAge" to peerAge,
                    "peerGender" to candidate.peerGender,
                    "peerIntent" to candidate.peerIntent,
                    "peerZodiac" to candidate.peerZodiac,
                    "peerBio" to candidate.peerBio,
                    "peerInterests" to candidate.peerInterests,
                    "peerAvatarKey" to candidate.peerAvatarKey,
                    "peerPhotoUrls" to candidate.peerPhotoKeys,
                    "peerOnline" to true,
                    "peerTyping" to false,
                    "lastMessage" to candidate.lastMessage,
                    "lastMessageType" to "text",
                    "lastMessageTimeLabel" to nowTimeLabel(),
                    "lastMessageOutgoing" to false,
                    "lastMessageRead" to false,
                    "unreadCount" to 1L,
                    "favorited" to false,
                    "blocked" to false,
                    "wallpaperKey" to "default",
                    "sortOrder" to sortOrder,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.set(
                msgRef,
                mapOf(
                    "userId" to uid,
                    "senderRole" to "peer",
                    "senderName" to candidate.peerName,
                    "text" to candidate.messages.first().text,
                    "messageType" to "text",
                    "audioDurationSec" to 0L,
                    "replyToId" to "",
                    "replySender" to "",
                    "replyText" to "",
                    "photoUrls" to emptyList<String>(),
                    "photosConsented" to false,
                    "photosDismissed" to false,
                    "readReceipt" to "read",
                    "timeLabel" to nowTimeLabel(),
                    "sortOrder" to 10L,
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(chatId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ticketPath)
            Result.failure(e)
        }
    }

    // --- Chat actions ---

    suspend fun markChatRead(userId: String, chatId: String): Result<Unit> {
        val path = "users/$userId/chats/$chatId"
        return try {
            val uid = requireUserId(userId)
            db.collection("users").document(uid).collection("chats").document(chatId).update(
                mapOf(
                    "unreadCount" to 0L,
                    "peerTyping" to false,
                    "updatedAt" to FieldValue.serverTimestamp(),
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

    suspend fun toggleFavorite(userId: String, chatId: String, favorited: Boolean): Result<Unit> {
        val path = "users/$userId/chats/$chatId"
        return try {
            val uid = requireUserId(userId)
            db.collection("users").document(uid).collection("chats").document(chatId).update(
                mapOf(
                    "favorited" to favorited,
                    "updatedAt" to FieldValue.serverTimestamp(),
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

    suspend fun setBlocked(userId: String, chatId: String, blocked: Boolean): Result<Unit> {
        val path = "users/$userId/chats/$chatId"
        return try {
            val uid = requireUserId(userId)
            db.collection("users").document(uid).collection("chats").document(chatId).update(
                mapOf(
                    "blocked" to blocked,
                    "updatedAt" to FieldValue.serverTimestamp(),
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

    suspend fun updateChatWallpaper(userId: String, chatId: String, wallpaperKey: String): Result<Unit> {
        val path = "users/$userId/chats/$chatId"
        return try {
            val uid = requireUserId(userId)
            db.collection("users").document(uid).collection("chats").document(chatId).update(
                mapOf(
                    "wallpaperKey" to wallpaperKey.take(40),
                    "updatedAt" to FieldValue.serverTimestamp(),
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

    suspend fun sendMessage(
        userId: String,
        chatId: String,
        senderName: String,
        text: String,
        messageType: String = "text",
        audioDurationSec: Long = 0L,
        replyToId: String = "",
        replySender: String = "",
        replyText: String = "",
        photoUrls: List<String> = emptyList(),
        photosConsented: Boolean = true,
    ): Result<Unit> {
        val chatPath = "users/$userId/chats/$chatId"
        return try {
            val uid = requireUserId(userId)
            val msgId = "m_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            val chatRef = db.collection("users").document(uid).collection("chats").document(chatId)
            val msgRef = chatRef.collection("messages").document(msgId)
            val timeLabel = nowTimeLabel()
            val sortOrder = System.currentTimeMillis()
            val preview = when (messageType) {
                "audio" -> "Voice note · 00:${audioDurationSec.coerceIn(1L, 59L).toString().padStart(2, '0')}"
                "photos" -> if (photoUrls.size > 1) "Sent ${photoUrls.size} photos" else "Sent a photo"
                else -> text.trim().take(400)
            }

            val batch = db.batch()
            batch.set(
                msgRef,
                mapOf(
                    "userId" to uid,
                    "senderRole" to "me",
                    "senderName" to senderName.take(50).ifBlank { "You" },
                    "text" to text.trim().take(1500),
                    "messageType" to messageType,
                    "audioDurationSec" to audioDurationSec.coerceIn(0L, 600L),
                    "replyToId" to replyToId.take(128),
                    "replySender" to replySender.take(50),
                    "replyText" to replyText.take(300),
                    "photoUrls" to photoUrls.take(10),
                    "photosConsented" to photosConsented,
                    "photosDismissed" to false,
                    "readReceipt" to "read",
                    "timeLabel" to timeLabel,
                    "sortOrder" to sortOrder,
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.update(
                chatRef,
                mapOf(
                    "lastMessage" to preview,
                    "lastMessageType" to messageType,
                    "lastMessageTimeLabel" to timeLabel,
                    "lastMessageOutgoing" to true,
                    "lastMessageRead" to true,
                    "unreadCount" to 0L,
                    "peerTyping" to false,
                    "sortOrder" to sortOrder / 1000L,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, chatPath)
            Result.failure(e)
        }
    }

    suspend fun updatePhotoConsent(
        userId: String,
        chatId: String,
        messageId: String,
        consented: Boolean,
        dismissed: Boolean,
    ): Result<Unit> {
        val path = "users/$userId/chats/$chatId/messages/$messageId"
        return try {
            val uid = requireUserId(userId)
            db.collection("users").document(uid)
                .collection("chats").document(chatId)
                .collection("messages").document(messageId)
                .update(
                    mapOf(
                        "photosConsented" to consented,
                        "photosDismissed" to dismissed,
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

    suspend fun clearChat(userId: String, chatId: String): Result<Unit> {
        val path = "users/$userId/chats/$chatId/messages"
        return try {
            val uid = requireUserId(userId)
            val chatRef = db.collection("users").document(uid).collection("chats").document(chatId)
            val messages = chatRef.collection("messages").get().await()
            val batch = db.batch()
            messages.documents.forEach { batch.delete(it.reference) }
            batch.update(
                chatRef,
                mapOf(
                    "lastMessage" to "Chat cleared",
                    "lastMessageType" to "text",
                    "lastMessageTimeLabel" to nowTimeLabel(),
                    "lastMessageOutgoing" to false,
                    "lastMessageRead" to true,
                    "unreadCount" to 0L,
                    "peerTyping" to false,
                    "sortOrder" to System.currentTimeMillis() / 1000L,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteChat(userId: String, chatId: String): Result<Unit> {
        val path = "users/$userId/chats/$chatId"
        return try {
            val uid = requireUserId(userId)
            val chatRef = db.collection("users").document(uid).collection("chats").document(chatId)
            val messages = chatRef.collection("messages").get().await()
            val batch = db.batch()
            messages.documents.forEach { batch.delete(it.reference) }
            batch.delete(chatRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun submitReport(
        userId: String,
        chatId: String,
        peerName: String,
        reason: String,
        details: String,
    ): Result<Unit> {
        val reportId = "r_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val path = "users/$userId/reports/$reportId"
        return try {
            val uid = requireUserId(userId)
            val safePeer = peerName.take(50).ifBlank { "Anonymous" }
            val safeReason = reason.take(80).ifBlank { "Other" }
            val safeDetails = details.trim().take(500)
            val batch = db.batch()
            batch.set(
                db.collection("users").document(uid).collection("reports").document(reportId),
                mapOf(
                    "userId" to uid,
                    "chatId" to chatId.take(128),
                    "peerName" to safePeer,
                    "reason" to safeReason,
                    "details" to safeDetails,
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.set(
                db.collection("safety_reports").document(reportId),
                mapOf(
                    "userId" to uid,
                    "chatId" to chatId.take(128),
                    "peerName" to safePeer,
                    "reason" to safeReason,
                    "details" to safeDetails,
                    "status" to "open",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- Admin moderation operations (gated by firestore.rules isAdmin()) ---

    fun observeSafetyReports(adminUserId: String): Flow<List<SafetyReport>> =
        db.collection("safety_reports")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(SafetyReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == adminUserId) {
                    handleFirestoreError(firestoreError ?: error, OperationType.LIST, "safety_reports")
                }
                throw error
            }

    fun observeAllUsers(adminUserId: String): Flow<List<UserProfile>> =
        db.collection("users")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt?.seconds ?: 0L }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == adminUserId) {
                    handleFirestoreError(firestoreError ?: error, OperationType.LIST, "users")
                }
                throw error
            }

    fun observeAdminRecords(adminUserId: String): Flow<List<AdminRecord>> =
        db.collection("admins")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(AdminRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == adminUserId) {
                    handleFirestoreError(firestoreError ?: error, OperationType.LIST, "admins")
                }
                throw error
            }

    suspend fun updateSafetyReportStatus(reportId: String, status: String): Result<Unit> {
        val path = "safety_reports/$reportId"
        return try {
            requireUserId()
            require(status in listOf("open", "reviewed", "resolved")) { "Invalid report status" }
            db.collection("safety_reports").document(reportId).update(
                mapOf(
                    "status" to status,
                    "updatedAt" to FieldValue.serverTimestamp(),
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

    suspend fun deleteSafetyReport(reportId: String): Result<Unit> {
        val path = "safety_reports/$reportId"
        return try {
            requireUserId()
            db.collection("safety_reports").document(reportId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addAdminRecord(adminUid: String, email: String): Result<Unit> {
        val safeUid = adminUid.trim()
        val path = "admins/$safeUid"
        return try {
            val actorUid = requireUserId()
            require(safeUid.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$"))) { "Invalid Firebase UID format" }
            val safeEmail = email.trim().lowercase(Locale.US)
            require(safeEmail.length in 3..120 && safeEmail.contains("@")) { "Enter a valid email address" }
            db.collection("admins").document(safeUid).set(
                mapOf(
                    "email" to safeEmail,
                    "addedBy" to actorUid,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun removeAdminRecord(adminUid: String): Result<Unit> {
        val path = "admins/$adminUid"
        return try {
            requireUserId()
            db.collection("admins").document(adminUid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
