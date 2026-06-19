package com.example.ripplechat.core.domain.repository

import kotlinx.coroutines.flow.Flow

/**
 * Authentication flows. Encapsulates the full sign-in / sign-up sequences
 * (directory lookup, Firebase Auth, user-doc creation, token + credential
 * persistence) behind one seam, so the presentation layer never orchestrates
 * Firebase/Firestore directly. Implementations throw on failure; the calling use
 * case maps the throwable to a user-facing message.
 */
interface AuthRepository {

    /**
     * Sign in with a name-or-email [identifier] and [password]. Resolves the
     * identifier to an account, authenticates, and registers the FCM token.
     */
    suspend fun login(identifier: String, password: String)

    /**
     * Create an account: ensures the name is unique, creates the auth user, writes
     * the `users/{uid}` document, persists credentials, and registers the FCM token.
     */
    suspend fun signup(name: String, email: String, password: String)

    /** Remembered (username, password) credentials for prefilling the login form. */
    val savedCredentials: Flow<Pair<String?, String?>>
}
