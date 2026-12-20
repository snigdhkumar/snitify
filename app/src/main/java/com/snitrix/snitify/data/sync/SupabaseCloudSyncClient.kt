package com.snitrix.snitify.data.sync

import android.content.ContentValues
import android.content.Context
import android.content.SharedPreferences
import android.database.sqlite.SQLiteDatabase
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.snitrix.snitify.data.datastore.OnboardingDataStore
import com.snitrix.snitify.data.db.DatabaseManager
import com.snitrix.snitify.data.db.SyncOutboxEntry
import com.snitrix.snitify.ui.theme.AppTheme
import com.snitrix.snitify.ui.theme.ThemeManager
import com.snitrix.snitify.ui.theme.ThemeMode
import com.snitrix.snitify.utils.ProfileManager
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.Google
import io.github.jan.supabase.auth.providers.builtin.IDToken
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import timber.log.Timber
import java.security.MessageDigest
import java.util.UUID

/**
 * Production offline-first Supabase sync client:
 * - Zero Realtime WebSockets (no persistent battery/quota drain)
 * - Installs only Auth + Postgrest
 * - Batched debounced pushes via 1 RPC (`push_changes`)
 * - Cursor-based delta pulls via 1 RPC (`pull_changes`), throttled to 15 min on foreground
 * - Local SQLite remains the sole source of truth for the UI
 */
class SupabaseCloudSyncClient(
    private val supabaseUrl: String,
    private val publishableKey: String,
    private val googleWebClientId: String
) : CloudSyncClient {

    override val isConfigured: Boolean = true

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val syncMutex = Mutex()
    private val json = Json { ignoreUnknownKeys = true }

    private var appContext: Context? = null
    private var prefs: SharedPreferences? = null
    private var supabase: SupabaseClient? = null
    @Volatile private var initialized = false

    private val _authState = MutableStateFlow<CloudAuthState>(CloudAuthState.SignedOut)
    override val authState: StateFlow<CloudAuthState> = _authState.asStateFlow()

    private val _syncState = MutableStateFlow<SyncStatus>(SyncStatus.Idle)
    override val syncState: StateFlow<SyncStatus> = _syncState.asStateFlow()

    override fun init(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            initialized = true
            appContext = context.applicationContext
            prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val lastMs = prefs?.getLong(KEY_LAST_SYNCED_MS, 0L) ?: 0L
            if (lastMs > 0L) {
                _syncState.value = SyncStatus.Synced(lastMs)
            }

            // Wire SQLite outbox hooks cleanly
            DatabaseManager.isSyncEnabled = { _authState.value is CloudAuthState.SignedIn }
            DatabaseManager.onSyncMutationListener = { scheduleDebouncedPush() }
        }

        // Lazy-initialize Supabase client off main thread so Frame 1 never stalls
        scope.launch {
            runCatching {
                val client = ensureSupabase()
                client.auth.sessionStatus.collect { status ->
                    when (status) {
                        is SessionStatus.Authenticated -> {
                            val user = status.session.user
                            val meta = user?.userMetadata
                            val name = meta?.get("full_name")?.jsonPrimitive?.contentOrNull
                                ?: meta?.get("name")?.jsonPrimitive?.contentOrNull
                                ?: ProfileManager.displayName.value
                            val avatar = meta?.get("avatar_url")?.jsonPrimitive?.contentOrNull
                                ?: meta?.get("picture")?.jsonPrimitive?.contentOrNull
                            _authState.value = CloudAuthState.SignedIn(
                                userId = user?.id.orEmpty(),
                                email = user?.email.orEmpty(),
                                displayName = name,
                                avatarUrl = avatar
                            )
                        }
                        is SessionStatus.NotAuthenticated -> {
                            if (_authState.value !is CloudAuthState.SigningIn) {
                                _authState.value = CloudAuthState.SignedOut
                            }
                        }
                        else -> Unit
                    }
                }
            }.onFailure { e ->
                Timber.tag(TAG).e(e, "Failed to initialize Supabase client")
            }
        }
    }

    private fun ensureSupabase(): SupabaseClient {
        supabase?.let { return it }
        return synchronized(this) {
            supabase ?: createSupabaseClient(
                supabaseUrl = supabaseUrl,
                supabaseKey = publishableKey
            ) {
                install(Auth) {
                    alwaysAutoRefresh = true
                    autoLoadFromStorage = true
                }
                install(Postgrest)
            }.also { supabase = it }
        }
    }

    /**
     * Ensures the Supabase JWT is fresh before calling an RPC (fixing PGRST303: JWT expired),
     * and transparently refreshes + retries once if PostgREST still reports an expired token.
     */
    @OptIn(kotlin.time.ExperimentalTime::class)
    private suspend fun <T> withFreshSession(block: suspend (SupabaseClient) -> T): T {
        val client = ensureSupabase()
        val session = client.auth.currentSessionOrNull()
        val expiresAtSec = session?.expiresAt?.epochSeconds
        val nowSec = System.currentTimeMillis() / 1000L
        if (expiresAtSec != null && expiresAtSec - nowSec <= 60L) {
            runCatching { client.auth.refreshCurrentSession() }
                .onFailure { Timber.tag(TAG).w(it, "Proactive session refresh failed") }
        }
        return try {
            block(client)
        } catch (e: Exception) {
            if (isJwtExpiredError(e)) {
                Timber.tag(TAG).i("JWT expired (PGRST303) — refreshing session and retrying once")
                client.auth.refreshCurrentSession()
                block(client)
            } else {
                throw e
            }
        }
    }

    private fun isJwtExpiredError(e: Exception): Boolean {
        val msg = e.message.orEmpty()
        return msg.contains("PGRST303", ignoreCase = true) ||
            msg.contains("JWT expired", ignoreCase = true) ||
            msg.contains("token is expired", ignoreCase = true)
    }

    private fun formatFriendlyError(raw: String?): String {
        val msg = raw.orEmpty()
        if (msg.contains("RATE_LIMITED", ignoreCase = true)) {
            val seconds = Regex("RATE_LIMITED:(\\d+)").find(msg)?.groupValues?.getOrNull(1)?.toIntOrNull()
            return if (seconds != null && seconds >= 60) {
                val mins = kotlin.math.ceil(seconds / 60.0).toInt()
                "Please wait $mins ${if (mins == 1) "minute" else "minutes"} before trying again."
            } else if (seconds != null && seconds > 0) {
                "Please wait $seconds ${if (seconds == 1) "second" else "seconds"} before trying again."
            } else {
                "Too many changes. Please wait a moment before trying again."
            }
        }
        if (msg.contains("PGRST303", ignoreCase = true) || msg.contains("JWT expired", ignoreCase = true)) {
            return "Session expired. Please sign in again."
        }
        return msg.ifBlank { "Sync failed" }
    }

    override suspend fun signInWithGoogle(activityContext: Context): Result<Unit> {
        val ctx = appContext ?: activityContext.applicationContext
        _authState.value = CloudAuthState.SigningIn
        return try {
            val rawNonce = UUID.randomUUID().toString()
            val hashedNonce = sha256Hex(rawNonce)

            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(googleWebClientId)
                .setAutoSelectEnabled(false)
                .setNonce(hashedNonce)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val credentialManager = CredentialManager.create(activityContext)
            val result = credentialManager.getCredential(
                request = request,
                context = activityContext
            )
            val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(result.credential.data)
            val idTokenString = googleIdTokenCredential.idToken

            val client = ensureSupabase()
            withContext(Dispatchers.IO) {
                client.auth.signInWith(IDToken) {
                    idToken = idTokenString
                    provider = Google
                    nonce = rawNonce
                }
                val user = client.auth.currentUserOrNull()
                val meta = user?.userMetadata
                val googleName = meta?.get("full_name")?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotBlank() }
                    ?: meta?.get("name")?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotBlank() }
                val localCustomName = ProfileManager.displayName.value.trim()
                    .takeIf { it.isNotEmpty() && !it.equals("User", ignoreCase = true) }
                val avatar = meta?.get("avatar_url")?.jsonPrimitive?.contentOrNull
                    ?: meta?.get("picture")?.jsonPrimitive?.contentOrNull

                _authState.value = CloudAuthState.SignedIn(
                    userId = user?.id.orEmpty(),
                    email = user?.email.orEmpty(),
                    displayName = localCustomName ?: googleName ?: "User",
                    avatarUrl = avatar
                )

                val localCustomBio = ProfileManager.bio.value.trim()
                    .takeIf { it.isNotEmpty() && !it.equals("Listening on Snitify", ignoreCase = true) }

                // Guest -> Signed-In merge rules:
                // - Collections (playlists, likes, podcasts, recent): union merge
                // - Display name: local custom name -> existing cloud name -> Google name
                // - Bio: local custom bio -> existing cloud bio -> default
                // - Avatar (Option A): existing cloud custom Base64 wins over guest photo;
                //   otherwise guest Base64 (or Google URL) is preserved & uploaded.
                DatabaseManager.init(ctx)
                val lastCursor = prefs?.getString(KEY_LAST_PULLED_AT, null)
                if (lastCursor.isNullOrBlank()) {
                    val pullResult = runCatching {
                        withFreshSession { sc ->
                            sc.postgrest.rpc(
                                function = "pull_changes",
                                parameters = buildJsonObject { put("p_since", EPOCH_ISO) }
                            ).decodeAs<JsonObject>()
                        }
                    }
                    pullResult.onSuccess { initialPull ->
                        // Auto-merge guest playlists that share the exact same name (case-insensitive)
                        // with an existing cloud playlist by adopting the cloud playlist UUID BEFORE enqueueing.
                        (initialPull["playlists"] as? JsonArray)?.forEach { el ->
                            val pl = el.jsonObject
                            val isDeleted = pl["is_deleted"]?.jsonPrimitive?.booleanOrNull == true
                            val remoteId = pl["id"]?.jsonPrimitive?.contentOrNull
                            val remotePlName = pl["name"]?.jsonPrimitive?.contentOrNull
                            if (!isDeleted && !remoteId.isNullOrBlank() && !remotePlName.isNullOrBlank()) {
                                DatabaseManager.remapLocalPlaylistRemoteIdByName(remotePlName, remoteId)
                            }
                        }

                        // Queue local guest items now (after UUID remapping, before merging remote rows)
                        DatabaseManager.enqueueAllLocalForSync()

                        val remoteName = (initialPull["profile"] as? JsonObject)
                            ?.get("display_name")?.jsonPrimitive?.contentOrNull?.trim()
                            ?.takeIf { it.isNotBlank() && !it.equals("User", ignoreCase = true) }
                        val resolvedName = localCustomName ?: remoteName ?: googleName
                        if (!resolvedName.isNullOrBlank()) {
                            ProfileManager.setDisplayName(resolvedName, syncToCloud = false)
                            _authState.value = CloudAuthState.SignedIn(
                                userId = user?.id.orEmpty(),
                                email = user?.email.orEmpty(),
                                displayName = resolvedName,
                                avatarUrl = avatar
                            )
                        }
                        applyPullResponse(
                            obj = initialPull,
                            preserveLocalCustomName = localCustomName != null,
                            preserveLocalCustomBio = localCustomBio != null
                        )
                    }.onFailure {
                        DatabaseManager.enqueueAllLocalForSync()
                        if (localCustomName == null && !googleName.isNullOrBlank()) {
                            ProfileManager.setDisplayName(googleName, syncToCloud = false)
                        }
                    }
                }
                syncNow(forceFullPull = lastCursor.isNullOrBlank())
            }
            Result.success(Unit)
        } catch (e: GetCredentialCancellationException) {
            _authState.value = CloudAuthState.SignedOut
            Result.failure(e)
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "Google sign-in failed")
            _authState.value = CloudAuthState.SignedOut
            Result.failure(e)
        }
    }

    override suspend fun signOut(clearLocalLibrary: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            // 1. Flip auth state FIRST so no late outbox entries can be queued during teardown
            _authState.value = CloudAuthState.SignedOut
            _syncState.value = SyncStatus.Idle
            appContext?.let { SyncWorker.cancelPending(it) }
            // 2. Stop active playback immediately so the old song cannot re-log into the next account
            withContext(Dispatchers.Main) {
                runCatching { com.snitrix.snitify.playback.PlaybackManager.stopPlaybackAndService() }
            }
            runCatching { ensureSupabase().auth.signOut() }
            appContext?.let { ctx ->
                runCatching {
                    CredentialManager.create(ctx).clearCredentialState(ClearCredentialStateRequest())
                }
            }
            prefs?.edit()
                ?.remove(KEY_LAST_PULLED_AT)
                ?.remove(KEY_LAST_PULL_CHECK_MS)
                ?.remove(KEY_LAST_SYNCED_MS)
                ?.remove(KEY_PENDING_PULL_RETRY)
                ?.apply()
            DatabaseManager.clearSyncOutbox()
            if (clearLocalLibrary) {
                DatabaseManager.clearSyncedUserLibraryData()
                appContext?.let { ctx ->
                    ProfileManager.resetForSignOut(ctx)
                    OnboardingDataStore(ctx).clearAllForSignOut()
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "Sign out failed")
            Result.failure(e)
        }
    }

    override suspend fun deleteAccount(): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val ctx = appContext
            // Refresh JWT if expired, then delete auth user + cascade all cloud rows on Postgres
            withFreshSession { sc ->
                sc.postgrest.rpc(function = "delete_my_account")
            }
            _authState.value = CloudAuthState.SignedOut
            _syncState.value = SyncStatus.Idle
            ctx?.let { SyncWorker.cancelPending(it) }
            withContext(Dispatchers.Main) {
                runCatching { com.snitrix.snitify.playback.PlaybackManager.stopPlaybackAndService() }
            }
            runCatching { ensureSupabase().auth.signOut() }
            ctx?.let {
                runCatching {
                    CredentialManager.create(it).clearCredentialState(ClearCredentialStateRequest())
                }
                ProfileManager.removeAvatar(it)
            }
            prefs?.edit()
                ?.remove(KEY_LAST_PULLED_AT)
                ?.remove(KEY_LAST_PULL_CHECK_MS)
                ?.remove(KEY_LAST_SYNCED_MS)
                ?.remove(KEY_PENDING_PULL_RETRY)
                ?.apply()
            DatabaseManager.clearSyncOutbox()
            DatabaseManager.clearSyncedUserLibraryData()
            ctx?.let {
                ProfileManager.resetForSignOut(it)
                OnboardingDataStore(it).clearAllForSignOut()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "Delete account failed")
            Result.failure(IllegalStateException(formatFriendlyError(e.message), e))
        }
    }

    override fun scheduleDebouncedPush() {
        val ctx = appContext ?: return
        if (_authState.value !is CloudAuthState.SignedIn) return
        SyncWorker.scheduleDebouncedPush(ctx, delaySeconds = 8L)
    }

    override fun onAppForeground() {
        if (_authState.value !is CloudAuthState.SignedIn) return
        val needsRetry = prefs?.getBoolean(KEY_PENDING_PULL_RETRY, false) == true
        val hasCursor = !prefs?.getString(KEY_LAST_PULLED_AT, null).isNullOrBlank()
        val lastPullCheck = prefs?.getLong(KEY_LAST_PULL_CHECK_MS, 0L) ?: 0L
        val now = System.currentTimeMillis()
        // Bypass the 15-min throttle if a previous pull failed or initial cursor was never committed
        if (!needsRetry && hasCursor && now - lastPullCheck < FOREGROUND_PULL_THROTTLE_MS) {
            return
        }
        scope.launch {
            syncNow(forceFullPull = !hasCursor)
        }
    }

    override suspend fun flushOutboxOnly(): Result<Unit> = withContext(Dispatchers.IO) {
        if (_authState.value !is CloudAuthState.SignedIn) return@withContext Result.success(Unit)
        syncMutex.withLock {
            runCatching { pushAllPendingBatches() }
                .onSuccess {
                    val now = System.currentTimeMillis()
                    prefs?.edit()?.putLong(KEY_LAST_SYNCED_MS, now)?.apply()
                    _syncState.value = SyncStatus.Synced(now)
                }
                .onFailure { e ->
                    Timber.tag(TAG).w(e, "Outbox push failed")
                    _syncState.value = SyncStatus.Error(formatFriendlyError(e.message))
                }
        }
    }

    override suspend fun syncNow(forceFullPull: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        if (_authState.value !is CloudAuthState.SignedIn) return@withContext Result.success(Unit)
        syncMutex.withLock {
            _syncState.value = SyncStatus.Syncing
            runCatching {
                // 1. Push any local dirty changes first in batched RPCs
                pushAllPendingBatches()

                // 2. Pull delta changes since last cursor in 1 single RPC
                val since = if (forceFullPull) EPOCH_ISO else (prefs?.getString(KEY_LAST_PULLED_AT, EPOCH_ISO) ?: EPOCH_ISO)
                val rpcResult = withFreshSession { sc ->
                    sc.postgrest.rpc(
                        function = "pull_changes",
                        parameters = buildJsonObject { put("p_since", since) }
                    ).decodeAs<JsonObject>()
                }

                applyPullResponse(rpcResult)

                val serverTime = rpcResult["server_time"]?.jsonPrimitive?.contentOrNull
                val now = System.currentTimeMillis()
                prefs?.edit()?.apply {
                    if (!serverTime.isNullOrBlank()) putString(KEY_LAST_PULLED_AT, serverTime)
                    putLong(KEY_LAST_PULL_CHECK_MS, now)
                    putLong(KEY_LAST_SYNCED_MS, now)
                    putBoolean(KEY_PENDING_PULL_RETRY, false)
                }?.apply()
                _syncState.value = SyncStatus.Synced(now)
            }.onFailure { e ->
                Timber.tag(TAG).e(e, "Cloud sync failed")
                // Keep old cursor intact and schedule automatic exponential backoff retry
                prefs?.edit()?.putBoolean(KEY_PENDING_PULL_RETRY, true)?.apply()
                appContext?.let { SyncWorker.schedulePullRetry(it) }
                _syncState.value = SyncStatus.Error(formatFriendlyError(e.message))
            }
        }
    }

    private suspend fun pushAllPendingBatches() {
        val ctx = appContext ?: return
        var safetyIterations = 0
        while (safetyIterations < 20) {
            safetyIterations++
            val batch = DatabaseManager.getSyncOutboxEntries(limit = 180)
            if (batch.isEmpty()) break

            val payload = buildPushPayload(ctx, batch)
            if (payload.isNotEmpty()) {
                withFreshSession { sc ->
                    sc.postgrest.rpc(
                        function = "push_changes",
                        parameters = buildJsonObject { put("p_payload", payload) }
                    )
                }
            }
            DatabaseManager.deleteOutboxEntries(batch)
        }
    }

    private suspend fun buildPushPayload(ctx: Context, entries: List<SyncOutboxEntry>): JsonObject {
        val byType = entries.groupBy { it.entityType }
        val signedIn = _authState.value as? CloudAuthState.SignedIn
        val onboarding = OnboardingDataStore(ctx)
        val settingsPrefs = ctx.getSharedPreferences("snitify_settings", Context.MODE_PRIVATE)

        val favoritesJson = buildJsonArray {
            byType["favorite"].orEmpty().forEach { e ->
                if (e.op == "delete") {
                    add(buildJsonObject {
                        put("song_id", e.entityId)
                        put("is_deleted", true)
                    })
                } else {
                    val song = DatabaseManager.getFavoriteById(e.entityId)
                    if (song != null) {
                        add(buildJsonObject {
                            put("song_id", song.id)
                            put("title", song.title.take(256))
                            put("artist", song.artist.take(256))
                            put("album", song.album.take(256))
                            put("duration", song.duration.coerceIn(0, 86400))
                            put("cover_url", sanitizeRemoteUrl(song.coverUrl))
                            put("is_deleted", false)
                        })
                    }
                }
            }
        }

        val playlistsJson = buildJsonArray {
            byType["playlist"].orEmpty().forEach { e ->
                if (e.op == "delete") {
                    add(buildJsonObject {
                        put("id", e.entityId)
                        put("name", "Deleted")
                        put("is_deleted", true)
                    })
                } else {
                    val pl = DatabaseManager.getPlaylistForSync(e.entityId)
                    if (pl != null) {
                        add(buildJsonObject {
                            put("id", pl.first)
                            put("name", pl.second.take(120))
                            put("cover_url", sanitizeRemoteUrl(pl.third.orEmpty()).ifBlank { null })
                            put("is_deleted", false)
                        })
                    }
                }
            }
        }

        val playlistSongsJson = buildJsonArray {
            byType["playlist_song"].orEmpty().forEach { e ->
                val parts = e.entityId.split("::", limit = 2)
                if (parts.size != 2) return@forEach
                val remotePlId = parts[0]
                val songId = parts[1]
                if (e.op == "delete") {
                    add(buildJsonObject {
                        put("playlist_id", remotePlId)
                        put("song_id", songId)
                        put("is_deleted", true)
                    })
                } else {
                    val localPlId = DatabaseManager.getLocalPlaylistIdByRemoteId(remotePlId) ?: return@forEach
                    val song = DatabaseManager.getPlaylistSongForSync(localPlId, songId) ?: return@forEach
                    add(buildJsonObject {
                        put("playlist_id", remotePlId)
                        put("song_id", song.id)
                        put("title", song.title.take(256))
                        put("artist", song.artist.take(256))
                        put("album", song.album.take(256))
                        put("duration", song.duration.coerceIn(0, 86400))
                        put("cover_url", sanitizeRemoteUrl(song.coverUrl))
                        put("position", 0)
                        put("is_deleted", false)
                    })
                }
            }
        }

        val podcastsJson = buildJsonArray {
            byType["podcast"].orEmpty().forEach { e ->
                if (e.op == "delete") {
                    add(buildJsonObject {
                        put("podcast_id", e.entityId)
                        put("is_deleted", true)
                    })
                } else {
                    val pod = DatabaseManager.getFollowedPodcastById(e.entityId) ?: return@forEach
                    add(buildJsonObject {
                        put("podcast_id", pod.id)
                        put("title", pod.title.take(256))
                        put("author", pod.author.take(256))
                        put("thumbnail", sanitizeRemoteUrl(pod.thumbnail))
                        put("is_deleted", false)
                    })
                }
            }
        }

        val recentJson = if (!byType["recent"].isNullOrEmpty()) {
            buildJsonArray {
                DatabaseManager.getRecentlyPlayedForSync().take(20).forEach { (song, playedAt) ->
                    add(buildJsonObject {
                        put("song_id", song.id)
                        put("title", song.title.take(256))
                        put("artist", song.artist.take(256))
                        put("album", song.album.take(256))
                        put("duration", song.duration.coerceIn(0, 86400))
                        put("cover_url", sanitizeRemoteUrl(song.coverUrl))
                        put("played_at", playedAt)
                    })
                }
            }
        } else null

        val profileJson = if (!byType["profile"].isNullOrEmpty()) {
            val customBase64 = ProfileManager.avatarBase64.value
                ?.takeIf { SAFE_BASE64_AVATAR_REGEX.matches(it) && it.length <= 75000 }
            val avatarPayload = customBase64
                ?: signedIn?.avatarUrl?.takeIf { SAFE_HTTP_URL_REGEX.matches(it) && it.length <= 600 }
            buildJsonObject {
                put("display_name", ProfileManager.sanitizeText(ProfileManager.displayName.value, ProfileManager.MAX_DISPLAY_NAME_LEN))
                put("bio", ProfileManager.sanitizeText(ProfileManager.bio.value, ProfileManager.MAX_BIO_LEN))
                if (!avatarPayload.isNullOrBlank()) {
                    put("avatar_url", avatarPayload)
                } else {
                    put("avatar_url", "")
                }
            }
        } else null

        val prefsJson = if (!byType["prefs"].isNullOrEmpty()) {
            val langs = onboarding.selectedLanguages.first()
            val artists = onboarding.selectedArtists.first()
            buildJsonObject {
                put("languages", buildJsonArray { langs.forEach { add(JsonPrimitive(it)) } })
                put("artists", buildJsonArray { artists.forEach { add(JsonPrimitive(it)) } })
                put("theme", ThemeManager.currentTheme.value.key)
                put("theme_mode", ThemeManager.themeMode.value.key)
                put("audio_quality", settingsPrefs.getString("audio_quality_option", "auto") ?: "auto")
                put("lyrics_enabled", ThemeManager.lyricsEnabled.value)
            }
        } else null

        return buildJsonObject {
            if (profileJson != null) put("profile", profileJson)
            if (prefsJson != null) put("preferences", prefsJson)
            if (favoritesJson.isNotEmpty()) put("favorites", favoritesJson)
            if (playlistsJson.isNotEmpty()) put("playlists", playlistsJson)
            if (playlistSongsJson.isNotEmpty()) put("playlist_songs", playlistSongsJson)
            if (podcastsJson.isNotEmpty()) put("followed_podcasts", podcastsJson)
            if (recentJson != null && recentJson.isNotEmpty()) put("recently_played", recentJson)
        }
    }

    private suspend fun applyPullResponse(
        obj: JsonObject,
        preserveLocalCustomName: Boolean = false,
        preserveLocalCustomBio: Boolean = false
    ) {
        val ctx = appContext ?: return

        // 1. Profile
        (obj["profile"] as? JsonObject)?.let { p ->
            val remoteName = p["display_name"]?.jsonPrimitive?.contentOrNull?.trim()
            if (!remoteName.isNullOrBlank() && !remoteName.equals("User", ignoreCase = true) && !preserveLocalCustomName) {
                ProfileManager.setDisplayName(remoteName, syncToCloud = false)
            }
            val remoteBio = p["bio"]?.jsonPrimitive?.contentOrNull?.trim()
            if (remoteBio != null && !preserveLocalCustomBio) {
                ProfileManager.setBio(remoteBio, syncToCloud = false)
            }
            // Option A: existing cloud custom Base64 avatar wins over guest photo
            p["avatar_url"]?.jsonPrimitive?.contentOrNull?.let { remoteAvatar ->
                if (remoteAvatar.startsWith("data:image/")) {
                    ProfileManager.setRemoteAvatarBase64(ctx, remoteAvatar)
                }
            }
        }

        // 2. Preferences
        (obj["preferences"] as? JsonObject)?.get("prefs")?.let { prefsEl ->
            val prefsObj = prefsEl as? JsonObject ?: return@let
            val onboarding = OnboardingDataStore(ctx)
            val langs = (prefsObj["languages"] as? JsonArray)?.mapNotNull { it.jsonPrimitive.contentOrNull }?.toSet()
            val artists = (prefsObj["artists"] as? JsonArray)?.mapNotNull { it.jsonPrimitive.contentOrNull }?.toSet()
            if (!langs.isNullOrEmpty()) onboarding.updateLanguages(langs, syncToCloud = false)
            if (!artists.isNullOrEmpty()) onboarding.updateArtists(artists, syncToCloud = false)

            prefsObj["theme_mode"]?.jsonPrimitive?.contentOrNull?.let { key ->
                ThemeMode.entries.firstOrNull { it.key == key }?.let { ThemeManager.setThemeMode(it) }
            }
            prefsObj["theme"]?.jsonPrimitive?.contentOrNull?.let { key ->
                AppTheme.entries.firstOrNull { it.key == key }?.let { ThemeManager.setTheme(it) }
            }
            prefsObj["lyrics_enabled"]?.jsonPrimitive?.booleanOrNull?.let {
                ThemeManager.setLyricsEnabled(it)
            }
            prefsObj["audio_quality"]?.jsonPrimitive?.contentOrNull?.let { q ->
                ctx.getSharedPreferences("snitify_settings", Context.MODE_PRIVATE)
                    .edit().putString("audio_quality_option", q).apply()
            }
        }

        // 3. Apply relational library tables in one atomic SQLite transaction
        DatabaseManager.runRemoteSyncTransaction { db ->
            // Favorites
            (obj["favorites"] as? JsonArray)?.forEach { el ->
                val f = el.jsonObject
                val songId = f["song_id"]?.jsonPrimitive?.contentOrNull ?: return@forEach
                val deleted = f["is_deleted"]?.jsonPrimitive?.booleanOrNull == true
                if (deleted) {
                    db.delete("favorites", "id = ?", arrayOf(songId))
                } else {
                    val values = ContentValues().apply {
                        put("id", songId)
                        put("title", f["title"]?.jsonPrimitive?.contentOrNull.orEmpty())
                        put("artist", f["artist"]?.jsonPrimitive?.contentOrNull.orEmpty())
                        put("album", f["album"]?.jsonPrimitive?.contentOrNull.orEmpty())
                        put("duration", f["duration"]?.jsonPrimitive?.intOrNull ?: 0)
                        put("cover_url", f["cover_url"]?.jsonPrimitive?.contentOrNull.orEmpty())
                    }
                    db.insertWithOnConflict("favorites", null, values, SQLiteDatabase.CONFLICT_REPLACE)
                }
            }

            // Playlists (mapped by remote_id UUID)
            (obj["playlists"] as? JsonArray)?.forEach { el ->
                val pl = el.jsonObject
                val remoteId = pl["id"]?.jsonPrimitive?.contentOrNull ?: return@forEach
                val deleted = pl["is_deleted"]?.jsonPrimitive?.booleanOrNull == true
                val existingLocalId = db.query(
                    "playlists", arrayOf("id"), "remote_id = ?", arrayOf(remoteId), null, null, null
                ).use { c -> if (c.moveToFirst()) c.getLong(0) else null }

                if (deleted) {
                    if (existingLocalId != null) {
                        db.delete("playlists", "id = ?", arrayOf(existingLocalId.toString()))
                        db.delete("playlist_songs", "playlist_id = ?", arrayOf(existingLocalId.toString()))
                    }
                } else {
                    val values = ContentValues().apply {
                        put("name", pl["name"]?.jsonPrimitive?.contentOrNull ?: "Playlist")
                        put("logo_path", pl["cover_url"]?.jsonPrimitive?.contentOrNull)
                        put("remote_id", remoteId)
                    }
                    if (existingLocalId != null) {
                        db.update("playlists", values, "id = ?", arrayOf(existingLocalId.toString()))
                    } else {
                        db.insert("playlists", null, values)
                    }
                }
            }

            // Playlist songs
            (obj["playlist_songs"] as? JsonArray)?.forEach { el ->
                val ps = el.jsonObject
                val remotePlId = ps["playlist_id"]?.jsonPrimitive?.contentOrNull ?: return@forEach
                val songId = ps["song_id"]?.jsonPrimitive?.contentOrNull ?: return@forEach
                val localPlId = db.query(
                    "playlists", arrayOf("id"), "remote_id = ?", arrayOf(remotePlId), null, null, null
                ).use { c -> if (c.moveToFirst()) c.getLong(0) else null } ?: return@forEach
                val deleted = ps["is_deleted"]?.jsonPrimitive?.booleanOrNull == true
                if (deleted) {
                    db.delete("playlist_songs", "playlist_id = ? AND song_id = ?", arrayOf(localPlId.toString(), songId))
                } else {
                    val values = ContentValues().apply {
                        put("playlist_id", localPlId)
                        put("song_id", songId)
                        put("title", ps["title"]?.jsonPrimitive?.contentOrNull.orEmpty())
                        put("artist", ps["artist"]?.jsonPrimitive?.contentOrNull.orEmpty())
                        put("album", ps["album"]?.jsonPrimitive?.contentOrNull.orEmpty())
                        put("duration", ps["duration"]?.jsonPrimitive?.intOrNull ?: 0)
                        put("cover_url", ps["cover_url"]?.jsonPrimitive?.contentOrNull.orEmpty())
                    }
                    db.insertWithOnConflict("playlist_songs", null, values, SQLiteDatabase.CONFLICT_REPLACE)
                }
            }

            // Followed podcasts
            (obj["followed_podcasts"] as? JsonArray)?.forEach { el ->
                val fp = el.jsonObject
                val podId = fp["podcast_id"]?.jsonPrimitive?.contentOrNull ?: return@forEach
                val deleted = fp["is_deleted"]?.jsonPrimitive?.booleanOrNull == true
                if (deleted) {
                    db.delete("followed_podcasts", "podcast_id = ?", arrayOf(podId))
                } else {
                    val values = ContentValues().apply {
                        put("podcast_id", podId)
                        put("title", fp["title"]?.jsonPrimitive?.contentOrNull.orEmpty())
                        put("author", fp["author"]?.jsonPrimitive?.contentOrNull.orEmpty())
                        put("thumbnail", fp["thumbnail"]?.jsonPrimitive?.contentOrNull.orEmpty())
                        put("followed_at", System.currentTimeMillis())
                    }
                    db.insertWithOnConflict("followed_podcasts", null, values, SQLiteDatabase.CONFLICT_REPLACE)
                }
            }

            // Recently played (capped at 20)
            (obj["recently_played"] as? JsonArray)?.forEach { el ->
                val rp = el.jsonObject
                val songId = rp["song_id"]?.jsonPrimitive?.contentOrNull ?: return@forEach
                val values = ContentValues().apply {
                    put("id", songId)
                    put("title", rp["title"]?.jsonPrimitive?.contentOrNull.orEmpty())
                    put("artist", rp["artist"]?.jsonPrimitive?.contentOrNull.orEmpty())
                    put("album", rp["album"]?.jsonPrimitive?.contentOrNull.orEmpty())
                    put("duration", rp["duration"]?.jsonPrimitive?.intOrNull ?: 0)
                    put("cover_url", rp["cover_url"]?.jsonPrimitive?.contentOrNull.orEmpty())
                    put("played_at", rp["played_at"]?.jsonPrimitive?.longOrNull ?: System.currentTimeMillis())
                }
                db.insertWithOnConflict("recently_played", null, values, SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.execSQL("DELETE FROM recently_played WHERE id NOT IN (SELECT id FROM recently_played ORDER BY played_at DESC LIMIT 20)")
        }
    }

    private fun sanitizeRemoteUrl(url: String): String {
        val trimmed = url.trim()
        return if (SAFE_HTTP_URL_REGEX.matches(trimmed) && trimmed.length <= 600) trimmed else ""
    }

    private fun sha256Hex(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val TAG = "SupabaseCloudSync"
        private const val PREFS_NAME = "snitify_sync_prefs"
        private const val KEY_LAST_PULLED_AT = "last_pulled_at"
        private const val KEY_LAST_PULL_CHECK_MS = "last_pull_check_ms"
        private const val KEY_LAST_SYNCED_MS = "last_synced_ms"
        private const val KEY_PENDING_PULL_RETRY = "pending_pull_retry"
        private const val EPOCH_ISO = "1970-01-01T00:00:00Z"
        private const val FOREGROUND_PULL_THROTTLE_MS = 15 * 60 * 1000L
        private val SAFE_HTTP_URL_REGEX = Regex("^https?://\\S{1,592}$")
        private val SAFE_BASE64_AVATAR_REGEX = Regex("^data:image/(jpeg|webp);base64,[A-Za-z0-9+/=]+$")
    }
}
