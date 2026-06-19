package com.example.ripplechat.core.domain.repository

import kotlinx.coroutines.flow.Flow

/**
 * Per-user notification mute preferences (local, DataStore-backed). Method names
 * mirror the existing data-layer store so it can implement this interface directly.
 */
interface MutePreferencesRepository {

    /** The set of muted user ids; emits on every change. */
    val mutedUsersFlow: Flow<Set<String>>

    suspend fun addMutedUser(userId: String)

    suspend fun removeMutedUser(userId: String)
}
