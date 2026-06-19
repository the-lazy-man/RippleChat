package com.example.ripplechat.core.domain.repository

import com.example.ripplechat.core.domain.model.User
import kotlinx.coroutines.flow.Flow

/**
 * The signed-in user's own profile document (`users/{uid}`). Exposed as a cold
 * [Flow] of the domain [User] so the profile screen never reads Firestore directly;
 * updates are field-scoped to match the fixed data model.
 */
interface ProfileRepository {

    /** Emits the user's profile and every subsequent change. */
    fun observeProfile(uid: String): Flow<User>

    suspend fun updateName(uid: String, name: String)

    suspend fun updateUpiId(uid: String, upiId: String)

    suspend fun updateProfileImageUrl(uid: String, url: String)
}
