package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOutUser
import com.example.data.RandoChatRepository
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.components.AgeRangeDialog
import com.example.ui.components.GenderSearchDialog
import com.example.ui.components.SearchingQueueDialog
import com.example.ui.screens.AdminScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BlockedUsersScreen
import com.example.ui.screens.ChatListScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.EditProfileScreen
import com.example.ui.screens.PreviewModeApp
import com.example.ui.screens.RandoChatDrawerContent
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ShowcaseScreen
import com.example.ui.theme.RandoChatTheme
import com.example.viewmodel.RandoChatViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private sealed interface AppDestination {
    data object Home : AppDestination
    data class Chat(val chatId: String) : AppDestination
    data object EditProfile : AppDestination
    data object BlockedUsers : AppDestination
    data object Settings : AppDestination
    data object Showcase : AppDestination
    data object Admin : AppDestination
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RandoChatRoot()
        }
    }
}

@Composable
private fun RandoChatRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var previewMode by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            if (auth.currentUser != null) {
                previewMode = false
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    val user = currentUser
    when {
        user != null -> key(user.uid) {
            AuthenticatedRandoChatApp(
                currentUserId = user.uid,
                displayNameHint = user.displayName,
                userEmail = user.email,
                isEmailVerified = user.isEmailVerified,
            )
        }
        previewMode -> PreviewModeApp(
            onExitToSignIn = { previewMode = false },
        )
        else -> RandoChatTheme(darkTheme = false) {
            AuthScreen(
                onAuthSuccess = {
                    previewMode = false
                    currentUser = Firebase.auth.currentUser
                },
                onPreviewWithoutSignIn = { previewMode = true },
            )
        }
    }
}

@Composable
private fun AuthenticatedRandoChatApp(
    currentUserId: String,
    displayNameHint: String?,
    userEmail: String?,
    isEmailVerified: Boolean,
) {
    val context = LocalContext.current
    val credentialManager = remember { CredentialManager.create(context) }
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val snackbarHostState = remember { SnackbarHostState() }

    val vm: RandoChatViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                RandoChatViewModel(
                    repository = RandoChatRepository(db),
                    currentUserId = currentUserId,
                    displayNameHint = displayNameHint,
                    userEmail = userEmail,
                    isEmailVerified = isEmailVerified,
                )
            }
        },
    )

    val profileState by vm.profileState.collectAsStateWithLifecycle()
    val chatsState by vm.chatsState.collectAsStateWithLifecycle()
    val activeMessagesState by vm.activeMessagesState.collectAsStateWithLifecycle()
    val selectedFilter by vm.selectedFilter.collectAsStateWithLifecycle()
    val searchQuery by vm.searchQuery.collectAsStateWithLifecycle()
    val isSearchingQueue by vm.isSearchingQueue.collectAsStateWithLifecycle()
    val safetyReportsState by vm.safetyReportsState.collectAsStateWithLifecycle()
    val allUsersState by vm.allUsersState.collectAsStateWithLifecycle()
    val adminRecordsState by vm.adminRecordsState.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data ?: UserProfile(userId = currentUserId)
    val allChats = (chatsState as? UiState.Success)?.data.orEmpty()

    var destination by remember { mutableStateOf<AppDestination>(AppDestination.Home) }
    var showGenderDialog by remember { mutableStateOf(false) }
    var showAgeDialog by remember { mutableStateOf(false) }

    LaunchedEffect(vm) {
        vm.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(vm) {
        vm.matchedChatEvent.collect { newChatId ->
            vm.openChat(newChatId)
            destination = AppDestination.Chat(newChatId)
        }
    }

    RandoChatTheme(darkTheme = profile.darkTheme) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            gesturesEnabled = destination is AppDestination.Home,
            drawerContent = {
                RandoChatDrawerContent(
                    profile = profile,
                    isAdmin = vm.isAdmin,
                    onEditProfile = {
                        scope.launch { drawerState.close() }
                        destination = AppDestination.EditProfile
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
                        destination = AppDestination.BlockedUsers
                    },
                    onOpenSettings = {
                        scope.launch { drawerState.close() }
                        destination = AppDestination.Settings
                    },
                    onOpenAdminPanel = {
                        scope.launch { drawerState.close() }
                        if (vm.isAdmin) destination = AppDestination.Admin
                    },
                )
            },
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Crossfade(targetState = destination, label = "screenCrossfade") { dest ->
                    when (dest) {
                        is AppDestination.Home -> ChatListScreen(
                            chatsState = chatsState,
                            selectedFilter = selectedFilter,
                            searchQuery = searchQuery,
                            darkTheme = profile.darkTheme,
                            onSelectFilter = vm::selectFilter,
                            onSearchQueryChange = vm::updateSearchQuery,
                            onOpenDrawer = { scope.launch { drawerState.open() } },
                            onOpenChat = { chatId ->
                                vm.openChat(chatId)
                                destination = AppDestination.Chat(chatId)
                            },
                            onStartRandomSearch = {
                                vm.startQueueSearch(
                                    gender = profile.lookingForGender,
                                    minAge = profile.minAge,
                                    maxAge = profile.maxAge,
                                )
                            },
                            onOpenShowcase = { destination = AppDestination.Showcase },
                            onToggleDarkMode = { vm.updateSettings(darkTheme = !profile.darkTheme) },
                            onOpenSettings = { destination = AppDestination.Settings },
                            onSignOut = {
                                signOutUser(credentialManager, scope)
                            },
                        )

                        is AppDestination.Chat -> {
                            val chat = allChats.firstOrNull { it.id == dest.chatId }
                            if (chat != null) {
                                ChatScreen(
                                    chat = chat,
                                    messagesState = activeMessagesState,
                                    myNickname = profile.nickname,
                                    myInterests = profile.interests,
                                    defaultWallpaperKey = profile.wallpaperKey,
                                    readReceiptsEnabled = profile.readReceiptsEnabled,
                                    onBack = {
                                        vm.closeChat()
                                        destination = AppDestination.Home
                                    },
                                    onToggleFavorite = { vm.toggleFavorite(chat) },
                                    onSendText = { text, reply ->
                                        vm.sendTextMessage(chat.id, profile.nickname, text, reply)
                                    },
                                    onSendVoice = { duration ->
                                        vm.sendVoiceMessage(chat.id, profile.nickname, duration)
                                    },
                                    onSendPhotos = { urls ->
                                        vm.sendPhotoMessage(chat.id, profile.nickname, urls)
                                    },
                                    onRespondPhotoConsent = { msgId, accept ->
                                        vm.respondToPhotoConsent(chat.id, msgId, accept)
                                    },
                                    onUpdateWallpaper = { key ->
                                        vm.updateChatWallpaper(chat.id, key)
                                    },
                                    onClearChat = { vm.clearChat(chat.id) },
                                    onDeleteChat = {
                                        vm.deleteChat(chat.id) {
                                            vm.closeChat()
                                            destination = AppDestination.Home
                                        }
                                    },
                                    onReportUser = { reason, details ->
                                        vm.submitReport(chat.id, chat.peerName, reason, details)
                                    },
                                    onBlockUser = {
                                        vm.setBlocked(chat.id, chat.peerName, true)
                                        vm.closeChat()
                                        destination = AppDestination.Home
                                    },
                                )
                            } else {
                                LaunchedEffect(Unit) {
                                    vm.closeChat()
                                    destination = AppDestination.Home
                                }
                            }
                        }

                        is AppDestination.EditProfile -> EditProfileScreen(
                            profile = profile,
                            onBack = { destination = AppDestination.Home },
                            onSave = { nickname, age, gender, intent, zodiac, bio, interests, avatarUrl ->
                                vm.saveProfile(
                                    nickname = nickname,
                                    age = age,
                                    gender = gender,
                                    intent = intent,
                                    zodiac = zodiac,
                                    bio = bio,
                                    interests = interests,
                                    avatarUrl = avatarUrl,
                                    onSaved = { destination = AppDestination.Home },
                                )
                            },
                        )

                        is AppDestination.BlockedUsers -> BlockedUsersScreen(
                            blockedChats = allChats.filter { it.blocked },
                            onBack = { destination = AppDestination.Home },
                            onUnblock = { chat -> vm.setBlocked(chat.id, chat.peerName, false) },
                        )

                        is AppDestination.Settings -> SettingsScreen(
                            profile = profile,
                            isAdmin = vm.isAdmin,
                            onBack = { destination = AppDestination.Home },
                            onToggleDarkMode = { vm.updateSettings(darkTheme = it) },
                            onUpdateWallpaper = { vm.updateSettings(wallpaperKey = it) },
                            onToggleReadReceipts = { vm.updateSettings(readReceiptsEnabled = it) },
                            onTogglePhotoConsent = { vm.updateSettings(photoConsentRequired = it) },
                            onOpenShowcase = { destination = AppDestination.Showcase },
                            onOpenAdminPanel = { if (vm.isAdmin) destination = AppDestination.Admin },
                            onSignOut = { signOutUser(credentialManager, scope) },
                        )

                        is AppDestination.Showcase -> ShowcaseScreen(
                            onBack = { destination = AppDestination.Home },
                        )

                        is AppDestination.Admin -> {
                            if (vm.isAdmin) {
                                AdminScreen(
                                    adminEmail = userEmail.orEmpty(),
                                    reportsState = safetyReportsState,
                                    usersState = allUsersState,
                                    adminsState = adminRecordsState,
                                    onBack = { destination = AppDestination.Home },
                                    onUpdateReportStatus = vm::updateSafetyReportStatus,
                                    onDeleteReport = vm::deleteSafetyReport,
                                    onAddAdmin = vm::addAdmin,
                                    onRemoveAdmin = vm::removeAdmin,
                                )
                            } else {
                                LaunchedEffect(Unit) { destination = AppDestination.Home }
                            }
                        }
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
                    vm.updateLookingFor(gender, profile.minAge, profile.maxAge)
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
                    vm.updateLookingFor(profile.lookingForGender, minAge, maxAge)
                },
            )
        }

        if (isSearchingQueue) {
            SearchingQueueDialog(onCancel = vm::cancelQueueSearch)
        }
    }
}
