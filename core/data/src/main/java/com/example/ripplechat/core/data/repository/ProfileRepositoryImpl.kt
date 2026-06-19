package com.example.ripplechat.core.data.repository

import com.example.ripplechat.core.domain.model.User
import com.example.ripplechat.core.domain.repository.ProfileRepository
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

/**
 * [ProfileRepository] backed by Firestore `users/{uid}`. Reads are a cold
 * [callbackFlow]; writes are field-scoped to preserve the fixed data model
 * (note the `name` update also maintains the `nameIndex` search field).
 */
class ProfileRepositoryImpl @Inject constructor(
    private val firestore: FirebaseFirestore
) : ProfileRepository {

    override fun observeProfile(uid: String): Flow<User> = callbackFlow {
        val registration = firestore.collection("users").document(uid)
            .addSnapshotListener { snap, e ->
                if (e != null) return@addSnapshotListener
                if (snap != null && snap.exists()) {
                    trySend(
                        User(
                            uid = uid,
                            name = snap.getString("name") ?: "",
                            email = snap.getString("email") ?: "",
                            profileImageUrl = snap.getString("profileImageUrl"),
                            upiId = snap.getString("upiId")
                        )
                    )
                }
            }
        awaitClose { registration.remove() }
    }

    override suspend fun updateName(uid: String, name: String) {
        firestore.collection("users").document(uid)
            .update(mapOf("name" to name, "nameIndex" to name.lowercase()))
            .await()
    }

    override suspend fun updateUpiId(uid: String, upiId: String) {
        firestore.collection("users").document(uid)
            .update("upiId", upiId)
            .await()
    }

    override suspend fun updateProfileImageUrl(uid: String, url: String) {
        firestore.collection("users").document(uid)
            .update("profileImageUrl", url)
            .await()
    }
}
