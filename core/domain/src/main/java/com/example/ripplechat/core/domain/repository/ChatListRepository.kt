package com.example.ripplechat.core.domain.repository

import com.example.ripplechat.core.domain.model.ChatListItem
import kotlinx.coroutines.flow.Flow

/**
 * The current user's conversation list (the Dashboard "Chats" tab). Backed by the
 * per-user denormalised `users/{uid}/chats` collection; exposed as a cold [Flow]
 * of mapped [ChatListItem]s so the dashboard never parses Firestore documents.
 */
interface ChatListRepository {

    /** Emits the user's chat list, newest activity first as ordered by the source. */
    fun observeUserChats(myUid: String): Flow<List<ChatListItem>>

    /** Reset the unread counter for a conversation the user just opened. */
    suspend fun markChatAsRead(myUid: String, chatId: String)

    /**
     * Remove a conversation from the dashboard and wipe its messages/media
     * (Cloudinary + Firestore + local cache). The peer can still be re-added via search.
     */
    suspend fun removeChat(myUid: String, peerUid: String)
}
