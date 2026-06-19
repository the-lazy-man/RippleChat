package com.example.ripplechat.core.domain.repository

import com.example.ripplechat.core.domain.model.Status
import kotlinx.coroutines.flow.Flow

/**
 * 24-hour status/stories data. Realtime sources are cold [Flow]s (listeners attach
 * on collection, detach on cancellation), so the status feature never holds a
 * Firebase listener handle or parses Firestore documents itself.
 */
interface StatusRepository {

    /** Emits each listed user's current (unexpired) statuses, keyed by uid. */
    fun observeStatuses(uids: List<String>): Flow<Map<String, List<Status>>>

    suspend fun addStatus(myUid: String, status: Status)

    suspend fun deleteStatus(myUid: String, statusId: String)

    /** Delete the backing Cloudinary asset for an image/video status. */
    suspend fun deleteStatusMedia(mediaUrl: String, resourceType: String)

    suspend fun updateStatus(myUid: String, statusId: String, updates: Map<String, Any?>)

    /** Display name for [uid] (falls back to "Unknown"); used to label status rings. */
    suspend fun getUserName(uid: String): String
}
