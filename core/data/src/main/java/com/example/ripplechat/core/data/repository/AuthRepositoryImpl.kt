package com.example.ripplechat.core.data.repository

import com.example.ripplechat.core.data.AuthPreferences
import com.example.ripplechat.core.data.firebase.FirebaseSource
import com.example.ripplechat.core.domain.repository.AuthRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

/**
 * [AuthRepository] backed by Firebase Auth + Firestore. Mirrors the app's existing
 * (interim) auth model: accounts are looked up by name/email in `users` and signed
 * in with the resolved email/password. See the architecture doc's auth roadmap.
 */
class AuthRepositoryImpl @Inject constructor(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val firebase: FirebaseSource,
    private val authPrefs: AuthPreferences
) : AuthRepository {

    override val savedCredentials: Flow<Pair<String?, String?>> = authPrefs.credentialsFlow

    override suspend fun login(identifier: String, password: String) {
        // Resolve the name-or-email identifier to an account.
        val byName = firestore.collection("users").whereEqualTo("name", identifier).get().await()
        val byEmail = firestore.collection("users").whereEqualTo("email", identifier).get().await()
        val snap = when {
            !byName.isEmpty -> byName
            !byEmail.isEmpty -> byEmail
            else -> throw Exception("User not found")
        }
        val email = snap.documents.first().getString("email") ?: throw Exception("User not found")

        auth.signInWithEmailAndPassword(email, password).await()
        firebase.currentUserUid()?.let { firebase.saveUserToken(it) }
    }

    override suspend fun signup(name: String, email: String, password: String) {
        // Enforce unique display name.
        val existing = firestore.collection("users").whereEqualTo("name", name).get().await()
        if (!existing.isEmpty) throw Exception("Username already exists")

        auth.createUserWithEmailAndPassword(email, password).await()
        val uid = auth.currentUser?.uid ?: throw Exception("Signup failed")

        val user = mapOf(
            "uid" to uid,
            "name" to name,
            "email" to email,
            "usernameIndex" to name.lowercase(),
            "profileImageUrl" to null
        )
        firestore.collection("users").document(uid).set(user).await()

        authPrefs.save(name, password)
        firebase.saveUserToken(uid)
    }
}
