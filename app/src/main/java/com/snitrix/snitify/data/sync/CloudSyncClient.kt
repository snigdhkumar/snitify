package com.snitrix.snitify.data.sync

import android.content.Context
import kotlinx.coroutines.flow.StateFlow

sealed interface CloudAuthState {
    data object Disabled : CloudAuthState
    data object SignedOut : CloudAuthState
    data object SigningIn : CloudAuthState
    data class SignedIn(
        val userId: String,
        val email: String,
        val displayName: String,
        val avatarUrl: String?
    ) : CloudAuthState
}

sealed interface SyncStatus {
    data object Idle : SyncStatus
    data object Syncing : SyncStatus
    data class Synced(val lastSyncedAtMs: Long) : SyncStatus
    data class Error(val message: String) : SyncStatus
}

interface CloudSyncClient {
    val isConfigured: Boolean
    val authState: StateFlow<CloudAuthState>
    val syncState: StateFlow<SyncStatus>

    fun init(context: Context)
    suspend fun signInWithGoogle(activityContext: Context): Result<Unit>
    suspend fun signOut(clearLocalLibrary: Boolean): Result<Unit>
    suspend fun deleteAccount(): Result<Unit>
    suspend fun syncNow(forceFullPull: Boolean = false): Result<Unit>
    suspend fun flushOutboxOnly(): Result<Unit>
    fun scheduleDebouncedPush()
    fun onAppForeground()
}
