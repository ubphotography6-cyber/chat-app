package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SentimentSatisfiedAlt
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AppConstants
import com.example.data.ChatMessage
import com.example.data.ChatThread
import com.example.data.CloudinaryUploader
import com.example.data.UiState
import com.example.ui.components.DoodleWallpaperBackground
import com.example.ui.components.PeerAvatar
import com.example.ui.components.PhotoAssetImage
import com.example.ui.components.PhotosGalleryDialog
import com.example.ui.components.ProfileBottomSheet
import com.example.ui.components.ReportUserDialog
import com.example.ui.components.TalkDetailsDialog
import com.example.ui.components.WallpaperPickerDialog
import com.example.ui.theme.BrandOrange
import com.example.ui.theme.HeartRed
import com.example.ui.theme.LocalRandoChatColors
import com.example.ui.theme.OnlineGreen
import com.example.ui.theme.ReadTickBlue
import com.example.ui.theme.TypingGreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Exact 1-on-1 Chat & Overflow Menu Template:
 * Overflow order: View Contact, Talk Details, Wallpaper, Photos, Clear Chat, Delete Chat, Report User, Block User.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    chat: ChatThread,
    messagesState: UiState<List<ChatMessage>>,
    myNickname: String,
    myInterests: List<String>,
    defaultWallpaperKey: String,
    readReceiptsEnabled: Boolean,
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit,
    onSendText: (String, ChatMessage?) -> Unit,
    onSendVoice: (Long) -> Unit,
    onSendPhotos: (List<String>) -> Unit,
    onRespondPhotoConsent: (String, Boolean) -> Unit,
    onUpdateWallpaper: (String) -> Unit,
    onClearChat: () -> Unit,
    onDeleteChat: () -> Unit,
    onReportUser: (String, String) -> Unit,
    onBlockUser: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val extras = LocalRandoChatColors.current

    var inputText by remember { mutableStateOf("") }
    var replyTarget by remember { mutableStateOf<ChatMessage?>(null) }
    var showEmojiBar by remember { mutableStateOf(false) }
    var isRecording by remember { mutableStateOf(false) }
    var recordSeconds by remember { mutableIntStateOf(0) }
    var playingMessageId by remember { mutableStateOf<String?>(null) }

    var menuExpanded by remember { mutableStateOf(false) }
    var showProfileSheet by remember { mutableStateOf(false) }
    var showTalkDetails by remember { mutableStateOf(false) }
    var showWallpaperDialog by remember { mutableStateOf(false) }
    var showPhotosDialog by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }

    val effectiveWallpaper = if (chat.wallpaperKey == "default") defaultWallpaperKey else chat.wallpaperKey
    val currentMessages = (messagesState as? UiState.Success)?.data.orEmpty()
    val listState = rememberLazyListState()

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 4),
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val uploaded = uris.map { uri -> CloudinaryUploader.uploadImageUri(context, uri) }
                onSendPhotos(uploaded)
            }
        }
    }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            recordSeconds = 0
            while (isRecording && recordSeconds < 59) {
                delay(1000L)
                recordSeconds++
            }
        }
    }

    LaunchedEffect(currentMessages.size) {
        if (currentMessages.isNotEmpty()) {
            listState.animateScrollToItem(currentMessages.lastIndex)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("chat_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                        )
                    }
                },
                title = {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showProfileSheet = true }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PeerAvatar(
                            avatarKey = chat.peerAvatarKey,
                            name = chat.peerName,
                            size = 40.dp,
                            showOnlineDot = chat.peerOnline,
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = chat.peerName,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = when {
                                    chat.peerTyping -> stringResource(R.string.status_typing)
                                    chat.peerOnline -> stringResource(R.string.status_online)
                                    else -> "Recently active"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = when {
                                    chat.peerTyping -> TypingGreen
                                    chat.peerOnline -> OnlineGreen
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier.testTag("chat_favorite_button"),
                    ) {
                        Icon(
                            imageVector = if (chat.favorited) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            contentDescription = "Toggle favorite",
                            tint = if (chat.favorited) HeartRed else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier.testTag("chat_overflow_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MoreVert,
                                contentDescription = "Chat options",
                            )
                        }
                        // Exact required menu item order
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.menu_view_contact)) },
                                onClick = {
                                    menuExpanded = false
                                    showProfileSheet = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.menu_talk_details)) },
                                onClick = {
                                    menuExpanded = false
                                    showTalkDetails = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.menu_wallpaper)) },
                                onClick = {
                                    menuExpanded = false
                                    showWallpaperDialog = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.menu_photos)) },
                                onClick = {
                                    menuExpanded = false
                                    showPhotosDialog = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.menu_clear_chat)) },
                                onClick = {
                                    menuExpanded = false
                                    onClearChat()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.menu_delete_chat)) },
                                onClick = {
                                    menuExpanded = false
                                    onDeleteChat()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.menu_report_user)) },
                                onClick = {
                                    menuExpanded = false
                                    showReportDialog = true
                                },
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        stringResource(R.string.menu_block_user),
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onBlockUser()
                                },
                            )
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        DoodleWallpaperBackground(
            wallpaperKey = effectiveWallpaper,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                when (messagesState) {
                    is UiState.Loading -> Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = BrandOrange)
                    }

                    is UiState.Error -> Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(messagesState.message, color = MaterialTheme.colorScheme.error)
                    }

                    is UiState.Success -> {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(messagesState.data, key = { it.id }) { msg ->
                                MessageBubbleItem(
                                    message = msg,
                                    peerName = chat.peerName,
                                    isPlayingAudio = playingMessageId == msg.id,
                                    showReadReceipts = readReceiptsEnabled,
                                    onToggleAudio = {
                                        playingMessageId = if (playingMessageId == msg.id) null else msg.id
                                    },
                                    onReply = { replyTarget = msg },
                                    onConsentResponse = { accept ->
                                        onRespondPhotoConsent(msg.id, accept)
                                    },
                                )
                            }
                        }
                    }
                }

                // Quoted reply banner
                AnimatedVisibility(visible = replyTarget != null) {
                    replyTarget?.let { target ->
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 2.dp),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(34.dp)
                                        .clip(CircleShape)
                                        .background(BrandOrange),
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = target.senderName,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = BrandOrange,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = if (target.messageType == "audio") "Voice message" else target.text,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(onClick = { replyTarget = null }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Cancel reply", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }

                // Quick emoji bar
                AnimatedVisibility(visible = showEmojiBar) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(AppConstants.QUICK_EMOJIS) { emoji ->
                                Surface(
                                    onClick = { inputText += emoji },
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                ) {
                                    Text(
                                        text = emoji,
                                        fontSize = 20.sp,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                // Bottom Input Bar: Emoji, "Type a message" pill, paperclip, orange mic/send button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = if (extras.isDark) Color(0xFF1F2C34) else Color.White,
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = { showEmojiBar = !showEmojiBar },
                                modifier = Modifier.testTag("chat_emoji_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.SentimentSatisfiedAlt,
                                    contentDescription = "Emoji",
                                    tint = if (showEmojiBar) BrandOrange else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            if (isRecording) {
                                Text(
                                    text = "Recording 00:${recordSeconds.toString().padStart(2, '0')}...",
                                    color = HeartRed,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f),
                                )
                            } else {
                                Box(
                                    modifier = Modifier.weight(1f),
                                    contentAlignment = Alignment.CenterStart,
                                ) {
                                    if (inputText.isEmpty()) {
                                        Text(
                                            text = stringResource(R.string.input_type_message),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            style = MaterialTheme.typography.bodyLarge,
                                        )
                                    }
                                    BasicTextField(
                                        value = inputText,
                                        onValueChange = { inputText = it },
                                        textStyle = TextStyle(
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontSize = 15.5.sp,
                                        ),
                                        cursorBrush = SolidColor(BrandOrange),
                                        maxLines = 4,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("chat_message_input"),
                                    )
                                }
                            }

                            IconButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier.testTag("chat_attach_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AttachFile,
                                    contentDescription = "Attach photos",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Surface(
                        onClick = {
                            when {
                                isRecording -> {
                                    val sec = recordSeconds.coerceAtLeast(1)
                                    isRecording = false
                                    onSendVoice(sec.toLong())
                                }
                                inputText.isNotBlank() -> {
                                    val text = inputText
                                    val target = replyTarget
                                    inputText = ""
                                    replyTarget = null
                                    showEmojiBar = false
                                    onSendText(text, target)
                                }
                                else -> {
                                    isRecording = true
                                }
                            }
                        },
                        shape = CircleShape,
                        color = if (isRecording) HeartRed else BrandOrange,
                        shadowElevation = 3.dp,
                        modifier = Modifier
                            .size(50.dp)
                            .testTag("chat_send_mic_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = when {
                                    isRecording -> Icons.Filled.Stop
                                    inputText.isNotBlank() -> Icons.AutoMirrored.Filled.Send
                                    else -> Icons.Filled.Mic
                                },
                                contentDescription = if (inputText.isNotBlank()) "Send" else "Voice message",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showProfileSheet) {
        ProfileBottomSheet(chat = chat, onDismiss = { showProfileSheet = false })
    }
    if (showTalkDetails) {
        TalkDetailsDialog(
            chat = chat,
            messages = currentMessages,
            myInterests = myInterests,
            onDismiss = { showTalkDetails = false },
        )
    }
    if (showWallpaperDialog) {
        WallpaperPickerDialog(
            currentKey = effectiveWallpaper,
            onDismiss = { showWallpaperDialog = false },
            onSelect = { key ->
                onUpdateWallpaper(key)
                showWallpaperDialog = false
            },
        )
    }
    if (showPhotosDialog) {
        PhotosGalleryDialog(
            chat = chat,
            messages = currentMessages,
            onDismiss = { showPhotosDialog = false },
        )
    }
    if (showReportDialog) {
        ReportUserDialog(
            peerName = chat.peerName,
            onDismiss = { showReportDialog = false },
            onSubmit = { reason, details ->
                showReportDialog = false
                onReportUser(reason, details)
            },
        )
    }
}

@Composable
private fun MessageBubbleItem(
    message: ChatMessage,
    peerName: String,
    isPlayingAudio: Boolean,
    showReadReceipts: Boolean,
    onToggleAudio: () -> Unit,
    onReply: () -> Unit,
    onConsentResponse: (Boolean) -> Unit,
) {
    val extras = LocalRandoChatColors.current
    val isMe = message.senderRole == "me"
    val bubbleColor = if (isMe) extras.bubbleOutgoing else extras.bubbleIncoming
    val textColor = if (isMe) extras.onBubbleOutgoing else MaterialTheme.colorScheme.onSurface
    val timeColor = if (isMe) extras.bubbleTimeOutgoing else extras.bubbleTimeIncoming

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMe) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            color = bubbleColor,
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isMe) 18.dp else 4.dp,
                bottomEnd = if (isMe) 4.dp else 18.dp,
            ),
            shadowElevation = 0.8.dp,
            modifier = Modifier
                .widthIn(max = 292.dp)
                .clickable(onClick = onReply),
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                // Quoted reply block with left accent bar
                if (message.replyText.isNotBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.Black.copy(alpha = if (extras.isDark) 0.22f else 0.05f))
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(30.dp)
                                .clip(CircleShape)
                                .background(BrandOrange),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = message.replySender.ifBlank { peerName },
                                style = MaterialTheme.typography.labelSmall,
                                color = BrandOrange,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = message.replyText,
                                style = MaterialTheme.typography.bodySmall,
                                color = textColor.copy(alpha = 0.8f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }

                when (message.messageType) {
                    "audio" -> {
                        VoiceMessageRow(
                            durationSec = message.audioDurationSec.coerceAtLeast(1L),
                            isPlaying = isPlayingAudio,
                            accent = if (isMe && extras.isDark) Color(0xFFA7F3D0) else BrandOrange,
                            textColor = textColor,
                            onTogglePlay = onToggleAudio,
                        )
                    }

                    "photos" -> {
                        if (!message.photosConsented && !isMe) {
                            // Inline Consent Card: "[Name] sent you photos" / "Not now" / "Show photos"
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(BrandOrange.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.PhotoLibrary,
                                            contentDescription = null,
                                            tint = BrandOrange,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = if (message.photosDismissed) "Photos hidden" else "$peerName sent you photos",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = textColor,
                                    )
                                }
                                if (!message.photosDismissed) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = { onConsentResponse(false) },
                                            shape = RoundedCornerShape(999.dp),
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                            modifier = Modifier.testTag("photo_consent_not_now"),
                                        ) {
                                            Text(stringResource(R.string.action_not_now), style = MaterialTheme.typography.labelMedium)
                                        }
                                        Button(
                                            onClick = { onConsentResponse(true) },
                                            shape = RoundedCornerShape(999.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = BrandOrange),
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                            modifier = Modifier.testTag("photo_consent_show"),
                                        ) {
                                            Text(
                                                stringResource(R.string.action_show_photos),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = Color.White,
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                message.photoUrls.take(3).forEach { key ->
                                    PhotoAssetImage(
                                        keyOrUrl = key,
                                        contentDescription = "Shared photo",
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1f)
                                            .clip(RoundedCornerShape(12.dp)),
                                    )
                                }
                            }
                        }
                    }

                    else -> {
                        Text(
                            text = message.text,
                            style = MaterialTheme.typography.bodyLarge,
                            color = textColor,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = message.timeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = timeColor,
                    )
                    if (isMe && showReadReceipts) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Filled.DoneAll,
                            contentDescription = "Read receipt",
                            tint = if (message.readReceipt == "read") ReadTickBlue else timeColor,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VoiceMessageRow(
    durationSec: Long,
    isPlaying: Boolean,
    accent: Color,
    textColor: Color,
    onTogglePlay: () -> Unit,
) {
    val heights = remember { listOf(8, 16, 22, 12, 26, 18, 10, 24, 20, 14, 28, 16, 11, 19, 13, 21, 9) }
    var activeBars by remember(isPlaying) { mutableIntStateOf(if (isPlaying) 1 else 0) }

    LaunchedEffect(isPlaying) {
        if (isPlaying) {
            for (i in 1..heights.size) {
                activeBars = i
                delay((durationSec * 1000L / heights.size).coerceIn(120L, 650L))
            }
            onTogglePlay()
        }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        IconButton(
            onClick = onTogglePlay,
            modifier = Modifier
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.16f)),
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = if (isPlaying) "Pause voice note" else "Play voice note",
                tint = accent,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.5.dp),
            modifier = Modifier.weight(1f),
        ) {
            heights.forEachIndexed { idx, h ->
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(h.dp)
                        .clip(CircleShape)
                        .background(
                            if (idx < activeBars) accent else textColor.copy(alpha = 0.32f)
                        ),
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "00:${durationSec.toString().padStart(2, '0')}",
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            fontWeight = FontWeight.Medium,
        )
    }
}
