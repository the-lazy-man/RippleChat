package com.example.ripplechat.core.domain.model

/**
 * A single chat message (1:1 or group) under `chats/{chatId}/messages/{messageId}`.
 *
 * `mediaType` discriminates text / image / video / location / voice payloads;
 * `senderName` is denormalised into the payload so group bubbles can render the
 * sender without an extra lookup. No-arg defaults support Firestore deserialization.
 */
data class ChatMessage(
    val messageId: String = "",
    val chatId: String = "",
    val senderId: String = "",
    val text: String = "",
    val timestamp: Long = 0,
    val edited: Boolean = false,
    val mediaUrl: String? = null,
    val isMedia: Boolean = false,
    val mediaType: String? = null,
    val senderName: String? = null
)
