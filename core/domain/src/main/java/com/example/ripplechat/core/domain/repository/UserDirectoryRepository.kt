package com.example.ripplechat.core.domain.repository

import com.example.ripplechat.core.domain.model.User

/**
 * The user directory used by search and contact-add flows. Implementations resolve
 * the current user themselves, so callers never pass their own uid and the current
 * user is always excluded from results.
 */
interface UserDirectoryRepository {

    /** Every other user (excluding the signed-in user), for the search/selection list. */
    suspend fun getAllUsers(): List<User>

    /** Users whose name matches [query] (excluding the signed-in user). */
    suspend fun searchUsers(query: String): List<User>

    /** Add [peerUid] to the signed-in user's contacts. */
    suspend fun addContact(peerUid: String)
}
