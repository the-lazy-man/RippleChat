package com.example.ripplechat.feature.dashboard
import com.example.ripplechat.core.common.navigation.Destination

import com.example.ripplechat.core.common.log.AppLogger
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.activity.compose.rememberLauncherForActivityResult
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import org.json.JSONObject
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.example.ripplechat.core.ui.components.Avatar
import com.example.ripplechat.core.ui.payment.UpiPayment
import com.example.ripplechat.core.ui.components.FullScreenImageViewer
import com.example.ripplechat.core.ui.components.EmptyState
import com.example.ripplechat.core.ui.components.SkeletonBlock
import com.example.ripplechat.core.ui.components.shimmerBrush
import androidx.compose.material.icons.filled.ChatBubbleOutline
import com.example.ripplechat.core.domain.model.ChatListItem
import com.example.ripplechat.core.domain.model.User
import com.example.ripplechat.feature.dashboard.DashBoardVM
import com.example.ripplechat.feature.profile.ProfileScreen
import com.example.ripplechat.feature.dashboard.AiAssistantDialog
import com.example.ripplechat.feature.profile.ProfileViewModel
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.example.ripplechat.feature.status.StatusScreen
import com.example.ripplechat.feature.status.StatusVM
import com.example.ripplechat.feature.status.StatusViewerScreen
import com.example.ripplechat.feature.status.StatusUploadDialog
import com.example.ripplechat.feature.group.NewGroupSheet
import com.example.ripplechat.core.domain.model.Status


// Main Screen with Tabs
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun DashboardScreen(
    navController: NavController,
    dashboardViewModel: DashBoardVM = hiltViewModel(),
    profileViewModel: ProfileViewModel = hiltViewModel(),
    statusViewModel: StatusVM = hiltViewModel()
) {
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 3 })
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val tabs = listOf("Chats", "Updates", "Profile")
    val showAssistant = remember { mutableStateOf(false) }
    
    // Status viewer state
    var showStatusViewer by remember { mutableStateOf(false) }
    var currentStatusList by remember { mutableStateOf<List<Status>>(emptyList()) }
    var currentStatusUser by remember { mutableStateOf("") }
    var currentStatusUserPic by remember { mutableStateOf<String?>(null) }
    
    // Status upload state
    var showStatusUpload by remember { mutableStateOf(false) }

    // New group bottom sheet
    var showNewGroupSheet by remember { mutableStateOf(false) }
    
    // QR Scanner State
    val ctx = LocalContext.current
    var scannedUserJson by remember { mutableStateOf<JSONObject?>(null) }
    var showScannedUserDialog by remember { mutableStateOf(false) }

    val scanLauncher = rememberLauncherForActivityResult(ScanContract()) { result ->
        if (result.contents != null) {
            try {
                val json = JSONObject(result.contents)
                if (json.has("uid") && json.has("name") && json.has("vpa")) {
                    scannedUserJson = json
                    showScannedUserDialog = true
                } else {
                    scope.launch { snackbarHostState.showSnackbar("Invalid QR Code") }
                }
            } catch (e: Exception) {
                scope.launch { snackbarHostState.showSnackbar("Invalid QR Code format") }
            }
        }
    }

    val chatList by dashboardViewModel.chatList.collectAsStateWithLifecycle()

    val selectedChats = remember { mutableStateListOf<String>() }

    // Sync contact UIDs with StatusVM for status updates
    LaunchedEffect(chatList) {
        val contactIds = chatList.filter { !it.isGroup && it.peerUid.isNotBlank() }.map { it.peerUid }
        statusViewModel.startListeningContactStatuses(contactIds)
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            if (selectedChats.isNotEmpty()) {
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = { selectedChats.clear() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Clear Selection")
                        }
                    },
                    title = { Text(selectedChats.size.toString()) },
                    actions = {
                        IconButton(onClick = {
                            selectedChats.clear()
                        }) {
                            Icon(Icons.Default.PushPin, contentDescription = "Pin Chat")
                        }
                        IconButton(onClick = {
                            selectedChats.forEach { uid ->
                                val isMuted = dashboardViewModel.mutedUsers.value.contains(uid)
                                if (isMuted) dashboardViewModel.unmuteUser(uid)
                                else dashboardViewModel.muteUser(uid)
                            }
                            selectedChats.clear()
                        }) {
                            Icon(Icons.Default.NotificationsOff, contentDescription = "Mute Chat")
                        }
                        IconButton(onClick = {
                            selectedChats.forEach { uid ->
                                dashboardViewModel.removeContact(uid)
                            }
                            selectedChats.clear()
                        }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete Chat")
                        }
                    },
                    colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                )
            } else {
                TopAppBar(
                    title = { Text("Ripple Chat") },
                    actions = {
                        IconButton(onClick = { showNewGroupSheet = true }) {
                            Icon(Icons.Default.GroupAdd, contentDescription = "Create Group")
                        }
                        IconButton(onClick = {
                            val options = ScanOptions()
                            options.setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                            options.setPrompt("Scan RippleChat QR Code")
                            options.setCameraId(0)
                            options.setBeepEnabled(false)
                            options.setBarcodeImageEnabled(false)
                            // Lock the scanner to a consistent portrait orientation (like
                            // GPay/Paytm). With orientationLocked=false the camera preview
                            // could appear rotated relative to how the device is held.
                            options.setOrientationLocked(true)
                            scanLauncher.launch(options)
                        }) {
                            Icon(Icons.Default.QrCodeScanner, contentDescription = "Scan QR")
                        }
                    }
                )
            }
        },
        floatingActionButton = {
            when (pagerState.currentPage) {
                0 -> { // Chats tab
                    FloatingActionButton(onClick = { showAssistant.value = true }) {
                        Icon(Icons.Default.Android, contentDescription = "AI Assistant")
                    }
                }
                1 -> { // Updates tab
                    FloatingActionButton(onClick = { showStatusUpload = true }) {
                        Icon(Icons.Default.Add, contentDescription = "Add Status")
                    }
                }
            }
        }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            TabRow(selectedTabIndex = pagerState.currentPage) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = pagerState.currentPage == index,
                        onClick = { scope.launch { pagerState.animateScrollToPage(index) } },
                        text = { Text(title) }
                    )
                }
            }

            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 1,
                key = { it },
                modifier = Modifier.fillMaxSize()
            ) { page ->
                // No per-page alpha/graphicsLayer here: applying a non-1f alpha to a
                // full page forces Compose to composite the entire subtree into an
                // offscreen buffer every frame of the swipe, which is the main cause
                // of jank on mid-range devices. The pager's native slide is smooth.
                Box(modifier = Modifier.fillMaxSize()) {
                    when (page) {
                        // FIX: Renamed the complicated logic into a dedicated composable
                        0 -> ChatListAndSearchTab(
                            navController = navController,
                            dashboardViewModel = dashboardViewModel,
                            selectedChats = selectedChats
                        )
                        1 -> StatusScreen(
                            navController = navController,
                            viewModel = statusViewModel,
                            onAddStatusClick = {
                                showStatusUpload = true
                            }
                        )
                        2 -> ProfileTab(navController = navController, profileVM = profileViewModel)
                    }
                }
            }
            
            // Status Viewer Overlay
            if (showStatusViewer && currentStatusList.isNotEmpty()) {
                StatusViewerScreen(
                    statuses = currentStatusList,
                    userName = currentStatusUser,
                    userProfilePic = currentStatusUserPic,
                    onClose = { showStatusViewer = false }
                )
            }
            
            // Show AI Assistant dialog when FAB is clicked
            if (showAssistant.value) {
                AiAssistantDialog(
                    onDismiss = { showAssistant.value = false }
                )
            }

            // New Group bottom sheet
            if (showNewGroupSheet) {
                val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                ModalBottomSheet(
                    onDismissRequest = { showNewGroupSheet = false },
                    sheetState = sheetState
                ) {
                    NewGroupSheet(
                        contacts = chatList.filter { !it.isGroup },
                        onDismiss = { showNewGroupSheet = false },
                        onGroupCreated = { groupId, groupName ->
                            navController.navigate(Destination.Chat.create(groupId, "group", groupName))
                        }
                    )
                }
            }
            
            // Status Upload Dialog
            if (showStatusUpload) {
                val context = LocalContext.current
                StatusUploadDialog(
                    contentResolver = context.contentResolver,
                    onDismiss = { showStatusUpload = false },
                    onUpload = { mediaType, uri, caption, backgroundColor ->
                        statusViewModel.uploadStatusWithMedia(
                            mediaType = mediaType,
                            mediaUri = uri,
                            caption = caption,
                            backgroundColor = backgroundColor,
                            contentResolver = context.contentResolver,
                            onSuccess = { 
                                showStatusUpload = false
                            },
                            onError = { error ->
                                // TODO: Show error toast/snackbar
                                AppLogger.e("DashboardScreen", "Upload error: $error")
                                showStatusUpload = false
                            }
                        )
                    }
                )
            }
            // Scanned User Dialog
            if (showScannedUserDialog && scannedUserJson != null) {
                val json = scannedUserJson!!
                val scannedUid = json.getString("uid")
                val scannedName = json.getString("name")
                val scannedVpa = json.getString("vpa")
                
                AlertDialog(
                    onDismissRequest = { showScannedUserDialog = false },
                    title = { Text("User Scanned") },
                    text = {
                        Column {
                            Text("Name: $scannedName", style = MaterialTheme.typography.bodyLarge)
                            if (scannedVpa.isNotBlank() && scannedVpa != "null") {
                                Spacer(modifier = Modifier.     height(4.dp))
                                Text("UPI ID: $scannedVpa", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    },
                    confirmButton = {
                        Button(onClick = {
                            scope.launch {
                                dashboardViewModel.addContact(scannedUid)
                                showScannedUserDialog = false
                                val currentUid = FirebaseAuth.getInstance().currentUser?.uid
                                if (currentUid != null) {
                                    val chatId = if (currentUid < scannedUid) "$currentUid-$scannedUid" else "$scannedUid-$currentUid"
                                    navController.navigate(Destination.Chat.create(chatId, scannedUid, scannedName))
                                }
                            }
                        }) {
                            Text("Chat / Add")
                        }
                    },
                    dismissButton = {
                        if (scannedVpa.isNotBlank() && scannedVpa != "null") {
                            androidx.compose.material3.OutlinedButton(onClick = {
                                showScannedUserDialog = false
                                val launched = UpiPayment.launch(
                                    context = ctx,
                                    payeeVpa = scannedVpa,
                                    payeeName = scannedName,
                                    note = "Payment via RippleChat"
                                )
                                if (!launched) {
                                    scope.launch { snackbarHostState.showSnackbar("No UPI app found") }
                                }
                            }) {
                                Text("Pay")
                            }
                        } else {
                            androidx.compose.material3.TextButton(onClick = { showScannedUserDialog = false }) { Text("Cancel") }
                        }
                    }
                )
            }
        }
    }
}

// --- Tab Content 1: Chat List with Search and Swipe ---
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ChatListAndSearchTab(
    navController: NavController,
    dashboardViewModel: DashBoardVM,
    selectedChats: androidx.compose.runtime.snapshots.SnapshotStateList<String>
) {
    val scope = rememberCoroutineScope()
    val keyboardController = LocalSoftwareKeyboardController.current

    var searchQuery by remember { mutableStateOf("") }
    var isSearchActive by remember { mutableStateOf(false) } // Controls whether search results or contacts are shown

    val currentUser = FirebaseAuth.getInstance().currentUser

    var chatToDelete by remember { mutableStateOf<ChatListItem?>(null) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    // Avatar the user tapped to view full screen (url to displayName), null when closed.
    var expandedAvatar by remember { mutableStateOf<Pair<String, String>?>(null) }

    val chatList by dashboardViewModel.chatList.collectAsStateWithLifecycle()
    val searchResults by dashboardViewModel.searchResults.collectAsStateWithLifecycle()
    val allUsersForSearch by dashboardViewModel.allUsersForSearch.collectAsStateWithLifecycle()
    // Collected once here, then passed down — avoids a flow collector per list row.
    val mutedUsers by dashboardViewModel.mutedUsers.collectAsStateWithLifecycle()
    val isLoadingChats by dashboardViewModel.isLoadingChats.collectAsStateWithLifecycle()

    // --- Logic for determining what to display ---
    val showingChats = !isSearchActive && searchQuery.isEmpty()
    val usersToShow = when {
        searchQuery.isNotEmpty() -> searchResults
        isSearchActive -> allUsersForSearch
        else -> emptyList()
    }
    // --- End List Logic ---

    Column(modifier = Modifier.fillMaxSize()) {
        // Search Bar & Search Control Logic
        OutlinedTextField(
            value = searchQuery,
            onValueChange = {
                searchQuery = it
                if (it.isBlank()) {
                    dashboardViewModel.clearSearch()
                } else {
                    dashboardViewModel.search(it)
                }
            },
            leadingIcon = { Icon(Icons.Default.Search, null) },
            trailingIcon = {
                if (searchQuery.isNotBlank() || isSearchActive) {
                    IconButton(onClick = {
                        searchQuery = ""
                        isSearchActive = false
                        dashboardViewModel.clearSearch()
                        dashboardViewModel.clearAllUsersForSearch() // Clear the all-users list too
                        keyboardController?.hide()
                    }) {
                        Icon(Icons.Default.Close, null)
                    }
                }
            },
            placeholder = { Text(if (isSearchActive) "Search users..." else "Search contacts or users") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
                .onFocusChanged { state ->
                    if (state.isFocused && !isSearchActive) {
                        isSearchActive = true
                        dashboardViewModel.fetchAllUsers() // Preload all users
                    }
                }
        )

        // Content area: skeleton loader → empty state → list
        when {
            // Cold start: first chat snapshot hasn't arrived yet
            showingChats && isLoadingChats && chatList.isEmpty() -> {
                ChatListSkeleton(modifier = Modifier.weight(1f))
            }
            // Loaded, but the user has no chats
            showingChats && chatList.isEmpty() -> {
                EmptyState(
                    icon = Icons.Default.ChatBubbleOutline,
                    title = "No chats yet",
                    subtitle = "Search for people above to start your first conversation.",
                    actionLabel = "Find people",
                    onAction = {
                        isSearchActive = true
                        dashboardViewModel.fetchAllUsers()
                    },
                    modifier = Modifier.weight(1f)
                )
            }
            // Searching but nothing matched
            !showingChats && usersToShow.isEmpty() -> {
                EmptyState(
                    icon = Icons.Default.Search,
                    title = if (searchQuery.isNotBlank()) "No users found" else "Find new friends",
                    subtitle = if (searchQuery.isNotBlank()) "Try a different name."
                    else "Search by name to discover people on RippleChat.",
                    modifier = Modifier.weight(1f)
                )
            }
            // Content
            else -> {
                Text(
                    text = if (showingChats) "Your Chats" else "Search results",
                    modifier = Modifier.padding(horizontal = 12.dp),
                    style = MaterialTheme.typography.labelMedium
                )
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (showingChats) {
                        items(chatList, key = { it.chatId }) { chatItem ->
                            val isSelected = selectedChats.contains(chatItem.peerUid)
                            ChatCard(
                                modifier = Modifier.animateItem(),
                                chatItem = chatItem,
                                onChatClick = {
                                    if (selectedChats.isNotEmpty()) {
                                        if (isSelected) selectedChats.remove(chatItem.peerUid)
                                        else selectedChats.add(chatItem.peerUid)
                                    } else {
                                        dashboardViewModel.markChatAsRead(chatItem.chatId)
                                        val safeUid = if (chatItem.isGroup) "group" else chatItem.peerUid.takeIf { it.isNotBlank() } ?: "group"
                                        val safeName = if (chatItem.isGroup) {
                                            chatItem.groupName?.takeIf { it.isNotBlank() } ?: "Group"
                                        } else {
                                            chatItem.peerName.takeIf { it.isNotBlank() } ?: "Unknown"
                                        }
                                        navController.navigate(Destination.Chat.create(chatItem.chatId, safeUid, safeName))
                                    }
                                },
                                onChatLongClick = {
                                    if (isSelected) selectedChats.remove(chatItem.peerUid)
                                    else selectedChats.add(chatItem.peerUid)
                                },
                                onAvatarClick = { url, name -> expandedAvatar = url to name },
                                isSelected = isSelected,
                                isMuted = mutedUsers.contains(chatItem.peerUid)
                            )
                        }
                    } else {
                        items(usersToShow, key = { it.uid }) { user ->
                            UserCard(
                                modifier = Modifier.animateItem(),
                                user = user,
                                onChatClick = {
                                    val currentUid = currentUser?.uid
                                    if (currentUid != null) {
                                        val chatId = if (currentUid < user.uid) "$currentUid-${user.uid}" else "${user.uid}-$currentUid"
                                        navController.navigate(Destination.Chat.create(chatId, user.uid, user.name))
                                    }
                                },
                                dashboardViewModel = dashboardViewModel,
                                onAddContact = { uid ->
                                    scope.launch {
                                        dashboardViewModel.addContact(uid)
                                        isSearchActive = false
                                        searchQuery = ""
                                        keyboardController?.hide()
                                    }
                                },
                                isContact = false,
                                isMuted = mutedUsers.contains(user.uid)
                            )
                        }
                    }
                }
            }
        }

        // 🗑️ Delete confirm dialog
        if (showDeleteDialog && chatToDelete != null) {
            val chatItem = chatToDelete!!
            AlertDialog(
                onDismissRequest = {
                    showDeleteDialog = false
                },
                title = { Text("Delete Chat") },
                text = { Text("Are you sure you want to delete chat with ${chatItem.peerName}?") },
                confirmButton = {
                    Button(
                        onClick = {
                            scope.launch {
                                dashboardViewModel.removeContact(chatItem.peerUid)
                                chatToDelete = null
                                showDeleteDialog = false
                            }
                        }
                    ) {
                        Text("Delete")
                    }
                },
                dismissButton = {
                    Button(
                        onClick = {
                            showDeleteDialog = false
                        }
                    ) {
                        Text("Cancel")
                    }
                }
            )
        }

        // Full-screen avatar viewer (WhatsApp-style). A borderless Dialog draws above
        // the whole screen, including the top bar and tabs.
        expandedAvatar?.let { (url, _) ->
            Dialog(
                onDismissRequest = { expandedAvatar = null },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                FullScreenImageViewer(imageUrl = url, onDismiss = { expandedAvatar = null })
            }
        }
    }
}

// --- Tab Content 2: Profile Screen ---
@Composable
private fun ProfileTab(navController: NavController, profileVM: ProfileViewModel) {
    // The ProfileScreen now handles its own Scaffold/TopAppBar
    ProfileScreen(navController, profileVM)
}

/** Shimmering placeholder rows shown while the first chat snapshot loads. */
@Composable
private fun ChatListSkeleton(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        repeat(7) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(shimmerBrush())
                )
                Spacer(Modifier.width(16.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SkeletonBlock(Modifier.fillMaxWidth(0.45f))
                    SkeletonBlock(Modifier.fillMaxWidth(0.8f), height = 12.dp)
                }
            }
        }
    }
}


// --- Shared Components ---

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatCard(
    chatItem: ChatListItem,
    onChatClick: () -> Unit,
    onChatLongClick: () -> Unit,
    onAvatarClick: (url: String, name: String) -> Unit,
    isSelected: Boolean,
    isMuted: Boolean,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp, horizontal = 8.dp)
            .combinedClickable(
                onClick = onChatClick,
                onLongClick = onChatLongClick
            ),
        colors = androidx.compose.material3.CardDefaults.cardColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
        )
    ) {
        Row(
            Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Profile Picture
            val displayName = if (chatItem.isGroup) (chatItem.groupName ?: "Group") else chatItem.peerName
            val displayPic = if (chatItem.isGroup) chatItem.groupIcon else chatItem.peerProfilePic

            Box(
                // Tapping the avatar expands the picture full screen; tapping anywhere
                // else on the row opens the chat. The inner clickable consumes the tap,
                // so it doesn't fall through to the card's combinedClickable.
                modifier = if (displayPic != null) {
                    Modifier.clip(CircleShape).clickable { onAvatarClick(displayPic, displayName) }
                } else Modifier
            ) {
                Avatar(
                    name = displayName,
                    url = displayPic,
                    size = 48.dp
                )

                // Unread count badge
                if (chatItem.unreadCount > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(20.dp)
                            .background(MaterialTheme.colorScheme.error, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (chatItem.unreadCount > 9) "9+" else chatItem.unreadCount.toString(),
                            color = MaterialTheme.colorScheme.onError,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
            
            Spacer(Modifier.width(16.dp))
            
            Column(Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    
                    // Timestamp
                    if (chatItem.lastTimestamp > 0) {
                        Text(
                            text = formatTimestamp(chatItem.lastTimestamp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                
                // Last message preview
                Text(
                    text = chatItem.lastMessage.ifEmpty { "No messages yet" },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (chatItem.unreadCount > 0) 
                        MaterialTheme.colorScheme.onSurface 
                    else 
                        MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            
            Spacer(Modifier.width(8.dp))
            
            // Status Icons (Muted)
            if (isMuted) {
                Icon(
                    imageVector = Icons.Default.NotificationsOff,
                    contentDescription = "Muted",
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

// Helper function to format timestamp
private fun formatTimestamp(timestamp: Long): String {
    val now = System.currentTimeMillis()
    val diff = now - timestamp
    
    return when {
        diff < 60_000 -> "Just now"
        diff < 3600_000 -> "${diff / 60_000}m"
        diff < 86400_000 -> "${diff / 3600_000}h"
        diff < 604800_000 -> "${diff / 86400_000}d"
        else -> {
            val sdf = SimpleDateFormat("MMM dd", Locale.getDefault())
            sdf.format(Date(timestamp))
        }
    }
}

@Composable
private fun UserCard(
    user: User,
    dashboardViewModel: DashBoardVM,
    onChatClick: () -> Unit,
    onAddContact: (String) -> Unit,
    isContact: Boolean,
    isMuted: Boolean,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onChatClick,
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp, horizontal = 8.dp)
    ) {
        Row(
            Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Avatar(
                name = user.name,
                url = user.profileImageUrl,
                size = 40.dp
            )
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(user.name, style = MaterialTheme.typography.titleMedium)
                if (user.email.isNotEmpty())
                    Text(user.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(
                onClick = {
                    // Now use the pre-collected state (no collectAsState() here!)
                    if (isMuted == true) {
                        dashboardViewModel.unmuteUser (user.uid)
                    } else {
                        dashboardViewModel.muteUser (user.uid)
                    }
                }
            ) {
                Icon(
                    // Use the pre-collected state for the condition (no collectAsState() here!)
                    imageVector = if (isMuted == true) {
                        Icons.Default.NotificationsOff  // Muted state
                    } else {
                        Icons.Default.Notifications    // Not muted state
                    },
                    contentDescription = if (isMuted == true) "Unmute Notifications" else "Mute Notifications"
                )
            }

            if (!isContact && !user.uid.isNullOrBlank()) { // Only show Add button if they are NOT a contact
                Button(
                    onClick = { onAddContact(user.uid) }
                ) { Text("Add") }
            } else {
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Open Chat")
            }
        }
    }
}