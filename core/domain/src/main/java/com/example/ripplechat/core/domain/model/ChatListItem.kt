package com.example.ripplechat.core.domain.model

/**
 * A denormalised entry in a user's chat list (`users/{uid}/chats/{chatId}`).
 *
 * Each participant stores their own copy so the Dashboard renders without fan-in
 * queries. Group entries set [isGroup] and carry [groupName] / [groupIcon] /
 * [participants]; for groups [peerUid] equals the generated group id.
 */
data class ChatListItem(
    val chatId: String = "",
    val peerUid: String = "",
    val peerName: String = "",
    val peerProfilePic: String? = null,
    val lastMessage: String = "",
    val lastTimestamp: Long = 0,
    val unreadCount: Int = 0,
    val isMuted: Boolean = false,
    // Group fields
    val isGroup: Boolean = false,
    val groupName: String? = null,
    val groupIcon: String? = null,
    val participants: List<String> = emptyList()
)
