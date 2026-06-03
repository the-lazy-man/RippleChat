package com.example.ripplechat.core.domain.model

/**
 * A RippleChat user profile as stored in Firestore `users/{uid}`.
 *
 * Field names and defaults are part of the **fixed Firebase data model** — do not
 * rename without a migration. The no-arg defaults exist so Firestore's reflective
 * `toObject()` deserialization works.
 */
data class User(
    val uid: String = "",
    val name: String = "",
    val email: String = "",
    val usernameIndex: String = "",
    val profileImageUrl: String? = null,
    val fcmToken: String? = null,
    val upiId: String? = null
)
