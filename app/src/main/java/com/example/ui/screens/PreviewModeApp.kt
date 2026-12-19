package com.example.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.ChatFilter
import com.example.data.ChatMessage
import com.example.data.ChatThread
import com.example.data.SeedData
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.components.AgeRangeDialog
import com.example.ui.components.GenderSearchDialog
import com.example.ui.components.SearchingQueueDialog
import com.example.ui.theme.RandoChatTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private sealed interface PreviewDestination {
    data object Home : PreviewDestination
    data class Chat(val chatId: String) : PreviewDestination
    data object EditProfile : PreviewDestination
    data object BlockedUsers : PreviewDestination
    data object Settings : PreviewDestination
    data object Showcase : PreviewDestination
}

/**
 * Fully interactive in-memory preview mode so users can test every screen and flow
 * without signing in. Zero Firestore reads or writes occur in this mode.
 */
@Composable
fun PreviewModeApp(
    onExitToSignIn: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val snackbarHostState = remember { SnackbarHostState() }

    var profile by remember {
        mutableStateOf(
            UserProfile(
                userId = "preview_local",
                nickname = "Appu kl",
                age = 18L,
                gender = "Man",
                lookingForGender = "Woman",
                minAge = 18L,
                maxAge = 28L,
                darkTheme = false,
            )
        )
    }

    var chats by remember {
        mutableStateOf(
            SeedData.initialChats.map { seed ->
                ChatThread(
                    id = seed.id,
                    userId = "preview_local",
                    peerName = seed.peerName,
                    peerAge = seed.peerAge,
                    peerGender = seed.peerGender,
                    peerIntent = seed.peerIntent,
                    peerZodiac = seed.peerZodiac,
                    peerBio = seed.peerBio,
                    peerInterests = seed.peerInterests,
                    peerAvatarKey = seed.peerAvatarKey,
                    peerPhotoUrls = seed.peerPhotoKeys,
                    peerOnline = seed.peerOnline,
                    peerTyping = seed.peerTyping,
                    lastMessage = seed.lastMessage,
                    lastMessageType = seed.lastMessageType,
                    lastMessageTimeLabel = seed.lastMessageTimeLabel,
                    lastMessageOutgoing = seed.lastMessageOutgoing,
                    lastMessageRead = seed.lastMessageRead,
                    unreadCount = seed.unreadCount,
                    favorited = seed.favorited,
                    blocked = false,
                    wallpaperKey = "default",
                    sortOrder = seed.sortOrder,
                )
            }
        )
    }

    val messagesByChat = remember {
        mutableStateMapOf<String, List<ChatMessage>>().apply {
            SeedData.initialChats.forEach { seed ->
                put(
                    seed.id,
                    seed.messages.map { m ->
                        ChatMessage(
                            id = m.id,
                            userId = "preview_local",
                            senderRole = m.senderRole,
                            senderName = m.senderName,
                            text = m.text,
                            messageType = m.messageType,
                            audioDurationSec = m.audioDurationSec,
                            replyToId = m.replyToId,
                            replySender = m.replySender,
                            replyText = m.replyText,
                            photoUrls = m.photoKeys,
                            photosConsented = m.photosConsented,
                            photosDismissed = false,
                            readReceipt = m.readReceipt,
                            timeLabel = m.timeLabel,
                            sortOrder = m.sortOrder,
                        )
                    },
                )
            }
        }
    }

    var selectedFilter by remember { mutableStateOf(ChatFilter.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var destination by remember { mutableStateOf<PreviewDestination>(PreviewDestination.Home) }
    var showGenderDialog by remember { mutableStateOf(false) }
    var showAgeDialog by remember { mutableStateOf(false) }
    var isSearchingQueue by remember { mutableStateOf(false) }

    fun nowLabel(): String = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())

    LaunchedEffect(Unit) {
        snackbarHostState.showSnackbar("Preview mode active · Sign in anytime to sync")
    }

    LaunchedEffect(isSearchingQueue) {
        if (isSearchingQueue) {
            delay(1800L)
            if (isSearchingQueue) {
                val candidate = SeedData.matchPool.firstOrNull {
                    profile.lookingForGender == "All genders" ||
                        it.peerGender.equals(profile.lookingForGender, ignoreCase = true)
                } ?: SeedData.matchPool.random()
                val newId = "preview_match_${UUID.randomUUID().toString().take(6)}"
                val newThread = ChatThread(
                    id = newId,
                    userId = "preview_local",
                    peerName = candidate.peerName,
                    peerAge = candidate.peerAge.coerceIn(profile.minAge, profile.maxAge),
                    peerGender = candidate.peerGender,
                    peerIntent = candidate.peerIntent,
                    peerZodiac = candidate.peerZodiac,
                    peerBio = candidate.peerBio,
                    peerInterests = candidate.peerInterests,
                    peerAvatarKey = candidate.peerAvatarKey,
                    peerPhotoUrls = candidate.peerPhotoKeys,
                    peerOnline = true,
                    peerTyping = false,
                    lastMessage = candidate.lastMessage,
                    lastMessageType = "text",
                    lastMessageTimeLabel = nowLabel(),
                    lastMessageOutgoing = false,
                    lastMessageRead = false,
                    unreadCount = 0L,
                    favorited = false,
                    blocked = false,
                    wallpaperKey = "default",
                    sortOrder = System.currentTimeMillis() / 1000L,
                )
                chats = listOf(newThread) + chats
                messagesByChat[newId] = candidate.messages.map { m ->
                    ChatMessage(
                        id = m.id,
                        userId = "preview_local",
                        senderRole = m.senderRole,
                        senderName = m.senderName,
                        text = m.text,
                        messageType = m.messageType,
                        timeLabel = nowLabel(),
                        sortOrder = m.sortOrder,
                    )
                }
                isSearchingQueue = false
                destination = PreviewDestination.Chat(newId)
                snackbarHostState.showSnackbar("Matched with ${candidate.peerName}! (Preview)")
            }
        }
    }

    RandoChatTheme(darkTheme = profile.darkTheme) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            gesturesEnabled = destination is PreviewDestination.Home,
            drawerContent = {
                RandoChatDrawerContent(
                    profile = profile,
                    isAdmin = false,
                    onEditProfile = {
                        scope.launch { drawerState.close() }
                        destination = PreviewDestination.EditProfile
                    },
                    onOpenGenderDialog = {
                        scope.launch { drawerState.close() }
                        showGenderDialog = true
                    },
                    onOpenAgeDialog = {
                        scope.launch { drawerState.close() }
                        showAgeDialog = true
                    },
                    onOpenBlockedUsers = {
                        scope.launch { drawerState.close() }
                        destination = PreviewDestination.BlockedUsers
                    },
                    onOpenSettings = {
                        scope.launch { drawerState.close() }
                        destination = PreviewDestination.Settings
                    },
                )
            },
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Crossfade(targetState = destination, label = "previewCrossfade") { dest ->
                    when (dest) {
                        is PreviewDestination.Home -> ChatListScreen(
                            chatsState = UiState.Success(chats.sortedByDescending { it.sortOrder }),
                            selectedFilter = selectedFilter,
                            searchQuery = searchQuery,
                            darkTheme = profile.darkTheme,
                            onSelectFilter = { selectedFilter = it },
                            onSearchQueryChange = { searchQuery = it },
                            onOpenDrawer = { scope.launch { drawerState.open() } },
                            onOpenChat = { id ->
                                chats = chats.map { if (it.id == id) it.copy(unreadCount = 0L, peerTyping = false) else it }
                                destination = PreviewDestination.Chat(id)
                            },
                            onStartRandomSearch = { isSearchingQueue = true },
                            onOpenShowcase = { destination = PreviewDestination.Showcase },
                            onToggleDarkMode = { profile = profile.copy(darkTheme = !profile.darkTheme) },
                            onOpenSettings = { destination = PreviewDestination.Settings },
                            onSignOut = onExitToSignIn,
                        )

                        is PreviewDestination.Chat -> {
                            val chat = chats.firstOrNull { it.id == dest.chatId }
                            if (chat != null) {
                                val msgs = messagesByChat[chat.id].orEmpty()
                                ChatScreen(
                                    chat = chat,
                                    messagesState = UiState.Success(msgs),
                                    myNickname = profile.nickname,
                                    myInterests = profile.interests,
                                    defaultWallpaperKey = profile.wallpaperKey,
                                    readReceiptsEnabled = profile.readReceiptsEnabled,
                                    onBack = { destination = PreviewDestination.Home },
                                    onToggleFavorite = {
                                        val next = !chat.favorited
                                        chats = chats.map { if (it.id == chat.id) it.copy(favorited = next) else it }
                                    },
                                    onSendText = { text, reply ->
                                        val t = nowLabel()
                                        val msg = ChatMessage(
                                            id = "pm_${UUID.randomUUID().toString().take(8)}",
                                            userId = "preview_local",
                                            senderRole = "me",
                                            senderName = profile.nickname,
                                            text = text.trim(),
                                            messageType = "text",
                                            replyToId = reply?.id.orEmpty(),
                                            replySender = reply?.senderName.orEmpty(),
                                            replyText = reply?.let {
                                                if (it.messageType == "audio") "Voice message" else it.text
                                            }.orEmpty(),
                                            readReceipt = "read",
                                            timeLabel = t,
                                            sortOrder = System.currentTimeMillis(),
                                        )
                                        messagesByChat[chat.id] = msgs + msg
                                        chats = chats.map {
                                            if (it.id == chat.id) it.copy(
                                                lastMessage = text.trim(),
                                                lastMessageType = "text",
                                                lastMessageTimeLabel = t,
                                                lastMessageOutgoing = true,
                                                lastMessageRead = true,
                                                sortOrder = System.currentTimeMillis() / 1000L,
                                            ) else it
                                        }
                                    },
                                    onSendVoice = { sec ->
                                        val t = nowLabel()
                                        val msg = ChatMessage(
                                            id = "pm_${UUID.randomUUID().toString().take(8)}",
                                            userId = "preview_local",
                                            senderRole = "me",
                                            senderName = profile.nickname,
                                            text = "Voice message",
                                            messageType = "audio",
                                            audioDurationSec = sec,
                                            readReceipt = "read",
                                            timeLabel = t,
                                            sortOrder = System.currentTimeMillis(),
                                        )
                                        messagesByChat[chat.id] = msgs + msg
                                        chats = chats.map {
                                            if (it.id == chat.id) it.copy(
                                                lastMessage = "Voice note · 00:${sec.toString().padStart(2, '0')}",
                                                lastMessageType = "audio",
                                                lastMessageTimeLabel = t,
                                                lastMessageOutgoing = true,
                                                sortOrder = System.currentTimeMillis() / 1000L,
                                            ) else it
                                        }
                                    },
                                    onSendPhotos = { urls ->
                                        val t = nowLabel()
                                        val msg = ChatMessage(
                                            id = "pm_${UUID.randomUUID().toString().take(8)}",
                                            userId = "preview_local",
                                            senderRole = "me",
                                            senderName = profile.nickname,
                                            text = "Sent photos",
                                            messageType = "photos",
                                            photoUrls = urls,
                                            photosConsented = true,
                                            readReceipt = "read",
                                            timeLabel = t,
                                            sortOrder = System.currentTimeMillis(),
                                        )
                                        messagesByChat[chat.id] = msgs + msg
                                        chats = chats.map {
                                            if (it.id == chat.id) it.copy(
                                                lastMessage = "Sent ${urls.size} photo(s)",
                                                lastMessageType = "photos",
                                                lastMessageTimeLabel = t,
                                                lastMessageOutgoing = true,
                                                sortOrder = System.currentTimeMillis() / 1000L,
                                            ) else it
                                        }
                                    },
                                    onRespondPhotoConsent = { msgId, accept ->
                                        messagesByChat[chat.id] = msgs.map {
                                            if (it.id == msgId) it.copy(photosConsented = accept, photosDismissed = !accept)
                                            else it
                                        }
                                    },
                                    onUpdateWallpaper = { key ->
                                        chats = chats.map { if (it.id == chat.id) it.copy(wallpaperKey = key) else it }
                                        scope.launch { snackbarHostState.showSnackbar("Wallpaper updated") }
                                    },
                                    onClearChat = {
                                        messagesByChat[chat.id] = emptyList()
                                        chats = chats.map {
                                            if (it.id == chat.id) it.copy(lastMessage = "Chat cleared", lastMessageType = "text")
                                            else it
                                        }
                                    },
                                    onDeleteChat = {
                                        chats = chats.filterNot { it.id == chat.id }
                                        messagesByChat.remove(chat.id)
                                        destination = PreviewDestination.Home
                                    },
                                    onReportUser = { _, _ ->
                                        scope.launch { snackbarHostState.showSnackbar("Report captured in preview (sign in to submit)") }
                                    },
                                    onBlockUser = {
                                        chats = chats.map { if (it.id == chat.id) it.copy(blocked = true) else it }
                                        destination = PreviewDestination.Home
                                        scope.launch { snackbarHostState.showSnackbar("${chat.peerName} blocked") }
                                    },
                                )
                            } else {
                                LaunchedEffect(Unit) { destination = PreviewDestination.Home }
                            }
                        }

                        is PreviewDestination.EditProfile -> EditProfileScreen(
                            profile = profile,
                            onBack = { destination = PreviewDestination.Home },
                            onSave = { nickname, age, gender, intent, zodiac, bio, interests, avatarUrl ->
                                profile = profile.copy(
                                    nickname = nickname.ifBlank { "Anonymous" },
                                    age = age,
                                    gender = gender,
                                    intent = intent,
                                    zodiac = zodiac,
                                    bio = bio,
                                    interests = interests,
                                    avatarUrl = avatarUrl,
                                )
                                destination = PreviewDestination.Home
                                scope.launch { snackbarHostState.showSnackbar("Profile updated (Preview)") }
                            },
                        )

                        is PreviewDestination.BlockedUsers -> BlockedUsersScreen(
                            blockedChats = chats.filter { it.blocked },
                            onBack = { destination = PreviewDestination.Home },
                            onUnblock = { chat ->
                                chats = chats.map { if (it.id == chat.id) it.copy(blocked = false) else it }
                            },
                        )

                        is PreviewDestination.Settings -> SettingsScreen(
                            profile = profile,
                            isAdmin = false,
                            onBack = { destination = PreviewDestination.Home },
                            onToggleDarkMode = { profile = profile.copy(darkTheme = it) },
                            onUpdateWallpaper = { profile = profile.copy(wallpaperKey = it) },
                            onToggleReadReceipts = { profile = profile.copy(readReceiptsEnabled = it) },
                            onTogglePhotoConsent = { profile = profile.copy(photoConsentRequired = it) },
                            onOpenShowcase = { destination = PreviewDestination.Showcase },
                            onSignOut = onExitToSignIn,
                        )

                        is PreviewDestination.Showcase -> ShowcaseScreen(
                            onBack = { destination = PreviewDestination.Home },
                        )
                    }
                }

                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 78.dp, start = 16.dp, end = 16.dp),
                )
            }
        }

        if (showGenderDialog) {
            GenderSearchDialog(
                initialGender = profile.lookingForGender,
                onDismiss = { showGenderDialog = false },
                onConfirm = { gender ->
                    showGenderDialog = false
                    profile = profile.copy(lookingForGender = gender)
                },
            )
        }

        if (showAgeDialog) {
            AgeRangeDialog(
                initialMin = profile.minAge,
                initialMax = profile.maxAge,
                onDismiss = { showAgeDialog = false },
                onConfirm = { minAge, maxAge ->
                    showAgeDialog = false
                    profile = profile.copy(minAge = minAge, maxAge = maxAge)
                },
            )
        }

        if (isSearchingQueue) {
            SearchingQueueDialog(onCancel = { isSearchingQueue = false })
        }
    }
}
