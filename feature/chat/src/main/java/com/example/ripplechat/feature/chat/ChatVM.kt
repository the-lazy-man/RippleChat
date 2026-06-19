package com.example.ripplechat.feature.chat

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cloudinary.android.MediaManager
import com.cloudinary.android.callback.ErrorInfo
import com.cloudinary.android.callback.UploadCallback
import com.example.ripplechat.core.common.event.EventEmitter
import com.example.ripplechat.core.common.event.UiEvent
import com.example.ripplechat.core.common.log.AppLogger
import com.example.ripplechat.core.common.result.getOrNull
import com.example.ripplechat.core.common.result.onError
import com.example.ripplechat.core.common.result.onSuccess
import com.example.ripplechat.core.domain.model.ChatMessage
import com.example.ripplechat.core.domain.usecase.chat.BlockUserUseCase
import com.example.ripplechat.core.domain.usecase.chat.CacheMessageUseCase
import com.example.ripplechat.core.domain.usecase.chat.ClearChatUseCase
import com.example.ripplechat.core.domain.usecase.chat.DeleteMessageUseCase
import com.example.ripplechat.core.domain.usecase.chat.EditMessageUseCase
import com.example.ripplechat.core.domain.usecase.chat.GenerateMessageIdUseCase
import com.example.ripplechat.core.domain.usecase.chat.GetPeerInfoUseCase
import com.example.ripplechat.core.domain.usecase.chat.GetUserNameUseCase
import com.example.ripplechat.core.domain.usecase.chat.IsUserBlockedUseCase
import com.example.ripplechat.core.domain.usecase.chat.ObserveChatMetadataUseCase
import com.example.ripplechat.core.domain.usecase.chat.ObserveMessagesUseCase
import com.example.ripplechat.core.domain.usecase.chat.ObservePresenceUseCase
import com.example.ripplechat.core.domain.usecase.chat.ObserveTypingUseCase
import com.example.ripplechat.core.domain.usecase.chat.RemoveCachedMessageUseCase
import com.example.ripplechat.core.domain.usecase.chat.RemoveParticipantUseCase
import com.example.ripplechat.core.domain.usecase.chat.ResolveParticipantNamesUseCase
import com.example.ripplechat.core.domain.usecase.chat.SendMediaMessageUseCase
import com.example.ripplechat.core.domain.usecase.chat.SendMessageUseCase
import com.example.ripplechat.core.domain.usecase.chat.SetGroupIconUseCase
import com.example.ripplechat.core.domain.usecase.chat.SetTypingUseCase
import com.example.ripplechat.core.domain.usecase.chat.TriggerFcmNotificationUseCase
import com.example.ripplechat.core.domain.usecase.chat.UnblockUserUseCase
import com.google.firebase.auth.FirebaseAuth
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.content.Context
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import javax.inject.Inject

/**
 * Presentation logic for the chat screen. Depends only on chat **use cases**
 * (never on the repository or Firebase directly), so all data access is mediated
 * by the domain layer. Cloudinary/OkHttp media-upload plumbing remains here as
 * framework integration; the resulting persistence still goes through use cases.
 */
@HiltViewModel
class ChatViewModel @Inject constructor(
    private val observeMessages: ObserveMessagesUseCase,
    private val sendMessageUseCase: SendMessageUseCase,
    private val sendMediaMessageUseCase: SendMediaMessageUseCase,
    private val editMessageUseCase: EditMessageUseCase,
    private val deleteMessageUseCase: DeleteMessageUseCase,
    private val clearChatUseCase: ClearChatUseCase,
    private val cacheMessage: CacheMessageUseCase,
    private val removeCachedMessage: RemoveCachedMessageUseCase,
    private val generateMessageId: GenerateMessageIdUseCase,
    private val observeTyping: ObserveTypingUseCase,
    private val observePresence: ObservePresenceUseCase,
    private val observeChatMetadata: ObserveChatMetadataUseCase,
    private val setTypingUseCase: SetTypingUseCase,
    private val getPeerInfo: GetPeerInfoUseCase,
    private val getUserName: GetUserNameUseCase,
    private val isUserBlocked: IsUserBlockedUseCase,
    private val blockUserUseCase: BlockUserUseCase,
    private val unblockUserUseCase: UnblockUserUseCase,
    private val triggerFcm: TriggerFcmNotificationUseCase,
    private val resolveParticipantNames: ResolveParticipantNamesUseCase,
    private val setGroupIconUseCase: SetGroupIconUseCase,
    private val removeParticipantUseCase: RemoveParticipantUseCase
) : ViewModel() {

    // Realtime observation jobs (messages / typing / presence / metadata). Started
    // in [init] and cancelled in [removeListeners] — collection lifetime owns the
    // underlying Firestore listeners (each use-case flow detaches on cancellation).
    private val observationJobs = mutableListOf<Job>()

    val currentUserId: String? = FirebaseAuth.getInstance().currentUser?.uid

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages = _messages.asStateFlow()

    private val _otherTyping = MutableStateFlow(false)
    val otherTyping = _otherTyping.asStateFlow()

    private var stopTypingJob: Job? = null
    private var currentChatId: String? = null
    private var peerUid: String? = null

    private val _peerOnline = MutableStateFlow(false)
    val peerOnline = _peerOnline.asStateFlow()
    private val _peerLastSeen = MutableStateFlow<Long?>(null)
    val peerLastSeen = _peerLastSeen.asStateFlow()

    // Peer's profile picture (1:1 chats) — shown in the chat header, tappable to expand.
    private val _peerProfilePic = MutableStateFlow<String?>(null)
    val peerProfilePic = _peerProfilePic.asStateFlow()

    // Full peer profile (name/email/upiId/pic) for the contact-info sheet.
    private val _peerInfo = MutableStateFlow<Map<String, Any>?>(null)
    val peerInfo = _peerInfo.asStateFlow()

    // Whether the current user has blocked the peer.
    private val _isPeerBlocked = MutableStateFlow(false)
    val isPeerBlocked = _isPeerBlocked.asStateFlow()

    // FIX: State for Delete Loader
    private val _isDeletingMessage = MutableStateFlow(false)
    val isDeletingMessage = _isDeletingMessage.asStateFlow()

    // Media upload state
    private val _isUploadingMedia = MutableStateFlow(false)
    val isUploadingMedia = _isUploadingMedia.asStateFlow()

    // One-shot UI effects (transient errors/messages) — not state, so they fire
    // exactly once and never replay on recomposition. Collected by ChatScreen.
    private val emitter = EventEmitter<UiEvent>()
    val events = emitter.events

    // Group / Chat Metadata
    private val _chatMetadata = MutableStateFlow<Map<String, Any>?>(null)
    val chatMetadata = _chatMetadata.asStateFlow()

    private val _participantNames = MutableStateFlow<Map<String, String>>(emptyMap())
    val participantNames = _participantNames.asStateFlow()

    // Current user's name, fetched once for outgoing notification payloads.
    private var currentUserName: String = "RippleChat User"

    private val client = OkHttpClient()
    private val SIGNATURE_URL = "https://auth-server-imagekit-for-ripplechat.onrender.com/cloudinary-auth"

    // --- Image Processing Helpers ---
    private fun loadBitmap(resolver: ContentResolver, uri: Uri): Bitmap {
        return with(resolver.openInputStream(uri)!!) {
            BitmapFactory.decodeStream(this).also { close() }
        }
    }

    fun resizeBitmap(bitmap: Bitmap, maxWidth: Int, maxHeight: Int): Bitmap {
        val ratio = minOf(maxWidth.toFloat() / bitmap.width, maxHeight.toFloat() / bitmap.height)
        if (ratio >= 1f) return bitmap
        val width = (bitmap.width * ratio).toInt()
        val height = (bitmap.height * ratio).toInt()
        return Bitmap.createScaledBitmap(bitmap, width, height, true)
    }
    // -----------------------------------------------------------------

    fun init(chatId: String, peerUid: String) {
        this.currentChatId = chatId
        this.peerUid = peerUid

        // Restart cleanly if re-initialised for a new chat.
        removeListeners()

        // Resolve the peer's avatar + full profile for the header / contact-info sheet
        // (1:1 only; groups use groupIcon metadata).
        if (peerUid.isNotBlank() && peerUid != "group") {
            viewModelScope.launch {
                val info = getPeerInfo(peerUid).getOrNull()
                _peerInfo.value = info
                _peerProfilePic.value = info?.get("profileImageUrl") as? String
            }
            currentUserId?.let { my ->
                viewModelScope.launch {
                    _isPeerBlocked.value = isUserBlocked(IsUserBlockedUseCase.Params(my, peerUid)).getOrNull() ?: false
                }
            }
        }

        // Observe messages (offline-first; remote→local sync runs while collected).
        observationJobs += viewModelScope.launch {
            observeMessages(chatId).collect { result ->
                result.getOrNull()?.let { _messages.value = it }
            }
        }

        currentUserId?.let { uid ->
            viewModelScope.launch {
                getUserName(uid).getOrNull()?.let { currentUserName = it }
            }
        }

        // Chat metadata (group name/icon/participants) + resolved participant names.
        currentUserId?.let { uid ->
            observationJobs += viewModelScope.launch {
                observeChatMetadata(ObserveChatMetadataUseCase.Params(uid, chatId)).collect { result ->
                    val data = result.getOrNull()
                    _chatMetadata.value = data
                    @Suppress("UNCHECKED_CAST")
                    val participants = data?.get("participants") as? List<String>
                    if (!participants.isNullOrEmpty()) {
                        launch {
                            resolveParticipantNames(
                                ResolveParticipantNamesUseCase.Params(participants, currentUserId)
                            ).getOrNull()?.let { _participantNames.value = it }
                        }
                    }
                }
            }
        }

        // Typing indicator.
        observationJobs += viewModelScope.launch {
            observeTyping(ObserveTypingUseCase.Params(chatId, peerUid)).collect { result ->
                result.getOrNull()?.let { _otherTyping.value = it }
            }
        }

        // Peer presence.
        observationJobs += viewModelScope.launch {
            observePresence(peerUid).collect { result ->
                result.getOrNull()?.let {
                    _peerOnline.value = it.online
                    _peerLastSeen.value = it.lastSeen
                }
            }
        }
    }

    fun closeChat() {
        removeListeners()
    }

    /** Wipe this 1:1 conversation (Cloudinary media + Firestore messages + local cache). */
    fun clearChat(onDone: () -> Unit = {}) {
        val myUid = currentUserId ?: return
        val peer = peerUid ?: return
        if (peer == "group") return
        viewModelScope.launch {
            clearChatUseCase(ClearChatUseCase.Params(myUid, peer))
                .onError { msg, t -> AppLogger.e("ChatViewModel", "clearChat failed: $msg", t) }
            onDone()
        }
    }

    fun blockPeer() {
        val myUid = currentUserId ?: return
        val peer = peerUid ?: return
        if (peer == "group") return
        viewModelScope.launch {
            blockUserUseCase(BlockUserUseCase.Params(myUid, peer))
                .onSuccess { _isPeerBlocked.value = true }
                .onError { msg, t -> AppLogger.e("ChatViewModel", "blockPeer failed: $msg", t) }
        }
    }

    fun unblockPeer() {
        val myUid = currentUserId ?: return
        val peer = peerUid ?: return
        viewModelScope.launch {
            unblockUserUseCase(UnblockUserUseCase.Params(myUid, peer))
                .onSuccess { _isPeerBlocked.value = false }
                .onError { msg, t -> AppLogger.e("ChatViewModel", "unblockPeer failed: $msg", t) }
        }
    }

    // --- Update Group Icon ---
    fun updateGroupIcon(context: Context, uri: Uri, chatId: String, participants: List<String>) {
        viewModelScope.launch {
            _isUploadingMedia.value = true
            try {
                val bytes = com.example.ripplechat.core.data.util.CloudinaryUploadHelper.uriToImageBytes(uri = uri, contentResolver = context.contentResolver)
                if (bytes != null) {
                    val url = com.example.ripplechat.core.data.util.CloudinaryUploadHelper.uploadImage(bytes, "group_icons/${chatId}_${System.currentTimeMillis()}")
                    if (url != null) {
                        setGroupIconUseCase(SetGroupIconUseCase.Params(chatId, url, participants))
                            .onError { msg, t -> AppLogger.e("ChatViewModel", "setGroupIcon failed: $msg", t) }
                    }
                }
            } catch (e: Exception) {
                AppLogger.e("ChatViewModel", "updateGroupIcon failed", e)
                emitter.tryEmit(UiEvent.ShowError("Failed to update group icon"))
            } finally {
                _isUploadingMedia.value = false
            }
        }
    }

    // --- Remove Participant ---
    fun removeParticipant(chatId: String, participantUidToRemove: String, currentParticipants: List<String>) {
        viewModelScope.launch {
            removeParticipantUseCase(
                RemoveParticipantUseCase.Params(chatId, participantUidToRemove, currentParticipants)
            ).onError { msg, t -> AppLogger.e("ChatViewModel", "removeParticipant failed: $msg", t) }
        }
    }

    // Media upload functionality - Cloudinary integration
    fun uploadMediaFile(resolver: ContentResolver, sourceUri: Uri, caption: String = "") {
        val uid = currentUserId ?: return
        val chatId = currentChatId ?: return
        val receiver = peerUid ?: return

        _isUploadingMedia.value = true
        val fileId = generateMessageId()
        val publicId = "chat_media_${chatId}_$fileId"
        val extension = android.webkit.MimeTypeMap.getFileExtensionFromUrl(sourceUri.toString()) ?: ""
        val mimeType = resolver.getType(sourceUri) ?: android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension) ?: ""
        val mediaTypeString = when {
            mimeType.startsWith("video/") -> "video"
            mimeType.startsWith("image/") -> "image"
            mimeType.startsWith("audio/") || sourceUri.toString().endsWith(".m4a") -> "audio"
            else -> "raw"
        }

        val tempLocalMsg = ChatMessage(
            messageId = fileId,
            chatId = chatId,
            senderId = uid,
            text = if (caption.isNotBlank()) caption else "Uploading File...",
            mediaUrl = sourceUri.toString(),
            isMedia = true,
            mediaType = mediaTypeString,
            timestamp = System.currentTimeMillis()
        )

        viewModelScope.launch {
            try {
                // 1. Get Signature from server
                val signatureResponse = withContext(Dispatchers.IO) {
                    try {
                        val jsonBody = JSONObject().apply { put("public_id", publicId) }.toString()
                        val mediaType = "application/json; charset=utf-8".toMediaType()
                        val requestBody = okhttp3.RequestBody.create(mediaType, jsonBody)
                        val request = Request.Builder().url(SIGNATURE_URL).post(requestBody).build()
                        client.newCall(request).execute()
                    } catch (e: IOException) {
                        throw Exception("Network request for signature failed", e)
                    }
                }
                if (!signatureResponse.isSuccessful) throw Exception("Failed to get signature from server: ${signatureResponse.code}")

                cacheMessage(tempLocalMsg)

                val signatureJson = signatureResponse.body?.string()
                val jsonObject = JSONObject(signatureJson)
                val signature = jsonObject.getString("signature")
                val timestamp = jsonObject.getLong("timestamp")
                val uploadPreset = jsonObject.getString("upload_preset")

                // 2. Read raw bytes directly to support GIFs, Videos, and Docs without compression corruption
                val uploadBytes = withContext(Dispatchers.IO) {
                    resolver.openInputStream(sourceUri)?.readBytes() ?: ByteArray(0)
                }

                // 3. Upload to Cloudinary
                withContext(Dispatchers.IO) {
                    val resourceTypeOption = when (mediaTypeString) {
                        "raw" -> "raw"
                        "audio" -> "video" // Cloudinary treats audio as video
                        else -> mediaTypeString
                    }
                    MediaManager.get().upload(uploadBytes)
                        .option("resource_type", resourceTypeOption)
                        .option("public_id", publicId)
                        .option("signature", signature)
                        .option("timestamp", timestamp)
                        .option("upload_preset", uploadPreset)
                        .callback(object : UploadCallback {
                            override fun onStart(requestId: String?) {}
                            override fun onProgress(requestId: String?, bytes: Long, totalBytes: Long) {}

                            override fun onSuccess(requestId: String?, resultData: MutableMap<Any?, Any?>?) {
                                val url = resultData?.get("secure_url") as? String
                                if (url != null) {
                                    sendMediaMessage(fileId, url, caption, mediaTypeString, receiver)
                                } else {
                                    AppLogger.e("ChatViewModel", "Upload succeeded but no URL returned.")
                                    viewModelScope.launch {
                                        removeCachedMessage(fileId)
                                        _isUploadingMedia.value = false
                                        emitter.tryEmit(UiEvent.ShowError("Upload succeeded but no media URL was returned."))
                                    }
                                }
                            }

                            override fun onError(requestId: String?, error: ErrorInfo?) {
                                AppLogger.e("ChatViewModel", "Cloudinary upload failed: ${error?.description}")
                                viewModelScope.launch {
                                    removeCachedMessage(fileId)
                                    _isUploadingMedia.value = false
                                    emitter.tryEmit(UiEvent.ShowError(error?.description ?: "Media upload failed due to network or server error."))
                                }
                            }
                            override fun onReschedule(requestId: String?, error: ErrorInfo?) {
                                viewModelScope.launch {
                                    _isUploadingMedia.value = false
                                    emitter.tryEmit(UiEvent.ShowError("Upload was rescheduled. Check connection."))
                                }
                            }
                        })
                        .dispatch()
                }
            } catch (t: Throwable) {
                removeCachedMessage(fileId)
                AppLogger.e("ChatViewModel", "Media file upload/processing failed.", t)
                viewModelScope.launch {
                    _isUploadingMedia.value = false
                    emitter.tryEmit(UiEvent.ShowError(t.localizedMessage ?: "File processing failed."))
                }
            }
        }
    }

    private fun sendMediaMessage(messageId: String, url: String, text: String, mediaType: String, receiver: String) {
        val chatId = currentChatId ?: return
        val sender = currentUserId ?: return

        viewModelScope.launch {
            sendMediaMessageUseCase(
                SendMediaMessageUseCase.Params(
                    chatId = chatId,
                    messageId = messageId,
                    mediaUrl = url,
                    text = text,
                    senderId = sender,
                    receiverId = receiver,
                    mediaType = mediaType
                )
            ).onSuccess {
                notifyForNewMessage(if (text.isNotBlank()) text else "📷 Photo")
            }.onError { msg, t ->
                AppLogger.e("ChatViewModel", "sendMediaMessage failed: $msg", t)
            }
            _isUploadingMedia.value = false
        }
    }

    fun editExistingMessage(messageId: String, newText: String) {
        val chatId = currentChatId ?: return
        viewModelScope.launch {
            editMessageUseCase(EditMessageUseCase.Params(chatId, messageId, newText))
                .onError { msg, t -> AppLogger.e("ChatViewModel", "Error editing message $messageId: $msg", t) }
        }
    }

    // FIX: Implemented Delete Loader
    fun deleteExistingMessage(messageId: String) {
        val chatId = currentChatId ?: return
        _isDeletingMessage.value = true
        viewModelScope.launch {
            deleteMessageUseCase(DeleteMessageUseCase.Params(chatId, messageId))
                .onError { msg, t -> AppLogger.e("ChatViewModel", "Error deleting message $messageId: $msg", t) }
            delay(500) // Small delay for UX feedback
            _isDeletingMessage.value = false
        }
    }

    fun sendLocationMessage(lat: Double, lng: Double) {
        val receiver = peerUid ?: return
        val messageId = generateMessageId()
        sendMediaMessage(
            messageId = messageId,
            url = "$lat,$lng",
            text = "Shared Location",
            mediaType = "location",
            receiver = receiver
        )
    }

    /**
     * Fire the offline push for a freshly-sent message. For 1:1 we notify the peer
     * (the backend also skips if they're online). For groups there is no single
     * recipient token, so we fan out to every participant except the sender and let
     * the backend's per-recipient presence check drop anyone who's currently online.
     */
    private fun notifyForNewMessage(messageText: String) {
        val sender = currentUserId ?: return
        val chatId = currentChatId ?: return
        val receiver = peerUid ?: return
        viewModelScope.launch {
            if (receiver == "group") {
                val participants = (_chatMetadata.value?.get("participants") as? List<*>)
                    ?.filterIsInstance<String>().orEmpty()
                participants.filter { it != sender }.forEach { pUid ->
                    triggerFcm(
                        TriggerFcmNotificationUseCase.Params(
                            recipientId = pUid,
                            senderId = sender,
                            messageText = messageText,
                            chatId = chatId,
                            senderName = currentUserName
                        )
                    )
                }
            } else if (!peerOnline.value) {
                triggerFcm(
                    TriggerFcmNotificationUseCase.Params(
                        recipientId = receiver,
                        senderId = sender,
                        messageText = messageText,
                        chatId = chatId,
                        senderName = currentUserName
                    )
                )
            }
        }
    }

    fun sendMessage(text: String) {
        val chatId = currentChatId ?: return
        val sender = currentUserId ?: return
        val receiver = peerUid ?: return

        viewModelScope.launch {
            sendMessageUseCase(SendMessageUseCase.Params(chatId, text, sender, receiver))
                .onSuccess { notifyForNewMessage(text) }
                .onError { msg, t -> AppLogger.e("ChatViewModel", "sendMessage failed: $msg", t) }
        }
    }

    fun updateTyping(isTyping: Boolean) {
        val chatId = currentChatId ?: return
        val uid = currentUserId ?: return
        setTypingUseCase(chatId, uid, isTyping)
    }

    fun scheduleStopTyping(delayMs: Long = 1200L) {
        stopTypingJob?.cancel()
        stopTypingJob = viewModelScope.launch {
            delay(delayMs)
            updateTyping(false)
        }
    }

    fun removeListeners() {
        observationJobs.forEach { it.cancel() }
        observationJobs.clear()
    }

    override fun onCleared() {
        super.onCleared()
        removeListeners()
    }
}
