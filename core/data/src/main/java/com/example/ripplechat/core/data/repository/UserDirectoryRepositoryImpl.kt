package com.example.ripplechat.core.data.repository

import com.example.ripplechat.core.data.firebase.FirebaseSource
import com.example.ripplechat.core.domain.model.User
import com.example.ripplechat.core.domain.repository.UserDirectoryRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * [UserDirectoryRepository] backed by [FirebaseSource]. Resolves the current user
 * internally (via the source) so callers never pass their own uid, and excludes
 * the current user from listings.
 */
class UserDirectoryRepositoryImpl @Inject constructor(
    private val firebase: FirebaseSource
) : UserDirectoryRepository {

    override suspend fun getAllUsers(): List<User> = withContext(Dispatchers.IO) {
        val me = firebase.currentUserUid()
        firebase.getAllUsers()
            .map { (id, data) -> data.toUser(id) }
            .filter { it.uid != me }
    }

    override suspend fun searchUsers(query: String): List<User> = withContext(Dispatchers.IO) {
        val me = firebase.currentUserUid() ?: ""
        firebase.searchUsersByName(query, me).map { (id, data) -> data.toUser(id) }
    }

    override suspend fun addContact(peerUid: String): Unit = withContext(Dispatchers.IO) {
        val me = firebase.currentUserUid() ?: return@withContext
        firebase.addContact(me, peerUid)
    }

    private fun Map<String, Any>.toUser(id: String) = User(
        uid = id,
        name = this["name"] as? String ?: "",
        email = this["email"] as? String ?: "",
        profileImageUrl = this["profileImageUrl"] as? String
    )
}
