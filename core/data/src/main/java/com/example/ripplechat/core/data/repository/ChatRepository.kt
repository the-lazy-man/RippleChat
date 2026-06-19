package com.example.ripplechat.core.data.repository

import com.example.ripplechat.core.data.local.MessageDao
import com.example.ripplechat.core.data.local.MessageEntity
import com.example.ripplechat.core.domain.model.ChatListItem
import com.example.ripplechat.core.domain.model.ChatMessage
import com.example.ripplechat.core.domain.model.PresenceState
import com.example.ripplechat.core.domain.model.Status
import com.example.ripplechat.core.domain.repository.ChatListRepository
import com.example.ripplechat.core.domain.repository.MessageRepository
import com.example.ripplechat.core.data.firebase.FirebaseSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
// Add these imports to ChatRepository.kt
import com.example.ripplechat.core.data.remote.FcmRequest // Assuming FcmRequest is in this path based on Network.kt
import com.example.ripplechat.core.data.remote.NotificationService // Assuming NotificationService is in this path based on Network.kt
import com.example.ripplechat.core.common.log.AppLogger
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.Timestamp
import kotlinx.coroutines.tasks.await

class ChatRepository @Inject constructor(
    private val firebase: FirebaseSource,
    private val dao: MessageDao,
    private val notificationService: NotificationService
) : MessageRepository, ChatListRepository {
    fun getLocalMessagesFlow(chatId: String): Flow<List<ChatMessage>> =
        dao.getMessagesFlow(chatId).map { list ->
            list.map {
                ChatMessage(
                    messageId = it.messageId,
                    chatId = it.chatId,
                    senderId = it.senderId,
                    text = it.text,
                    timestamp = it.timestamp,
                    edited = it.edited,
                    mediaUrl = it.mediaUrl,
                    isMedia = it.isMedia,
                    mediaType = it.mediaType
                )
            }
        }

    override fun generateMessageId(): String {
        return firebase.generateMessageId()
    }

    override suspend fun insertOrUpdate(msg: ChatMessage) = withContext(Dispatchers.IO) {
        dao.insertMessage(
            MessageEntity(
                chatId = msg.chatId,
                messageId = msg.messageId,
                senderId = msg.senderId,
                text = msg.text,
                timestamp = msg.timestamp,
                edited = msg.edited,
                mediaUrl = msg.mediaUrl,
                isMedia = msg.isMedia,
                mediaType = msg.mediaType
            )
        )
    }

    override suspend fun getSenderName(uid: String): String = withContext(Dispatchers.IO) {
        // Assuming 'firebase' in the repository has access to Firestore
        val doc = FirebaseFirestore.getInstance().collection("users").document(uid).get().await()
        return@withContext doc.getString("name") ?: "RippleChat User"
    }

    /** Peer's profile picture URL (null if unset). Used by the chat header avatar. */
    suspend fun getUserProfilePic(uid: String): String? = withContext(Dispatchers.IO) {
        return@withContext firebase.getUserInfo(uid)?.get("profileImageUrl") as? String
    }

    /** Full peer user document (name, email, upiId, profileImageUrl…) for the contact-info sheet. */
    override suspend fun getUserInfo(uid: String): Map<String, Any>? = firebase.getUserInfo(uid)

    // ---- Block / unblock — stored as the array users/{myUid}.blockedUsers ----
    override suspend fun isUserBlocked(myUid: String, peerUid: String): Boolean = withContext(Dispatchers.IO) {
        val doc = FirebaseFirestore.getInstance().collection("users").document(myUid).get().await()
        return@withContext (doc.get("blockedUsers") as? List<*>)?.contains(peerUid) == true
    }
    override suspend fun blockUser(myUid: String, peerUid: String): Unit = withContext(Dispatchers.IO) {
        FirebaseFirestore.getInstance().collection("users").document(myUid)
            .update("blockedUsers", com.google.firebase.firestore.FieldValue.arrayUnion(peerUid)).await()
        Unit
    }
    override suspend fun unblockUser(myUid: String, peerUid: String): Unit = withContext(Dispatchers.IO) {
        FirebaseFirestore.getInstance().collection("users").document(myUid)
            .update("blockedUsers", com.google.firebase.firestore.FieldValue.arrayRemove(peerUid)).await()
        Unit
    }
    override suspend fun deleteLocal(messageId: String) = withContext(Dispatchers.IO) {
        dao.deleteMessage(messageId)
    }


    // FIX: Correctly formats payload for the fixed FirebaseSource.sendMessage
    override suspend fun sendMessage(chatId: String, messageId: String, text: String, senderId: String, receiverId: String) {
        val senderInfo = firebase.getUserInfo(senderId)
        val payload = mapOf(
            "text" to text,
            "senderId" to senderId,
            "senderName" to (senderInfo?.get("name") as? String ?: "Unknown"),
            "timestamp" to Timestamp.now()
        )
        firebase.sendMessage(chatId, messageId, payload)

        // Update denormalised chat metadata. For groups receiverId is the synthetic
        // "group", so getUserInfo() returns null — updateChatMetadata reads the real
        // participant list from the chat doc and fans out, so we must NOT gate on
        // receiverInfo. Gating on it previously meant group messages never updated
        // participants' dashboards (and a failed peer fetch dropped 1:1 updates too).
        val receiverInfo = firebase.getUserInfo(receiverId)
        if (senderInfo != null) {
            firebase.updateChatMetadata(
                myUid = senderId,
                peerUid = receiverId,
                chatId = chatId,
                lastMessage = text,
                timestamp = Timestamp.now(),
                myName = senderInfo.get("name") as? String ?: "",
                peerName = receiverInfo?.get("name") as? String ?: "",
                myProfilePic = senderInfo.get("profileImageUrl") as? String,
                peerProfilePic = receiverInfo?.get("profileImageUrl") as? String
            )
        }
    }

    // NEW: Sends a media message (used by ChatViewModel for image/video uploads)
    override suspend fun sendMediaMessage(
        chatId: String,
        messageId: String,
        mediaUrl: String,
        text: String,
        senderId: String,
        receiverId: String,
        mediaType: String
    ) {
        val senderInfo = firebase.getUserInfo(senderId)
        val payload = mapOf<String, Any>(
            "senderId" to senderId,
            "senderName" to (senderInfo?.get("name") as? String ?: "Unknown"),
            "text" to text,
            "mediaUrl" to mediaUrl,
            "isMedia" to true,
            "mediaType" to mediaType,
            "timestamp" to com.google.firebase.firestore.FieldValue.serverTimestamp()
        )
        firebase.sendMessage(chatId, messageId, payload)
        
        // Update chat metadata — same group-aware handling as sendMessage (don't gate
        // on receiverInfo, or group media messages won't reach participants' dashboards).
        val receiverInfo = firebase.getUserInfo(receiverId)
        if (senderInfo != null) {
            firebase.updateChatMetadata(
                myUid = senderId,
                peerUid = receiverId,
                chatId = chatId,
                lastMessage = if (text.isNotBlank()) text else "📷 Photo",
                timestamp = com.google.firebase.Timestamp.now(),
                myName = senderInfo.get("name") as? String ?: "",
                peerName = receiverInfo?.get("name") as? String ?: "",
                myProfilePic = senderInfo.get("profileImageUrl") as? String,
                peerProfilePic = receiverInfo?.get("profileImageUrl") as? String
            )
        }
    }

    override suspend fun editMessage(chatId: String, messageId: String, newText: String) {
        firebase.editMessage(chatId, messageId, newText)
    }

    // FIX: Calls the corrected Firebase function
    override suspend fun deleteMessage(chatId: String, messageId: String) {
        firebase.deleteMessage(chatId, messageId)
    }

    /**
     * Full chat wipe (called from Dashboard delete action):
     *  - Deletes all Cloudinary media assets
     *  - Deletes all Firestore messages
     *  - Resets dashboard entry (chat stays visible but shows empty)
     *  - Wipes Room (local) cache
     */
    override suspend fun clearChat(myUid: String, peerUid: String) {
        firebase.clearChatOnly(myUid, peerUid) // Cloudinary + Firestore wipe
        val chatId = if (myUid < peerUid) "$myUid-$peerUid" else "$peerUid-$myUid"
        dao.clearChat(chatId)                   // Room local cache wipe
    }

    /** Called by DeleteChatMessagesWorker — wipes Firestore messages by chatId only. */
    suspend fun deleteChatMessages(chatId: String) {
        firebase.deleteChatMessages(chatId)
        dao.clearChat(chatId)
    }

    fun listenMessagesRealtime(
        chatId: String,
        onAdded: (ChatMessage) -> Unit,
        onModified: (ChatMessage) -> Unit,
        onRemoved: (String) -> Unit
    ) = firebase.listenMessages(chatId, onAdded, onModified, onRemoved)

    /* Triggers the external server to send an FCM notification to the peer.
    * This is only called when the peer is determined to be offline.
    */
    override suspend fun triggerFcmNotification(
        recipientId: String,
        senderId: String,
        messageText: String,
        chatId: String,
        senderName : String
    ): Unit = withContext(Dispatchers.IO) {
        try {
            val request = FcmRequest(recipientId, senderId,senderName, messageText, chatId)
            val response = notificationService.triggerNotification(request)

            if (response.isSuccessful) {
                AppLogger.d("ChatRepo", "FCM trigger successful for recipient: $recipientId")
            } else {
                AppLogger.e("ChatRepo", "FCM trigger failed. Code: ${response.code()}, Body: ${response.errorBody()?.string()}")
            }
        } catch (e: Exception) {
            AppLogger.e("ChatRepo", "FCM network exception: ${e.message}", e)
        }
        Unit
    }

    override fun setTyping(chatId: String, uid: String, isTyping: Boolean) = firebase.setTyping(chatId, uid, isTyping)

    // ---- Flow-based realtime sources (domain MessageRepository) --------------
    // These wrap the callback listeners above as cold flows: the listener attaches
    // on collection and detaches in awaitClose when collection stops, so the
    // presentation layer never holds a Firebase ListenerRegistration.

    /**
     * Remote→local sync + offline-first read in one flow: keeps a Firestore
     * listener mirroring messages into Room while emitting the cached list.
     */
    override fun observeMessages(chatId: String): Flow<List<ChatMessage>> = channelFlow {
        val registration = firebase.listenMessages(
            chatId,
            onAdded = { msg -> launch { insertOrUpdate(msg) } },
            onModified = { msg -> launch { insertOrUpdate(msg) } },
            onRemoved = { id -> launch { deleteLocal(id) } }
        )
        val localJob = launch {
            getLocalMessagesFlow(chatId).collect { trySend(it) }
        }
        awaitClose {
            registration.remove()
            localJob.cancel()
        }
    }

    override fun observeTyping(chatId: String, peerUid: String): Flow<Boolean> = callbackFlow {
        val registration = firebase.listenChatDoc(chatId) { doc ->
            val typingMap = doc?.get("typing") as? Map<*, *>
            trySend((typingMap?.get(peerUid) as? Boolean) ?: false)
        }
        awaitClose { registration.remove() }
    }

    override fun observePresence(peerUid: String): Flow<PresenceState> = callbackFlow {
        val registration = firebase.listenPresence(peerUid) { online, lastSeen ->
            trySend(PresenceState(online, lastSeen))
        }
        awaitClose { registration.remove() }
    }

    override fun observeChatMetadata(myUid: String, chatId: String): Flow<Map<String, Any>?> = callbackFlow {
        val registration = FirebaseFirestore.getInstance()
            .collection("users").document(myUid)
            .collection("chats").document(chatId)
            .addSnapshotListener { snapshot, e ->
                if (e != null) {
                    trySend(null)
                } else {
                    trySend(snapshot?.data)
                }
            }
        awaitClose { registration.remove() }
    }

    // ---- Group administration (domain MessageRepository) --------------------

    override suspend fun setGroupIcon(chatId: String, iconUrl: String, participants: List<String>) =
        withContext(Dispatchers.IO) {
            val db = FirebaseFirestore.getInstance()
            participants.forEach { pUid ->
                db.collection("users").document(pUid)
                    .collection("chats").document(chatId)
                    .update("groupIcon", iconUrl).await()
            }
        }

    override suspend fun removeParticipant(
        chatId: String,
        participantToRemove: String,
        currentParticipants: List<String>
    ): Unit = withContext(Dispatchers.IO) {
        val db = FirebaseFirestore.getInstance()
        val updatedParticipants = currentParticipants.filter { it != participantToRemove }
        // Update the remaining participants' copies of the group doc…
        updatedParticipants.forEach { pUid ->
            db.collection("users").document(pUid)
                .collection("chats").document(chatId)
                .update("participants", updatedParticipants).await()
        }
        // …then drop the removed member's own copy of the chat.
        db.collection("users").document(participantToRemove)
            .collection("chats").document(chatId).delete().await()
        Unit
    }

    fun listenChatDoc(chatId: String, onDoc: (Map<String, Any>?) -> Unit) = firebase.listenChatDoc(chatId, onDoc)
    fun setPresence(uid: String, online: Boolean) = firebase.setPresence(uid, online)
    fun listenPresence(peerUid: String, onChange: (Boolean, Long?) -> Unit) = firebase.listenPresence(peerUid, onChange)
    
    // NEW: Chat list functions
    fun listenUserChats(myUid: String, onChange: (List<Map<String, Any>>) -> Unit) = firebase.listenUserChats(myUid, onChange)

    override suspend fun markChatAsRead(myUid: String, chatId: String) {
        firebase.markChatAsRead(myUid, chatId)
    }

    // ---- Chat list (domain ChatListRepository) ------------------------------

    /** Cold flow of the user's mapped chat list; the listener detaches on cancellation. */
    override fun observeUserChats(myUid: String): Flow<List<ChatListItem>> = callbackFlow {
        val registration = firebase.listenUserChats(myUid) { chatDocs ->
            trySend(chatDocs.map { it.toChatListItem() })
        }
        awaitClose { registration.remove() }
    }

    override suspend fun removeChat(myUid: String, peerUid: String) {
        clearChat(myUid, peerUid)                       // Cloudinary + Firestore + Room wipe
        firebase.removeChatFromDashboard(myUid, peerUid) // drop the dashboard entry
    }

    /** Maps a denormalised chat-metadata document to the domain [ChatListItem]. */
    @Suppress("UNCHECKED_CAST")
    private fun Map<String, Any>.toChatListItem(): ChatListItem = ChatListItem(
        chatId = this["chatId"] as? String ?: "",
        peerUid = this["peerUid"] as? String ?: "",
        peerName = this["peerName"] as? String ?: "Unknown",
        peerProfilePic = this["peerProfilePic"] as? String,
        lastMessage = this["lastMessage"] as? String ?: "",
        lastTimestamp = (this["lastTimestamp"] as? Timestamp)?.toDate()?.time ?: 0,
        unreadCount = (this["unreadCount"] as? Long)?.toInt() ?: 0,
        isMuted = false, // muted state is tracked separately via MutePreferencesRepository
        isGroup = this["isGroup"] as? Boolean ?: false,
        groupName = this["groupName"] as? String,
        groupIcon = this["groupIcon"] as? String,
        participants = (this["participants"] as? List<String>) ?: emptyList()
    )

    // ========== NEW: Status repository methods ==========

    suspend fun addStatus(myUid: String, status: Status) = withContext(Dispatchers.IO) {
        firebase.addStatus(myUid, status)
    }

    fun listenStatuses(uids: List<String>, onUpdate: (Map<String, List<Status>>) -> Unit) =
        firebase.listenStatuses(uids, onUpdate)
}