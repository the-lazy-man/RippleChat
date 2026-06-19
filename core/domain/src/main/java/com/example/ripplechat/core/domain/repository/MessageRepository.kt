package com.example.ripplechat.core.domain.repository

import com.example.ripplechat.core.domain.model.ChatMessage
import com.example.ripplechat.core.domain.model.PresenceState
import kotlinx.coroutines.flow.Flow

/**
 * Domain-facing abstraction over the chat (1:1 + group) data layer.
 *
 * Chat use cases depend on this interface, never on the concrete Firestore/Room
 * implementation, so the presentation layer is decoupled from Firebase. Realtime
 * sources are exposed as cold [Flow]s (the underlying listeners are attached on
 * collection and detached when collection stops) — no Firebase types leak across
 * this boundary.
 */
interface MessageRepository {

    // ---- ids & local cache -------------------------------------------------

    /** A fresh, unique message id (Firestore document id) for a new outgoing message. */
    fun generateMessageId(): String

    /**
     * Observe the conversation's messages. The returned flow keeps a remote
     * listener alive for [chatId] (mirroring added/edited/removed messages into
     * the local cache) and emits the cached list, so the UI always renders from a
     * single offline-first source. The listener is removed when collection stops.
     */
    fun observeMessages(chatId: String): Flow<List<ChatMessage>>

    /** Insert or replace a single message in the local cache (optimistic sends). */
    suspend fun insertOrUpdate(msg: ChatMessage)

    /** Remove a single message from the local cache (e.g. failed optimistic send). */
    suspend fun deleteLocal(messageId: String)

    // ---- send / edit / delete ---------------------------------------------

    suspend fun sendMessage(chatId: String, messageId: String, text: String, senderId: String, receiverId: String)

    suspend fun sendMediaMessage(
        chatId: String,
        messageId: String,
        mediaUrl: String,
        text: String,
        senderId: String,
        receiverId: String,
        mediaType: String
    )

    suspend fun editMessage(chatId: String, messageId: String, newText: String)

    suspend fun deleteMessage(chatId: String, messageId: String)

    /** Full 1:1 wipe — Cloudinary media + Firestore messages + local cache. */
    suspend fun clearChat(myUid: String, peerUid: String)

    // ---- realtime peripheral state ----------------------------------------

    /** Emits whether [peerUid] is currently typing in [chatId]. */
    fun observeTyping(chatId: String, peerUid: String): Flow<Boolean>

    /** Emits [peerUid]'s online/last-seen presence. */
    fun observePresence(peerUid: String): Flow<PresenceState>

    /**
     * Emits the current user's denormalised chat-metadata document
     * (`users/{myUid}/chats/{chatId}`) — used for group name/icon/participants.
     * Kept as a plain map (no Firebase types) so it can cross the domain boundary.
     */
    fun observeChatMetadata(myUid: String, chatId: String): Flow<Map<String, Any>?>

    /** Write the current user's typing flag for [chatId]. */
    fun setTyping(chatId: String, uid: String, isTyping: Boolean)

    // ---- users / peers -----------------------------------------------------

    /** Full peer user document (name, email, upiId, profileImageUrl…) or null. */
    suspend fun getUserInfo(uid: String): Map<String, Any>?

    /** Display name for [uid] (falls back to a generic label). */
    suspend fun getSenderName(uid: String): String

    suspend fun isUserBlocked(myUid: String, peerUid: String): Boolean
    suspend fun blockUser(myUid: String, peerUid: String)
    suspend fun unblockUser(myUid: String, peerUid: String)

    // ---- notifications -----------------------------------------------------

    /** Ask the backend to push an offline FCM notification to a single recipient. */
    suspend fun triggerFcmNotification(
        recipientId: String,
        senderId: String,
        messageText: String,
        chatId: String,
        senderName: String
    )

    // ---- group administration ---------------------------------------------

    /** Set the group icon URL on every participant's chat-metadata doc. */
    suspend fun setGroupIcon(chatId: String, iconUrl: String, participants: List<String>)

    /** Remove a participant from the group (update remaining members, drop the removed member's copy). */
    suspend fun removeParticipant(chatId: String, participantToRemove: String, currentParticipants: List<String>)
}
