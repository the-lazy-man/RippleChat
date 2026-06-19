package com.example.ripplechat.core.domain.model

/**
 * A peer's realtime presence: whether they're [online] and, if offline, when they
 * were [lastSeen] (epoch millis, null if never recorded). Kept as a plain domain
 * type so the presentation layer never touches the underlying Firestore document.
 */
data class PresenceState(
    val online: Boolean = false,
    val lastSeen: Long? = null
)
