package com.example.ripplechat.core.data.repository

import com.example.ripplechat.core.data.firebase.FirebaseSource
import com.example.ripplechat.core.domain.model.Status
import com.example.ripplechat.core.domain.repository.StatusRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * [StatusRepository] backed by [FirebaseSource]. The status listeners are wrapped
 * as a single cold [Flow]; all listener handles are removed in `awaitClose`.
 */
class StatusRepositoryImpl @Inject constructor(
    private val firebase: FirebaseSource
) : StatusRepository {

    override fun observeStatuses(uids: List<String>): Flow<Map<String, List<Status>>> = callbackFlow {
        val registrations = firebase.listenStatuses(uids) { updated -> trySend(updated) }
        awaitClose { registrations.forEach { it.remove() } }
    }

    override suspend fun addStatus(myUid: String, status: Status) = firebase.addStatus(myUid, status)

    override suspend fun deleteStatus(myUid: String, statusId: String) = firebase.deleteStatus(myUid, statusId)

    override suspend fun deleteStatusMedia(mediaUrl: String, resourceType: String) =
        firebase.deleteStatusMedia(mediaUrl, resourceType)

    override suspend fun updateStatus(myUid: String, statusId: String, updates: Map<String, Any?>) =
        firebase.updateStatus(myUid, statusId, updates)

    override suspend fun getUserName(uid: String): String = withContext(Dispatchers.IO) {
        firebase.getUserInfo(uid)?.get("name") as? String ?: "Unknown"
    }
}
