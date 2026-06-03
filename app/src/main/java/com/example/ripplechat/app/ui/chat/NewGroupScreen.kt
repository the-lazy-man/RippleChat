package com.example.ripplechat.app.ui.chat

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.ripplechat.app.ui.screens.dashboard.DashBoardVM
import com.example.ripplechat.core.data.util.CloudinaryUploadHelper
import com.example.ripplechat.core.ui.components.Avatar
import com.example.ripplechat.core.ui.components.RipplePrimaryButton
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Group-creation content rendered inside a [androidx.compose.material3.ModalBottomSheet].
 *
 * Picks 1-on-1 contacts, optionally uploads a group icon to Cloudinary, then writes
 * identical group metadata into every participant's `chats` sub-collection.
 *
 * @param onDismiss closes the sheet.
 * @param onGroupCreated invoked with the new groupId/name so the host can open the chat.
 */
@Composable
fun NewGroupSheet(
    dashboardViewModel: DashBoardVM,
    onDismiss: () -> Unit,
    onGroupCreated: (groupId: String, groupName: String) -> Unit
) {
    val chatList by dashboardViewModel.chatList.collectAsStateWithLifecycle()
    val contacts = chatList.filter { !it.isGroup }

    val selectedUids = remember { mutableStateListOf<String>() }
    var groupName by remember { mutableStateOf("") }
    var groupIconUri by remember { mutableStateOf<Uri?>(null) }
    var isCreating by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    val currentUid = FirebaseAuth.getInstance().currentUser?.uid ?: return

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
        onResult = { uri -> groupIconUri = uri }
    )

    val canCreate = selectedUids.isNotEmpty() && groupName.isNotBlank() && !isCreating

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 16.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "New group",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onDismiss) {
                Icon(Icons.Default.Close, contentDescription = "Close")
            }
        }

        Spacer(Modifier.height(8.dp))

        // Group icon + name
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { launcher.launch("image/*") },
                contentAlignment = Alignment.Center
            ) {
                if (groupIconUri != null) {
                    AsyncImage(
                        model = groupIconUri,
                        contentDescription = "Group icon",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().clip(CircleShape)
                    )
                } else {
                    Icon(Icons.Default.Add, contentDescription = "Add icon")
                }
            }
            Spacer(Modifier.width(16.dp))
            OutlinedTextField(
                value = groupName,
                onValueChange = { groupName = it },
                label = { Text("Group name") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(16.dp))
        Text(
            text = "Participants (${selectedUids.size})",
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(Modifier.height(4.dp))

        // Bounded so the sheet never grows unbounded with many contacts.
        LazyColumn(modifier = Modifier.heightIn(max = 320.dp).fillMaxWidth()) {
            items(contacts, key = { it.peerUid }) { contact ->
                val isSelected = selectedUids.contains(contact.peerUid)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            if (isSelected) selectedUids.remove(contact.peerUid)
                            else selectedUids.add(contact.peerUid)
                        }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box {
                        Avatar(name = contact.peerName, url = contact.peerProfilePic, size = 48.dp)
                        if (isSelected) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.4f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = "Selected", tint = Color.White)
                            }
                        }
                    }
                    Spacer(Modifier.width(16.dp))
                    Text(contact.peerName, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        RipplePrimaryButton(
            text = "Create group",
            onClick = {
                isCreating = true
                scope.launch {
                    try {
                        val groupId = UUID.randomUUID().toString()
                        val participants = selectedUids.toList() + currentUid

                        var uploadedIconUrl: String? = null
                        groupIconUri?.let { uri ->
                            val bytes = CloudinaryUploadHelper.uriToImageBytes(uri = uri, contentResolver = ctx.contentResolver)
                            uploadedIconUrl = CloudinaryUploadHelper.uploadImage(bytes, "group_icons/$groupId")
                        }

                        val db = FirebaseFirestore.getInstance()
                        participants.forEach { pUid ->
                            val docRef = db.collection("users").document(pUid)
                                .collection("chats").document(groupId)
                            val data = mapOf(
                                "peerUid" to groupId,
                                "isGroup" to true,
                                "groupName" to groupName.trim(),
                                "groupIcon" to uploadedIconUrl,
                                "adminUid" to currentUid,
                                "participants" to participants,
                                "lastMessage" to "Group created",
                                "lastTimestamp" to com.google.firebase.Timestamp.now()
                            )
                            docRef.set(data)
                        }

                        onGroupCreated(groupId, groupName.trim())
                        onDismiss()
                    } catch (e: Exception) {
                        e.printStackTrace()
                        isCreating = false
                    }
                }
            },
            enabled = canCreate,
            loading = isCreating
        )
    }
}
