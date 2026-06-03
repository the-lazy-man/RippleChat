package com.example.ripplechat.core.domain.model

/** The kind of media a [Status] carries. */
enum class MediaType {
    TEXT, IMAGE, VIDEO
}

/**
 * A 24-hour story/status. [expiresAt] drives expiry; [duration] is the per-item
 * view length in ms (≈5s for images, clip length for video). No-arg defaults
 * support Firestore deserialization.
 */
data class Status(
    val statusId: String = "",
    val userId: String = "",
    val mediaType: MediaType = MediaType.TEXT,
    val mediaUrl: String? = null,
    val caption: String? = null,
    val backgroundColor: String? = null, // For text-only statuses
    val timestamp: Long = 0,
    val expiresAt: Long = 0,
    val duration: Int = 5000 // Viewing duration in ms (5s for images, actual length for videos)
)
