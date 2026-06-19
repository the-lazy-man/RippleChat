package com.example.ripplechat.feature.chat

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Stop
import com.google.android.gms.location.LocationServices
import android.annotation.SuppressLint
import android.content.Intent
import androidx.compose.material.icons.filled.LocationOn
import android.Manifest
import android.content.pm.PackageManager
import android.location.Location
import android.media.MediaRecorder
import androidx.core.content.ContextCompat
import java.io.File
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material.icons.filled.ChatBubbleOutline
import com.example.ripplechat.core.ui.components.EmptyState
import com.example.ripplechat.core.ui.components.Avatar
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.example.ripplechat.core.domain.model.ChatMessage
import com.example.ripplechat.core.common.event.UiEvent
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ChatScreen(
    navController: NavController,
    chatId: String,
    peerUid: String,
    peerName: String,
    viewModel: ChatViewModel = hiltViewModel()
) {
    val ctx = LocalContext.current
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val typing by viewModel.otherTyping.collectAsStateWithLifecycle()
    val peerOnline by viewModel.peerOnline.collectAsStateWithLifecycle()
    val peerLastSeen by viewModel.peerLastSeen.collectAsStateWithLifecycle()
    val peerProfilePic by viewModel.peerProfilePic.collectAsStateWithLifecycle()
    val peerInfo by viewModel.peerInfo.collectAsStateWithLifecycle()
    val isPeerBlocked by viewModel.isPeerBlocked.collectAsStateWithLifecycle()
    val isDeleting by viewModel.isDeletingMessage.collectAsStateWithLifecycle()
    val isUploading by viewModel.isUploadingMedia.collectAsStateWithLifecycle()
    val chatMetadata by viewModel.chatMetadata.collectAsStateWithLifecycle()
    val participantNames by viewModel.participantNames.collectAsStateWithLifecycle()
    
    val snackbarHostState = remember { SnackbarHostState() }

    var showGroupInfoDialog by remember { mutableStateOf(false) }
    var showGroupMenu by remember { mutableStateOf(false) }

    // 1:1 overflow menu + its dialogs
    var showChatMenu by remember { mutableStateOf(false) }
    var showContactInfo by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }
    
    val groupIconLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            val participants = chatMetadata?.get("participants") as? List<String> ?: emptyList()
            viewModel.updateGroupIcon(ctx, uri, chatId, participants)
        }
    }

    val myUid = viewModel.currentUserId

    var text by remember { mutableStateOf("") }
    val coroutine = rememberCoroutineScope()
    var sending by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()

    var messageToEdit by remember { mutableStateOf<ChatMessage?>(null) }
    var editInput by remember { mutableStateOf("") }

    // --- MEDIA PREVIEW STATE ---
    var showMediaPreview by remember { mutableStateOf(false) }
    var pickedUri by remember { mutableStateOf<Uri?>(null) }

    // --- ATTACHMENT BOTTOM SHEET ---
    var showAttachmentSheet by remember { mutableStateOf(false) }

    // --- LOCATION STATE ---
    var showGpsDialog by remember { mutableStateOf(false) }
    var showLocationConfirmDialog by remember { mutableStateOf(false) }
    var pendingLocation by remember { mutableStateOf<Location?>(null) }

    val fusedLocationClient = remember { LocationServices.getFusedLocationProviderClient(ctx) }
    val locationPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { permissions ->
        val fine = permissions[Manifest.permission.ACCESS_FINE_LOCATION] ?: false
        val coarse = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] ?: false
        if (fine || coarse) {
            @SuppressLint("MissingPermission")
            fusedLocationClient.getCurrentLocation(com.google.android.gms.location.Priority.PRIORITY_HIGH_ACCURACY, null)
                .addOnSuccessListener { location ->
                    if (location != null) {
                        pendingLocation = location
                        showLocationConfirmDialog = true // Show confirm dialog instead of sending directly
                    } else {
                        showGpsDialog = true
                    }
                }
                .addOnFailureListener {
                    coroutine.launch { snackbarHostState.showSnackbar("Failed to get location") }
                }
        } else {
            coroutine.launch { snackbarHostState.showSnackbar("Location permission is required to share location") }
        }
    }

    // --- AUDIO RECORDING STATE ---
    var isRecording by remember { mutableStateOf(false) }
    var mediaRecorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var audioOutputFile by remember { mutableStateOf<File?>(null) }
    var pendingAudioFile by remember { mutableStateOf<File?>(null) } // Recorded file awaiting user confirmation
    var showAudioReviewDialog by remember { mutableStateOf(false) }
    val recordPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
        if (!isGranted) {
            coroutine.launch { snackbarHostState.showSnackbar("Microphone permission required") }
        }
    }

    // --- FULL SCREEN VIEWER STATE ---
    var fullScreenImageUrl by remember { mutableStateOf<String?>(null) }
    var fullScreenVideoUrl by remember { mutableStateOf<String?>(null) }
    var fullScreenLocationUrl by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(chatId) { viewModel.init(chatId, peerUid) }
    DisposableEffect(Unit) { onDispose { viewModel.removeListeners(); viewModel.closeChat() } }

    // --- SCROLL FIX: JUMP on initial load, ANIMATE on new message ---
    val firstLoadScrollDone = remember { mutableStateOf(false) }
    LaunchedEffect(messages.isNotEmpty()) {
        if (messages.isNotEmpty() && !firstLoadScrollDone.value) {
            listState.scrollToItem(messages.lastIndex)
            firstLoadScrollDone.value = true
        }
    }
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty() && firstLoadScrollDone.value && !listState.isScrollInProgress) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    // --- ONE-SHOT UI EVENTS (transient errors / messages → snackbar) ---
    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowError ->
                    snackbarHostState.showSnackbar(event.message, duration = SnackbarDuration.Long)
                is UiEvent.ShowMessage ->
                    snackbarHostState.showSnackbar(event.message, duration = SnackbarDuration.Short)
                UiEvent.NavigateBack -> { /* handled by caller's nav, if needed */ }
            }
        }
    }

    // --- MEDIA LAUNCHER (TRIGGERS PREVIEW) ---
    val mediaLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
        onResult = { uri ->
            if (uri != null) {
                pickedUri = uri
                showMediaPreview = true
            }
        }
    )

    // --- MAIN SCAFFOLD ---
    Box(modifier = Modifier.fillMaxSize()) { // Outer Box for true full-screen overlay support
    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    val isGroup = peerUid == "group"
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = isGroup) { showGroupInfoDialog = true },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isGroup) {
                            val groupIconUrl = chatMetadata?.get("groupIcon") as? String
                            coil.compose.AsyncImage(
                                model = groupIconUrl ?: "https://ui-avatars.com/api/?name=${Uri.encode(peerName)}",
                                contentDescription = "Group Icon",
                                modifier = Modifier
                                    .padding(end = 12.dp)
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop
                            )
                        } else {
                            // 1:1 peer avatar — tap to view the picture full screen.
                            Avatar(
                                name = peerName,
                                url = peerProfilePic,
                                size = 40.dp,
                                modifier = Modifier
                                    .padding(end = 12.dp)
                                    .clickable(enabled = peerProfilePic != null) {
                                        fullScreenImageUrl = peerProfilePic
                                    }
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(peerName, style = MaterialTheme.typography.titleMedium)
                            if (isGroup) {
                                Text("Group Chat", style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)))
                            } else if (typing) {
                                Text("$peerName is typing...", style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.primary))
                            } else if (!peerOnline) {
                                Text(
                                    peerLastSeen?.let { "Last seen: ${SimpleDateFormat("hh:mm a").format(Date(it))}" } ?: "Offline",
                                    style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f))
                                )
                            } else {
                                Text("Online", style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)))
                            }
                        }
                        // Status Indicator (Simplified)
                        if (peerUid != "group") {
                            Box(modifier = Modifier.padding(horizontal = 8.dp).size(10.dp).clip(CircleShape).background(if (peerOnline) Color.Green else MaterialTheme.colorScheme.error))
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    val isGroup = peerUid == "group"
                    if (isGroup) {
                        IconButton(onClick = { showGroupMenu = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Group Settings")
                        }
                        DropdownMenu(
                            expanded = showGroupMenu,
                            onDismissRequest = { showGroupMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Group Info") },
                                onClick = {
                                    showGroupMenu = false
                                    showGroupInfoDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Change Group Icon") },
                                onClick = {
                                    showGroupMenu = false
                                    groupIconLauncher.launch("image/*")
                                }
                            )
                        }
                    } else {
                        IconButton(onClick = { showChatMenu = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Chat options")
                        }
                        DropdownMenu(
                            expanded = showChatMenu,
                            onDismissRequest = { showChatMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Contact info") },
                                leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) },
                                onClick = { showChatMenu = false; showContactInfo = true }
                            )
                            DropdownMenuItem(
                                text = { Text("Export chat (PDF)") },
                                leadingIcon = { Icon(Icons.Default.PictureAsPdf, contentDescription = null) },
                                onClick = {
                                    showChatMenu = false
                                    if (messages.isEmpty()) {
                                        coroutine.launch { snackbarHostState.showSnackbar("No messages to export") }
                                    } else {
                                        val uri = exportChatToPdf(ctx, peerName, myUid, messages)
                                        if (uri != null) {
                                            val share = Intent(Intent.ACTION_SEND).apply {
                                                type = "application/pdf"
                                                putExtra(Intent.EXTRA_STREAM, uri)
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            ctx.startActivity(Intent.createChooser(share, "Export chat with $peerName"))
                                        } else {
                                            coroutine.launch { snackbarHostState.showSnackbar("Failed to export chat") }
                                        }
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Clear chat") },
                                leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) },
                                onClick = { showChatMenu = false; showClearConfirm = true }
                            )
                            DropdownMenuItem(
                                text = { Text(if (isPeerBlocked) "Unblock contact" else "Block contact") },
                                leadingIcon = { Icon(Icons.Default.Block, contentDescription = null) },
                                onClick = {
                                    showChatMenu = false
                                    if (isPeerBlocked) {
                                        viewModel.unblockPeer()
                                        coroutine.launch { snackbarHostState.showSnackbar("Contact unblocked") }
                                    } else {
                                        viewModel.blockPeer()
                                        coroutine.launch { snackbarHostState.showSnackbar("Contact blocked") }
                                    }
                                }
                            )
                        }
                    }
                }
            )
        }
    ) { padding ->

        // --- GROUP INFO DIALOG ---
        if (showGroupInfoDialog && chatMetadata != null) {
            val participants = chatMetadata!!["participants"] as? List<String> ?: emptyList()
            val adminUid = chatMetadata!!["adminUid"] as? String
            val isAdmin = adminUid == myUid
            
            AlertDialog(
                onDismissRequest = { showGroupInfoDialog = false },
                title = { Text("Group Info") },
                text = {
                    Column {
                        Text("Participants (${participants.size})", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 200.dp)) {
                            items(participants, key = { it }) { uid ->
                                val displayName = participantNames[uid] ?: uid
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = displayName + if (uid == adminUid) " (Admin)" else "", 
                                        modifier = Modifier.weight(1f),
                                        fontWeight = if (uid == adminUid) androidx.compose.ui.text.font.FontWeight.Bold else null
                                    )
                                    if (isAdmin && uid != myUid) {
                                        IconButton(
                                            onClick = { viewModel.removeParticipant(chatId, uid, participants) },
                                            modifier = Modifier.size(24.dp)
                                        ) {
                                            Icon(Icons.Default.Close, contentDescription = "Remove", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(onClick = { showGroupInfoDialog = false }) { Text("Close") }
                }
            )
        }

        // --- CONTACT INFO SHEET (1:1): details + shared-media gallery ---
        if (showContactInfo) {
            val email = peerInfo?.get("email") as? String
            val upi = peerInfo?.get("upiId") as? String
            val sharedMedia = messages.filter {
                it.isMedia && (it.mediaType == "image" || it.mediaType == "video")
            }
            AlertDialog(
                onDismissRequest = { showContactInfo = false },
                confirmButton = { TextButton(onClick = { showContactInfo = false }) { Text("Close") } },
                title = { Text("Contact info") },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Avatar(
                            name = peerName,
                            url = peerProfilePic,
                            size = 88.dp,
                            modifier = Modifier.clickable(enabled = peerProfilePic != null) {
                                showContactInfo = false
                                fullScreenImageUrl = peerProfilePic
                            }
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(peerName, style = MaterialTheme.typography.titleLarge)
                        Text(
                            if (peerOnline) "Online"
                            else peerLastSeen?.let { "Last seen ${SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(it))}" } ?: "Offline",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (isPeerBlocked) {
                            Spacer(Modifier.height(4.dp))
                            Text("Blocked", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
                        }
                        Spacer(Modifier.height(16.dp))
                        if (!email.isNullOrBlank()) ContactInfoRow(Icons.Default.Email, "Email", email)
                        if (!upi.isNullOrBlank()) ContactInfoRow(Icons.Default.AccountBalanceWallet, "UPI", upi)
                        Spacer(Modifier.height(16.dp))
                        Text(
                            "Shared media (${sharedMedia.size})",
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.align(Alignment.Start)
                        )
                        Spacer(Modifier.height(8.dp))
                        if (sharedMedia.isEmpty()) {
                            Text(
                                "No media shared yet",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.align(Alignment.Start)
                            )
                        } else {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(3),
                                modifier = Modifier.fillMaxWidth().heightIn(max = 240.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                gridItems(sharedMedia, key = { it.messageId }) { m ->
                                    Box(
                                        modifier = Modifier
                                            .aspectRatio(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant)
                                            .clickable {
                                                showContactInfo = false
                                                if (m.mediaType == "video") fullScreenVideoUrl = m.mediaUrl
                                                else fullScreenImageUrl = m.mediaUrl
                                            }
                                    ) {
                                        AsyncImage(
                                            model = m.mediaUrl,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        if (m.mediaType == "video") {
                                            Icon(
                                                Icons.Default.PlayCircleOutline,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.align(Alignment.Center).size(28.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            )
        }

        // --- CLEAR CHAT CONFIRM (1:1) ---
        if (showClearConfirm) {
            AlertDialog(
                onDismissRequest = { showClearConfirm = false },
                title = { Text("Clear chat?") },
                text = { Text("This permanently deletes all messages and shared media in this conversation. This can't be undone.") },
                confirmButton = {
                    Button(
                        onClick = {
                            showClearConfirm = false
                            viewModel.clearChat {
                                // toast on the main thread once the wipe completes
                            }
                            coroutine.launch { snackbarHostState.showSnackbar("Chat cleared") }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    ) { Text("Clear") }
                },
                dismissButton = {
                    TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") }
                }
            )
        }

        // --- EDIT MESSAGE DIALOG --- (Renders on top of content but under loader)
        messageToEdit?.let { msg ->
            AlertDialog(
                onDismissRequest = { messageToEdit = null },
                title = { Text("Edit Message") },
                text = {
                    OutlinedTextField(
                        value = editInput,
                        onValueChange = { editInput = it },
                        label = { Text("New Message") },
                        singleLine = false,
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                confirmButton = {
                    Button(onClick = { viewModel.editExistingMessage(msg.messageId, editInput.trim()); messageToEdit = null }, enabled = editInput.isNotBlank() && editInput.trim() != msg.text.trim()) { Text("Save") }
                },
                dismissButton = { TextButton(onClick = { messageToEdit = null }) { Text("Cancel") } }
            )
        }

        // --- LOCATION CONFIRM DIALOG ---
        if (showLocationConfirmDialog && pendingLocation != null) {
            AlertDialog(
                onDismissRequest = { showLocationConfirmDialog = false; pendingLocation = null },
                title = { Text("Share Location") },
                text = {
                    Column {
                        Icon(Icons.Default.LocationOn, contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(40.dp).align(Alignment.CenterHorizontally))
                        Spacer(Modifier.height(8.dp))
                        Text("Share your current location with $peerName?")
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "${String.format("%.5f", pendingLocation!!.latitude)}, ${String.format("%.5f", pendingLocation!!.longitude)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        viewModel.sendLocationMessage(pendingLocation!!.latitude, pendingLocation!!.longitude)
                        showLocationConfirmDialog = false
                        pendingLocation = null
                    }) { Text("Send") }
                },
                dismissButton = {
                    TextButton(onClick = { showLocationConfirmDialog = false; pendingLocation = null }) { Text("Cancel") }
                }
            )
        }

        // --- AUDIO REVIEW DIALOG ---
        if (showAudioReviewDialog && pendingAudioFile != null) {
            AlertDialog(
                onDismissRequest = { showAudioReviewDialog = false; pendingAudioFile?.delete(); pendingAudioFile = null },
                title = { Text("Send Voice Message?") },
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Mic, contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp))
                        Spacer(Modifier.width(12.dp))
                        Text("Voice message recorded.")
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        pendingAudioFile?.let {
                            if (it.exists() && it.length() > 0) {
                                viewModel.uploadMediaFile(ctx.contentResolver, Uri.fromFile(it), "")
                            }
                        }
                        showAudioReviewDialog = false
                        pendingAudioFile = null
                    }) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Send")
                    }
                },
                dismissButton = {
                    TextButton(onClick = {
                        pendingAudioFile?.delete()
                        pendingAudioFile = null
                        showAudioReviewDialog = false
                    }) {
                        Icon(Icons.Default.Delete, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Discard")
                    }
                }
            )
        }

        // --- GPS SETTINGS DIALOG ---
        if (showGpsDialog) {
            AlertDialog(
                onDismissRequest = { showGpsDialog = false },
                title = { Text("Enable GPS") },
                text = { Text("Your GPS seems to be turned off. Do you want to open settings to turn it on?") },
                confirmButton = {
                    Button(onClick = { 
                        showGpsDialog = false
                        ctx.startActivity(Intent(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                    }) {
                        Text("Okay")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { 
                        showGpsDialog = false
                        coroutine.launch { snackbarHostState.showSnackbar("Cannot share location without GPS") }
                    }) {
                        Text("No")
                    }
                }
            )
        }

        // --- MAIN CHAT CONTENT ---
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            if (messages.isEmpty() && !typing) {
                EmptyState(
                    icon = Icons.Default.ChatBubbleOutline,
                    title = "No messages yet",
                    subtitle = "Say hi 👋 and start the conversation.",
                    modifier = Modifier.weight(1f)
                )
            } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                contentPadding = PaddingValues(bottom = 8.dp)
            ) {
                items(messages, key = { it.messageId }) { msg ->
                    val isMine = msg.senderId == myUid
                    val isGroup = peerUid == "group"
                    // animateItem() gives newly sent/received bubbles a fade + slide-in.
                    Box(modifier = Modifier.fillMaxWidth().animateItem()) {
                    MessageRow(
                        message = msg,
                        isMine = isMine,
                        isGroup = isGroup,
                        senderNameOverride = participantNames[msg.senderId],
                        onImageClick = { url, type ->
                            if (type == "image") {
                                fullScreenImageUrl = url
                            } else if (type == "video") {
                                fullScreenVideoUrl = url
                            } else if (type == "location") {
                                fullScreenLocationUrl = url
                            } else {
                                val intent = android.content.Intent(android.content.Intent.ACTION_VIEW)
                                val extension = android.webkit.MimeTypeMap.getFileExtensionFromUrl(url) ?: ""
                                val mimeType = android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension) ?: "*/*"
                                intent.setDataAndType(Uri.parse(url), mimeType)
                                intent.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                val chooser = android.content.Intent.createChooser(intent, "Open Document")
                                try {
                                    ctx.startActivity(chooser)
                                } catch (e: Exception) {
                                    coroutine.launch { snackbarHostState.showSnackbar("No app found to open this file") }
                                }
                            }
                        },
                        onEditClicked = {
                            messageToEdit = msg
                            editInput = msg.text
                        },
                        onDeleteClicked = {
                            viewModel.deleteExistingMessage(msg.messageId)
                        }
                    )
                    }
                }

                // Animated typing indicator as a trailing bubble
                if (typing) {
                    item(key = "typing_indicator") {
                        TypingIndicator(modifier = Modifier.animateItem())
                    }
                }
            }
            }

            // Blocked banner — while blocked the composer is disabled; offer Unblock.
            if (isPeerBlocked) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.errorContainer)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "You blocked this contact.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    TextButton(onClick = { viewModel.unblockPeer() }) { Text("Unblock") }
                }
            }

            // Input row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .imePadding(),
                verticalAlignment = Alignment.Bottom
            ) {
                // Message TextField
                OutlinedTextField(
                    value = text,
                    onValueChange = {
                        text = it
                        viewModel.updateTyping(true)
                        viewModel.scheduleStopTyping()
                    },
                    keyboardOptions = KeyboardOptions.Default.copy(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        if (text.isNotBlank() && !sending && !isUploading) {
                            sending = true
                            coroutine.launch { viewModel.sendMessage(text.trim()); text = ""; viewModel.updateTyping(false); sending = false }
                        }
                    }),
                    modifier = Modifier.weight(1f),
                    placeholder = { Text(if (isPeerBlocked) "Unblock to message" else "Message...") },
                    singleLine = true,
                    enabled = !isUploading && !isPeerBlocked,
                    trailingIcon = {
                        // Attachment icon INSIDE the text field (WhatsApp style)
                        IconButton(onClick = { showAttachmentSheet = true }, enabled = !isUploading) {
                            Icon(Icons.Default.AttachFile, contentDescription = "Attach",
                                modifier = Modifier.rotate(45f))
                        }
                    }
                )

                Spacer(modifier = Modifier.width(6.dp))

                // Send OR Mic button
                if (text.isNotBlank()) {
                    // Send button
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                            .clickable(enabled = !sending && !isUploading) {
                                sending = true
                                coroutine.launch {
                                    viewModel.sendMessage(text.trim())
                                    text = ""
                                    viewModel.updateTyping(false)
                                    sending = false
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = Color.White)
                    }
                } else {
                    // Mic / Recording button
                    val permissionCheck = ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO)

                    // Pulse animation when recording
                    val infiniteTransition = rememberInfiniteTransition(label = "mic_pulse")
                    val pulseAlpha by infiniteTransition.animateFloat(
                        initialValue = 1f, targetValue = 0.3f,
                        animationSpec = infiniteRepeatable(tween(600)),
                        label = "pulse"
                    )

                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(
                                if (isRecording) Color.Red
                                else MaterialTheme.colorScheme.primary
                            )
                            .alpha(if (isRecording) pulseAlpha else 1f)
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onPress = {
                                        if (permissionCheck != PackageManager.PERMISSION_GRANTED) {
                                            recordPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                            return@detectTapGestures
                                        }

                                        val file = File(ctx.cacheDir, "audio_${System.currentTimeMillis()}.m4a")
                                        audioOutputFile = file
                                        isRecording = true

                                        val recorder = MediaRecorder().apply {
                                            setAudioSource(MediaRecorder.AudioSource.MIC)
                                            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                                            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                                            setOutputFile(file.absolutePath)
                                            try { prepare(); start() } catch (e: Exception) { e.printStackTrace() }
                                        }
                                        mediaRecorder = recorder

                                        tryAwaitRelease() // Wait until finger is lifted

                                        isRecording = false
                                        try {
                                            mediaRecorder?.stop()
                                            mediaRecorder?.release()
                                        } catch (e: Exception) {}
                                        mediaRecorder = null

                                        // Show review dialog instead of immediately sending
                                        if (file.exists() && file.length() > 0) {
                                            pendingAudioFile = file
                                            showAudioReviewDialog = true
                                        }
                                    }
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isRecording) Icons.Default.Stop else Icons.Default.Mic,
                            contentDescription = if (isRecording) "Recording..." else "Record Audio",
                            tint = Color.White
                        )
                    }
                }
            }
        }

        // (Dialogs/viewers moved outside Scaffold — see below)

        // --- GLOBAL LOADER OVERLAY ---
        if (isDeleting || isUploading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.3f))
                    .clickable(enabled = false) {}
                    .padding(padding)
                    .statusBarsPadding(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.tertiary)
            }
        }
    }
    } // end Scaffold

    // ================================================================
    // TRUE FULL-SCREEN OVERLAYS (outside Scaffold → cover TopAppBar too)
    // ================================================================

    fullScreenImageUrl?.let { url ->
        FullScreenImageViewer(
            imageUrl = url,
            onDismiss = { fullScreenImageUrl = null }
        )
    }

    fullScreenVideoUrl?.let { url ->
        FullScreenVideoViewer(
            url = url,
            onClose = { fullScreenVideoUrl = null }
        )
    }

    fullScreenLocationUrl?.let { url ->
        FullScreenLocationViewer(
            locationUrl = url,
            onClose = { fullScreenLocationUrl = null }
        )
    }

    if (showMediaPreview && pickedUri != null) {
        MediaPreviewDialog(
            pickedUri = pickedUri!!,
            onDismiss = { showMediaPreview = false; pickedUri = null },
            onUpload = { caption ->
                val resolver = ctx.contentResolver
                viewModel.uploadMediaFile(resolver, pickedUri!!, caption)
                showMediaPreview = false
                pickedUri = null
            }
        )
    }

    if (showAttachmentSheet) {
        AttachmentBottomSheet(
            onDismiss = { showAttachmentSheet = false },
            onPickImage = { showAttachmentSheet = false; mediaLauncher.launch("image/*") },
            onPickVideo = { showAttachmentSheet = false; mediaLauncher.launch("video/*") },
            onPickDocument = { showAttachmentSheet = false; mediaLauncher.launch("*/*") },
            onPickAudio = { showAttachmentSheet = false; mediaLauncher.launch("audio/*") },
            onShareLocation = {
                showAttachmentSheet = false
                locationPermissionLauncher.launch(
                    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                )
            }
        )
    } // end outer Box
}
/** One labelled row (icon · label · value) in the contact-info sheet. */
@Composable
private fun ContactInfoRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(12.dp))
        Column {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
fun FullScreenImageViewer(
    imageUrl: String,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(onClick = onDismiss)
            .statusBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = imageUrl,
            contentDescription = "Full screen image",
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize()
        )
        // Dismiss Button (Cross Icon)
        IconButton(
            onClick = onDismiss,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(16.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.5f))
        ) {
            Icon(
                Icons.Default.Close,
                contentDescription = "Close",
                tint = Color.White,
                modifier = Modifier.size(32.dp)
            )
        }
    }
}

// --- FULL SCREEN VIDEO VIEWER ---
@Composable
fun FullScreenVideoViewer(url: String, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) { detectTapGestures(onTap = { onClose() }) },
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            factory = { context ->
                android.widget.VideoView(context).apply {
                    setVideoPath(url)
                    val mediaController = android.widget.MediaController(context)
                    mediaController.setAnchorView(this)
                    setMediaController(mediaController)
                    setOnPreparedListener { mp -> mp.isLooping = true; start() }
                }
            },
            modifier = Modifier.fillMaxWidth().wrapContentHeight()
        )
        IconButton(
            onClick = onClose,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(16.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.5f))
        ) {
            Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
        }
    }
}

// --- FULL SCREEN LOCATION VIEWER ---
@Composable
fun FullScreenLocationViewer(locationUrl: String, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    val ctx = LocalContext.current
    val coords = locationUrl.split(",")
    if (coords.size != 2) return

    val lat = coords[0].trim().toDoubleOrNull() ?: return
    val lng = coords[1].trim().toDoubleOrNull() ?: return
    val latF = String.format("%.5f", lat)
    val lngF = String.format("%.5f", lng)

    // Geoapify offers a highly detailed, fast Static Map API. 
    // It's 100% FREE up to 3000 requests/day and requires NO CREDIT CARD to sign up.
    val geoapifyApiKey = com.example.ripplechat.feature.chat.BuildConfig.GEOAPIFY_API_KEY

    val mapUrl = "https://maps.geoapify.com/v1/staticmap?style=osm-bright-smooth&width=800&height=800&center=lonlat:$lng,$lat&zoom=15&marker=lonlat:$lng,$lat;type:material;color:%23ea4335;size:x-large&apiKey=$geoapifyApiKey"

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF1A1A2E)).statusBarsPadding()) {
        
        // Map Image (Direct API call when expanded)
        AsyncImage(
            model = mapUrl,
            contentDescription = "Map",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        // Top gradient
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(90.dp)
                .background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        colors = listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent)
                    )
                )
        )

        // Close button
        IconButton(
            onClick = onClose,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.5f))
        ) {
            Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
        }

        // Bottom info card
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding(),
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .width(36.dp).height(4.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
                )
                Spacer(Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFE53935).copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.LocationOn, contentDescription = null,
                            tint = Color(0xFFE53935), modifier = Modifier.size(26.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("Shared Location",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold)
                        Text("$latF, $lngF",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.height(20.dp))
                Button(
                    onClick = {
                        val gmmUri = Uri.parse("geo:$lat,$lng?q=$lat,$lng(Shared+Location)")
                        try {
                            ctx.startActivity(Intent(Intent.ACTION_VIEW, gmmUri))
                        } catch (e: Exception) {
                            ctx.startActivity(Intent(Intent.ACTION_VIEW,
                                Uri.parse("https://www.google.com/maps?q=$lat,$lng")))
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Open in Maps", style = MaterialTheme.typography.labelLarge)
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaPreviewDialog(
    pickedUri: Uri,
    onDismiss: () -> Unit,
    onUpload: (caption: String) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var caption by remember { mutableStateOf("") }
    
    val mimeType = remember(pickedUri) { context.contentResolver.getType(pickedUri) ?: "" }
    val isImage = mimeType.startsWith("image/")
    val isVideo = mimeType.startsWith("video/")
    
    val title = when {
        isImage -> "Preview Image"
        isVideo -> "Preview Video"
        else -> "Send Document"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { onUpload(caption.trim()) }) { Text("Send") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (isImage) {
                    AsyncImage(
                        model = pickedUri,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(MaterialTheme.shapes.medium)
                    )
                } else if (isVideo) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .background(Color.Black, MaterialTheme.shapes.medium),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.PlayCircleOutline, contentDescription = "Video", modifier = Modifier.size(64.dp), tint = Color.White)
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(16.dp)) {
                        Icon(Icons.AutoMirrored.Filled.InsertDriveFile, contentDescription = "Document", modifier = Modifier.size(48.dp))
                        Spacer(Modifier.width(16.dp))
                        Text("Ready to send document")
                    }
                }
                
                OutlinedTextField(
                    value = caption,
                    onValueChange = { caption = it },
                    label = { Text("Caption (Optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }
        }
    )
}

// --- TYPING INDICATOR ---
/** Animated three-dot "is typing" bubble, styled like an incoming message. */
@Composable
private fun TypingIndicator(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "typing")
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.Start
    ) {
        Surface(
            color = MaterialTheme.colorScheme.primary,
            shape = RoundedCornerShape(topStart = 4.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 16.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(3) { i ->
                    val alpha by transition.animateFloat(
                        initialValue = 0.3f,
                        targetValue = 1f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(600, delayMillis = i * 150, easing = LinearEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "dot$i"
                    )
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = alpha))
                    )
                }
            }
        }
    }
}

// --- MESSAGE ROW ---
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MessageRow(
    message: ChatMessage,
    isMine: Boolean,
    isGroup: Boolean = false,
    senderNameOverride: String? = null,
    onImageClick: (String, String) -> Unit,
    onEditClicked: () -> Unit,
    onDeleteClicked: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    val timestampText = remember(message.timestamp) {
        SimpleDateFormat("hh:mm a").format(Date(message.timestamp))
    }

    val isMediaMessage = message.isMedia && !message.mediaUrl.isNullOrEmpty()

    val bubbleColor = if (isMediaMessage) Color.Transparent else if (isMine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.primary
    val textColor = if (isMediaMessage) MaterialTheme.colorScheme.onSurface else if (isMine) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onPrimary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp, horizontal = 4.dp),
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            color = bubbleColor,
            shape = if (isMediaMessage) RoundedCornerShape(12.dp) else
                if (isMine) RoundedCornerShape(topStart = 16.dp, topEnd = 4.dp, bottomStart = 16.dp, bottomEnd = 16.dp)
                else RoundedCornerShape(topStart = 4.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 16.dp),
            tonalElevation = if (isMediaMessage) 0.dp else 3.dp,
            shadowElevation = if (isMediaMessage) 0.dp else 2.dp,
            modifier = Modifier
                .wrapContentWidth()   // ← KEY FIX: don't stretch to fill row
                .widthIn(min = 80.dp, max = 280.dp)
                .combinedClickable(
                    onClick = {
                        val url = message.mediaUrl
                        if (isMediaMessage && url != null) {
                            onImageClick(url, message.mediaType ?: "image")
                        }
                    },
                    onLongClick = { showMenu = true }
                )
        ) {
            Column(modifier = Modifier.padding(all = if (isMediaMessage) 4.dp else 10.dp)) {
                
                val finalSenderName = senderNameOverride ?: message.senderName
                if (isGroup && !isMine && finalSenderName != null) {
                    Text(
                        text = finalSenderName,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f),
                        modifier = Modifier
                            .align(Alignment.End)
                            .padding(bottom = 2.dp)
                    )
                }

                val mediaUrl = message.mediaUrl
                if (isMediaMessage && mediaUrl != null) {
                    val displayUrl = if (message.mediaType == "video" && mediaUrl.contains("cloudinary")) {
                        mediaUrl.substringBeforeLast(".") + ".jpg"
                    } else {
                        mediaUrl
                    }

                    if (message.mediaType == "raw") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth(0.9f)
                                .padding(4.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.Black.copy(alpha = 0.1f))
                                .padding(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.AutoMirrored.Filled.InsertDriveFile, contentDescription = "Document", modifier = Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = message.text.takeIf { it.isNotBlank() } ?: "Document",
                                color = textColor,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 2,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                        }
                    } else if (message.mediaType == "audio") {
                        AudioPlayerBubble(message = message)
                    } else if (message.mediaType == "location") {
                        val coords = mediaUrl.split(",")
                        if (coords.size == 2) {
                            val lat = coords[0].trim()
                            val lng = coords[1].trim()
                            
                            val geoapifyApiKey = com.example.ripplechat.feature.chat.BuildConfig.GEOAPIFY_API_KEY
                            val mapUrl = "https://maps.geoapify.com/v1/staticmap?style=osm-bright-smooth&width=400&height=300&center=lonlat:$lng,$lat&zoom=15&marker=lonlat:$lng,$lat;type:material;color:%23ea4335;size:large&apiKey=$geoapifyApiKey"
                            
                            Box(
                                modifier = Modifier
                                    .size(200.dp, 150.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        onImageClick(mediaUrl, "location")
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                AsyncImage(
                                    model = mapUrl,
                                    contentDescription = "Map Snippet",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    } else {
                        Box(contentAlignment = Alignment.Center) {
                            AsyncImage(
                                model = displayUrl,
                                contentDescription = message.text,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .sizeIn(minWidth = 200.dp, minHeight = 200.dp, maxHeight = 300.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                            if (message.mediaType == "video") {
                                Icon(Icons.Default.PlayCircleOutline, contentDescription = "Play Video", modifier = Modifier.size(48.dp), tint = Color.White)
                            }
                        }
                        if (message.text.isNotBlank() && !message.text.startsWith("Uploading")) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(message.text, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 4.dp))
                        }
                    }
                } else {
                    // --- TEXT DISPLAY ---
                    Text(message.text, color = textColor)
                }

                // --- TIMESTAMP ROW ---
                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth().padding(top = if (isMediaMessage && message.text.isNotBlank()) 4.dp else 0.dp)
                ) {
                    if (message.edited) {
                        Text("(Edited)", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(end = 4.dp), color = Color.Gray)
                    }
                    Text(timestampText, style = MaterialTheme.typography.labelSmall, color = if (isMediaMessage) Color.Gray else textColor.copy(alpha = 0.6f))
                }

                // --- DROPDOWN MENU ---
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                    if (isMine) {
                        DropdownMenuItem(text = { Text("Edit") }, onClick = { showMenu = false; onEditClicked() }, enabled = !isMediaMessage)
                    }
                    DropdownMenuItem(text = { Text("Delete") }, onClick = { showMenu = false; onDeleteClicked() })
                }
            }
        }
    }
}


@Composable
fun AudioPlayerBubble(message: ChatMessage) {
    var isPlaying by remember { mutableStateOf(false) }
    var mediaPlayer by remember { mutableStateOf<android.media.MediaPlayer?>(null) }
    var progress by remember { mutableStateOf(0f) }
    
    LaunchedEffect(isPlaying) {
        while (isPlaying && mediaPlayer != null) {
            val dur = mediaPlayer?.duration ?: 0
            if (dur > 0) {
                progress = mediaPlayer!!.currentPosition.toFloat() / dur
            }
            kotlinx.coroutines.delay(50)
        }
    }
    
    DisposableEffect(message.mediaUrl) {
        onDispose {
            mediaPlayer?.release()
        }
    }
    
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth(0.7f)
            .padding(4.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(Color.Black.copy(alpha = 0.1f))
            .padding(vertical = 8.dp, horizontal = 12.dp)
    ) {
        IconButton(
            onClick = {
                if (isPlaying) {
                    mediaPlayer?.pause()
                    isPlaying = false
                } else {
                    if (mediaPlayer == null) {
                        mediaPlayer = android.media.MediaPlayer().apply {
                            setDataSource(message.mediaUrl)
                            prepareAsync()
                            setOnPreparedListener { 
                                start()
                                isPlaying = true
                            }
                            setOnCompletionListener { 
                                isPlaying = false
                            }
                        }
                    } else {
                        mediaPlayer?.start()
                        isPlaying = true
                    }
                }
            },
            modifier = Modifier.size(36.dp).background(MaterialTheme.colorScheme.primary, CircleShape)
        ) {
            Icon(
                if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = "Play/Pause",
                tint = Color.White
            )
        }
        Spacer(Modifier.width(12.dp))
        // Dynamic visualization
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.weight(1f).height(4.dp).clip(CircleShape),
            color = MaterialTheme.colorScheme.primary,
            trackColor = Color.Gray.copy(alpha = 0.5f)
        )
    }
}

// --- WHATSAPP-STYLE ATTACHMENT BOTTOM SHEET ---
@Composable
fun AttachmentBottomSheet(
    onDismiss: () -> Unit,
    onPickImage: () -> Unit,
    onPickVideo: () -> Unit,
    onPickDocument: () -> Unit,
    onPickAudio: () -> Unit,
    onShareLocation: () -> Unit
) {
    BackHandler(onBack = onDismiss)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.5f))
            .clickable(onClick = onDismiss), // Tap outside to dismiss
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = false) {}, // Prevent clicks passing through sheet
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .padding(24.dp)
                    .navigationBarsPadding() // ← Clears Android nav buttons
            ) {
                // Handle bar
                Box(
                    modifier = Modifier
                        .width(40.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
                        .align(Alignment.CenterHorizontally)
                )
                Spacer(Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    AttachmentOption(
                        icon = Icons.Default.Image,
                        label = "Photo",
                        color = Color(0xFF4CAF50),
                        onClick = onPickImage
                    )
                    AttachmentOption(
                        icon = Icons.Default.PlayCircleOutline,
                        label = "Video",
                        color = Color(0xFFE91E63),
                        onClick = onPickVideo
                    )
                    AttachmentOption(
                        icon = Icons.AutoMirrored.Filled.InsertDriveFile,
                        label = "Document",
                        color = Color(0xFF2196F3),
                        onClick = onPickDocument
                    )
                    AttachmentOption(
                        icon = Icons.Default.MusicNote,
                        label = "Audio",
                        color = Color(0xFFFF9800),
                        onClick = onPickAudio
                    )
                    AttachmentOption(
                        icon = Icons.Default.LocationOn,
                        label = "Location",
                        color = Color(0xFF009688),
                        onClick = onShareLocation
                    )
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
fun AttachmentOption(
    icon: ImageVector,
    label: String,
    color: Color,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(color),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Medium)
    }
}