package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.firebase.UsAndOnlyRepository
import com.example.data.firebase.authStateFlow
import com.example.data.firebase.signOutWithCleanup
import com.example.data.local.AppPreferences
import com.example.data.local.LocalAppSettings
import com.example.data.model.PrivateRoom
import com.example.data.model.UiState
import com.example.ui.screens.AppLockScreen
import com.example.ui.screens.CallScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.DailyQuestionsScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.GamesScreen
import com.example.ui.screens.IncomingCallDialog
import com.example.ui.screens.LettersScreen
import com.example.ui.screens.MemoriesScreen
import com.example.ui.screens.PairingScreen
import com.example.ui.screens.PinSetupDialog
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SharedSpaceScreen
import com.example.ui.screens.WelcomeAuthScreen
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.RosePink
import com.example.ui.theme.UsAndOnlyTheme
import com.example.viewmodel.UsAndOnlyViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class AppDestination {
    DASHBOARD,
    CHAT,
    SHARED_SPACE,
    GAMES,
    PROFILE,
    MEMORIES,
    LETTERS,
    DAILY_QUESTIONS,
    CALLS,
    SETTINGS
}

private data class NavTabItem(
    val destination: AppDestination,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val PRIMARY_TABS = listOf(
    NavTabItem(AppDestination.DASHBOARD, "Home", Icons.Filled.Home, Icons.Outlined.Home),
    NavTabItem(AppDestination.CHAT, "Chat", Icons.AutoMirrored.Filled.Chat, Icons.AutoMirrored.Outlined.Chat),
    NavTabItem(AppDestination.SHARED_SPACE, "Space", Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    NavTabItem(AppDestination.GAMES, "Play", Icons.Filled.SportsEsports, Icons.Outlined.SportsEsports),
    NavTabItem(AppDestination.PROFILE, "You", Icons.Filled.Person, Icons.Outlined.Person)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            UsAndOnlyRoot()
        }
    }
}

@Composable
private fun UsAndOnlyRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val preferences = remember(context) { AppPreferences(context.applicationContext) }
    val settings by preferences.settingsFlow.collectAsStateWithLifecycle(initialValue = LocalAppSettings())
    val currentUser by Firebase.auth.authStateFlow().collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    var isUnlockedThisSession by remember { mutableStateOf(false) }

    // Track lifecycle background timestamps for auto-lock
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, settings.appLockEnabled, settings.autoLockMinutes) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    scope.launch { preferences.recordBackgroundTimestamp(System.currentTimeMillis()) }
                }
                Lifecycle.Event.ON_START -> {
                    if (settings.appLockEnabled && settings.hasPinConfigured) {
                        val elapsedMs = System.currentTimeMillis() - settings.lastBackgroundMs
                        val timeoutMs = settings.autoLockMinutes * 60_000L
                        if (settings.lastBackgroundMs > 0L && elapsedMs >= timeoutMs) {
                            isUnlockedThisSession = false
                        }
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    UsAndOnlyTheme(darkTheme = settings.darkTheme) {
        val user = currentUser
        if (user == null) {
            WelcomeAuthScreen(
                darkTheme = settings.darkTheme,
                onToggleTheme = { scope.launch { preferences.setDarkTheme(!settings.darkTheme) } },
                onAuthSuccess = { isUnlockedThisSession = true }
            )
        } else if (settings.appLockEnabled && settings.hasPinConfigured && !isUnlockedThisSession) {
            val credentialManager = remember(context) { CredentialManager.create(context) }
            AppLockScreen(
                onVerifyPin = { pin -> preferences.verifyPin(pin) },
                onUnlocked = { isUnlockedThisSession = true },
                onSignOutFallback = {
                    scope.launch { preferences.clearPin() }
                    signOutWithCleanup(credentialManager, scope)
                }
            )
        } else {
            key(user.uid) {
                AuthenticatedAppShell(
                    firebaseUser = user,
                    preferences = preferences,
                    settings = settings,
                    onRequestLockNow = { isUnlockedThisSession = false }
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedAppShell(
    firebaseUser: FirebaseUser,
    preferences: AppPreferences,
    settings: LocalAppSettings,
    onRequestLockNow: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val viewModel: UsAndOnlyViewModel = viewModel(
        key = firebaseUser.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) { "APPLICATION_KEY missing" }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                UsAndOnlyViewModel(
                    repository = UsAndOnlyRepository(db),
                    currentUserId = firebaseUser.uid,
                    initialDisplayName = firebaseUser.displayName ?: "Us & Only Member",
                    initialEmail = firebaseUser.email.orEmpty(),
                    initialPhotoUrl = firebaseUser.photoUrl?.toString()
                )
            }
        }
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val roomState by viewModel.roomState.collectAsStateWithLifecycle()
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val unreadCount by viewModel.unreadCount.collectAsStateWithLifecycle()
    val memoriesState by viewModel.memoriesState.collectAsStateWithLifecycle()
    val lettersState by viewModel.lettersState.collectAsStateWithLifecycle()
    val dailyQuestionsState by viewModel.dailyQuestionsState.collectAsStateWithLifecycle()
    val sharedItemsState by viewModel.sharedItemsState.collectAsStateWithLifecycle()
    val gameSessionsState by viewModel.gameSessionsState.collectAsStateWithLifecycle()
    val callSignalsState by viewModel.callSignalsState.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val feedback by viewModel.feedbackMessage.collectAsStateWithLifecycle()
    val activeNotif by viewModel.activeNotification.collectAsStateWithLifecycle()

    var currentDestination by remember { mutableStateOf(AppDestination.DASHBOARD) }
    var showPinSetupDialog by remember { mutableStateOf(false) }

    // Presence tracking tied to lifecycle
    val lifecycleOwner = LocalLifecycleOwner.current
    val activeRoom = (roomState as? UiState.Success)?.data
    DisposableEffect(lifecycleOwner, activeRoom?.id) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) viewModel.setOnlinePresence(true)
            else if (event == Lifecycle.Event.ON_STOP) viewModel.setOnlinePresence(false)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(feedback) {
        val msg = feedback ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearFeedback()
    }

    LaunchedEffect(activeNotif) {
        if (activeNotif != null) {
            delay(4000)
            viewModel.dismissNotification()
        }
    }

    fun performSignOut() {
        signOutWithCleanup(
            credentialManager = credentialManager,
            scope = scope,
            beforeSignOut = {
                viewModel.setOnlinePresence(false)
            }
        )
    }

    // Check for live incoming call signal from partner
    val incomingCall = (callSignalsState as? UiState.Success)?.data
        ?.firstOrNull { it.status == "ringing" && it.callerId != firebaseUser.uid }

    if (incomingCall != null) {
        IncomingCallDialog(
            signal = incomingCall,
            onAccept = {
                viewModel.updateCallStatus(incomingCall.id, "accepted")
                currentDestination = AppDestination.CALLS
            },
            onReject = {
                viewModel.updateCallStatus(incomingCall.id, "rejected")
            }
        )
    }

    when (val pState = profileState) {
        is UiState.Loading -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = ElectricViolet)
            }
        }
        is UiState.Error -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                    Text(pState.message, color = MaterialTheme.colorScheme.error)
                }
            }
        }
        is UiState.Success -> {
            val profile = pState.data
            if (profile == null || profile.activeRoomId.isBlank()) {
                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    snackbarHost = { SnackbarHost(snackbarHostState) }
                ) { _ ->
                    PairingScreen(
                        userName = profile?.name ?: (firebaseUser.displayName ?: "Friend"),
                        userEmail = profile?.email ?: firebaseUser.email.orEmpty(),
                        isBusy = busy,
                        onCreateRoom = { viewModel.createRoom() },
                        onJoinRoom = { code -> viewModel.joinRoom(code) },
                        onSignOut = { performSignOut() }
                    )
                }
            } else {
                when (val rState = roomState) {
                    is UiState.Loading -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = RosePink)
                        }
                    }
                    is UiState.Error -> {
                        PairingScreen(
                            userName = profile.name,
                            userEmail = profile.email,
                            isBusy = busy,
                            onCreateRoom = { viewModel.createRoom() },
                            onJoinRoom = { code -> viewModel.joinRoom(code) },
                            onSignOut = { performSignOut() }
                        )
                    }
                    is UiState.Success -> {
                        val room: PrivateRoom? = rState.data
                        if (room == null) {
                            PairingScreen(
                                userName = profile.name,
                                userEmail = profile.email,
                                isBusy = busy,
                                onCreateRoom = { viewModel.createRoom() },
                                onJoinRoom = { code -> viewModel.joinRoom(code) },
                                onSignOut = { performSignOut() }
                            )
                        } else {
                            // BackHandler for all secondary/sub-screens
                            val isSecondary = currentDestination !in PRIMARY_TABS.map { it.destination }
                            BackHandler(enabled = isSecondary || currentDestination != AppDestination.DASHBOARD) {
                                currentDestination = AppDestination.DASHBOARD
                            }

                            val memoriesCount = (memoriesState as? UiState.Success)?.data?.size ?: 0
                            val unreadLettersCount = (lettersState as? UiState.Success)?.data
                                ?.count { it.status == "sent" && it.senderId != firebaseUser.uid && !it.opened } ?: 0
                            val todayKey = viewModel.todayDateKey()
                            val todayAnsweredByMe = (dailyQuestionsState as? UiState.Success)?.data
                                ?.firstOrNull { it.dateKey == todayKey }
                                ?.answers?.containsKey(firebaseUser.uid) == true

                            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                                val useRail = maxWidth >= 600.dp

                                Scaffold(
                                    containerColor = MaterialTheme.colorScheme.background,
                                    contentWindowInsets = WindowInsets.safeDrawing,
                                    snackbarHost = { SnackbarHost(snackbarHostState) },
                                    bottomBar = {
                                        if (!useRail && !isSecondary) {
                                            NavigationBar(
                                                containerColor = MaterialTheme.colorScheme.surface,
                                                tonalElevation = 4.dp
                                            ) {
                                                PRIMARY_TABS.forEach { tab ->
                                                    val selected = currentDestination == tab.destination
                                                    NavigationBarItem(
                                                        selected = selected,
                                                        onClick = { currentDestination = tab.destination },
                                                        icon = {
                                                            if (tab.destination == AppDestination.CHAT && unreadCount > 0) {
                                                                BadgedBox(
                                                                    badge = {
                                                                        Badge(containerColor = RosePink, contentColor = Color.White) {
                                                                            Text(unreadCount.toString())
                                                                        }
                                                                    }
                                                                ) {
                                                                    Icon(
                                                                        if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                                        contentDescription = tab.label
                                                                    )
                                                                }
                                                            } else {
                                                                Icon(
                                                                    if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                                    contentDescription = tab.label
                                                                )
                                                            }
                                                        },
                                                        label = { Text(tab.label) },
                                                        modifier = Modifier.testTag("nav_tab_${tab.destination.name.lowercase()}")
                                                    )
                                                }
                                            }
                                        }
                                    }
                                ) { innerPadding ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(innerPadding)
                                    ) {
                                        if (useRail) {
                                            NavigationRail(
                                                containerColor = MaterialTheme.colorScheme.surface,
                                                modifier = Modifier.fillMaxHeight()
                                            ) {
                                                PRIMARY_TABS.forEach { tab ->
                                                    val selected = currentDestination == tab.destination
                                                    NavigationRailItem(
                                                        selected = selected,
                                                        onClick = { currentDestination = tab.destination },
                                                        icon = {
                                                            Icon(
                                                                if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                                contentDescription = tab.label
                                                            )
                                                        },
                                                        label = { Text(tab.label) }
                                                    )
                                                }
                                            }
                                        }

                                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                            when (currentDestination) {
                                                AppDestination.DASHBOARD -> DashboardScreen(
                                                    room = room,
                                                    currentUserId = firebaseUser.uid,
                                                    myName = profile.name,
                                                    unreadMessages = unreadCount,
                                                    memoriesCount = memoriesCount,
                                                    unreadLettersCount = unreadLettersCount,
                                                    todayDateKey = todayKey,
                                                    todayAnsweredByMe = todayAnsweredByMe,
                                                    onOpenChat = { currentDestination = AppDestination.CHAT },
                                                    onOpenMemories = { currentDestination = AppDestination.MEMORIES },
                                                    onOpenLetters = { currentDestination = AppDestination.LETTERS },
                                                    onOpenDailyQuestions = { currentDestination = AppDestination.DAILY_QUESTIONS },
                                                    onOpenGames = { currentDestination = AppDestination.GAMES },
                                                    onOpenSharedSpace = { currentDestination = AppDestination.SHARED_SPACE },
                                                    onOpenCalls = { currentDestination = AppDestination.CALLS },
                                                    onOpenSettings = { currentDestination = AppDestination.SETTINGS },
                                                    onSaveCountdown = { title, targetMs -> viewModel.saveCountdown(title, targetMs) },
                                                    onFeedback = { viewModel.showFeedback(it) }
                                                )

                                                AppDestination.CHAT -> ChatScreen(
                                                    room = room,
                                                    currentUserId = firebaseUser.uid,
                                                    messagesState = messagesState,
                                                    onSendMessage = { text, type, replyTo ->
                                                        viewModel.sendMessage(text, type, replyTo)
                                                    },
                                                    onDeleteMessage = { viewModel.deleteMessage(it) },
                                                    onBookmarkMemory = { viewModel.bookmarkMessageToMemory(it) },
                                                    onMarkRead = { viewModel.markMessagesAsRead(it) },
                                                    onTypingChange = { viewModel.setTyping(it) },
                                                    onStartAudioCall = {
                                                        viewModel.startCallSignal("audio")
                                                        currentDestination = AppDestination.CALLS
                                                    },
                                                    onStartVideoCall = {
                                                        viewModel.startCallSignal("video")
                                                        currentDestination = AppDestination.CALLS
                                                    }
                                                )

                                                AppDestination.MEMORIES -> MemoriesScreen(
                                                    currentUserId = firebaseUser.uid,
                                                    todayDateKey = todayKey,
                                                    memoriesState = memoriesState,
                                                    onAddMemory = { t, d, date -> viewModel.addMemory(t, d, date) },
                                                    onDeleteMemory = { viewModel.deleteMemory(it) },
                                                    onBack = { currentDestination = AppDestination.DASHBOARD }
                                                )

                                                AppDestination.LETTERS -> LettersScreen(
                                                    currentUserId = firebaseUser.uid,
                                                    lettersState = lettersState,
                                                    onSaveLetter = { draftId, t, c, send ->
                                                        viewModel.saveLetter(draftId, t, c, send)
                                                    },
                                                    onOpenLetter = { viewModel.openLetter(it) },
                                                    onDeleteLetter = { viewModel.deleteLetter(it) },
                                                    onBack = { currentDestination = AppDestination.DASHBOARD }
                                                )

                                                AppDestination.DAILY_QUESTIONS -> DailyQuestionsScreen(
                                                    room = room,
                                                    currentUserId = firebaseUser.uid,
                                                    todayDateKey = todayKey,
                                                    questionsState = dailyQuestionsState,
                                                    onSubmitAnswer = { dk, ans, existing ->
                                                        viewModel.submitDailyQuestionAnswer(dk, ans, existing)
                                                    },
                                                    onBack = { currentDestination = AppDestination.DASHBOARD }
                                                )

                                                AppDestination.GAMES -> GamesScreen(
                                                    room = room,
                                                    currentUserId = firebaseUser.uid,
                                                    sessionsState = gameSessionsState,
                                                    onStartRound = { viewModel.startGameRound(it) },
                                                    onSubmitResponse = { sid, resp -> viewModel.submitGameResponse(sid, resp) }
                                                )

                                                AppDestination.SHARED_SPACE -> SharedSpaceScreen(
                                                    sharedItemsState = sharedItemsState,
                                                    onAddItem = { kind, title, content, dateMs ->
                                                        viewModel.addSharedItem(kind, title, content, dateMs)
                                                    },
                                                    onToggleTodo = { viewModel.toggleTodo(it) },
                                                    onUpdateNote = { id, t, c -> viewModel.updateSharedNote(id, t, c) },
                                                    onDeleteItem = { viewModel.deleteSharedItem(it) },
                                                    onPinCountdown = { t, ms -> viewModel.saveCountdown(t, ms) }
                                                )

                                                AppDestination.CALLS -> CallScreen(
                                                    room = room,
                                                    currentUserId = firebaseUser.uid,
                                                    callSignalsState = callSignalsState,
                                                    onStartCall = { viewModel.startCallSignal(it) },
                                                    onUpdateCallStatus = { id, st -> viewModel.updateCallStatus(id, st) },
                                                    onBack = { currentDestination = AppDestination.DASHBOARD }
                                                )

                                                AppDestination.PROFILE -> ProfileScreen(
                                                    profile = profile,
                                                    room = room,
                                                    currentUserId = firebaseUser.uid,
                                                    isBusy = busy,
                                                    onSaveProfile = { n, b -> viewModel.updateProfile(n, b) },
                                                    onOpenSettings = { currentDestination = AppDestination.SETTINGS },
                                                    onLeaveRoom = { viewModel.leaveRoom() },
                                                    onSignOut = { performSignOut() },
                                                    onFeedback = { viewModel.showFeedback(it) }
                                                )

                                                AppDestination.SETTINGS -> SettingsScreen(
                                                    settings = settings,
                                                    onToggleDarkTheme = { enabled ->
                                                        scope.launch { preferences.setDarkTheme(enabled) }
                                                    },
                                                    onToggleInAppNotifications = { enabled ->
                                                        scope.launch { preferences.setInAppNotifications(enabled) }
                                                    },
                                                    onToggleAppLock = { enabled ->
                                                        scope.launch { preferences.setAppLockEnabled(enabled) }
                                                    },
                                                    onOpenPinSetup = { showPinSetupDialog = true },
                                                    onSelectAutoLockMinutes = { mins ->
                                                        scope.launch { preferences.setAutoLockMinutes(mins) }
                                                    },
                                                    onLockNow = onRequestLockNow,
                                                    onBack = { currentDestination = AppDestination.DASHBOARD }
                                                )
                                            }
                                        }
                                    }
                                }

                                // Live In-App Notification Floating Banner
                                AnimatedVisibility(
                                    visible = settings.inAppNotifications && activeNotif != null,
                                    enter = slideInVertically { -it } + fadeIn(),
                                    exit = slideOutVertically { -it } + fadeOut(),
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .statusBarsPadding()
                                        .padding(horizontal = 16.dp, vertical = 10.dp)
                                ) {
                                    val notif = activeNotif
                                    if (notif != null) {
                                        Surface(
                                            shape = RoundedCornerShape(18.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            border = BorderStroke(1.dp, RosePink.copy(alpha = 0.65f)),
                                            shadowElevation = 6.dp,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    currentDestination = when (notif.category) {
                                                        "letter" -> AppDestination.LETTERS
                                                        "memory" -> AppDestination.MEMORIES
                                                        else -> AppDestination.CHAT
                                                    }
                                                    viewModel.dismissNotification()
                                                }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                                    Icon(
                                                        imageVector = Icons.Filled.NotificationsActive,
                                                        contentDescription = null,
                                                        tint = RosePink,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                    Spacer(Modifier.width(10.dp))
                                                    Column {
                                                        Text(notif.title, style = MaterialTheme.typography.titleMedium)
                                                        Text(
                                                            notif.body,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 1
                                                        )
                                                    }
                                                }
                                                IconButton(onClick = { viewModel.dismissNotification() }) {
                                                    Icon(Icons.Filled.Close, contentDescription = "Dismiss notification")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPinSetupDialog) {
        PinSetupDialog(
            hasExistingPin = settings.hasPinConfigured,
            onVerifyCurrent = { pin -> preferences.verifyPin(pin) },
            onSaveNewPin = { newPin ->
                preferences.savePin(newPin)
                viewModel.showFeedback("4-digit App PIN saved securely on this device.")
            },
            onDismiss = { showPinSetupDialog = false }
        )
    }
}
