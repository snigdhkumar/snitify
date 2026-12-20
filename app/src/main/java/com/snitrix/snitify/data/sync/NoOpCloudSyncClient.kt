package com.snitrix.snitify.data.sync

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Used automatically when SUPABASE_URL, SUPABASE_PUBLISHABLE_KEY, or
 * GOOGLE_WEB_CLIENT_ID are omitted (e.g., open-source builds from source).
 * Zero network calls, zero background workers, zero extra RAM.
 */
object NoOpCloudSyncClient : CloudSyncClient {
    override val isConfigured: Boolean = false
    override val authState: StateFlow<CloudAuthState> =
        MutableStateFlow<CloudAuthState>(CloudAuthState.Disabled).asStateFlow()
    override val syncState: StateFlow<SyncStatus> =
        MutableStateFlow<SyncStatus>(SyncStatus.Idle).asStateFlow()

    override fun init(context: Context) = Unit
    override suspend fun signInWithGoogle(activityContext: Context): Result<Unit> =
        Result.failure(IllegalStateException("Cloud sync is not configured in this build"))
    override suspend fun signOut(clearLocalLibrary: Boolean): Result<Unit> = Result.success(Unit)
    override suspend fun deleteAccount(): Result<Unit> = Result.success(Unit)
    override suspend fun syncNow(forceFullPull: Boolean): Result<Unit> = Result.success(Unit)
    override suspend fun flushOutboxOnly(): Result<Unit> = Result.success(Unit)
    override fun scheduleDebouncedPush() = Unit
    override fun onAppForeground() = Unit
}
