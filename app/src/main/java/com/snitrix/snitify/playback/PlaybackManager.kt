package com.snitrix.snitify.playback

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.audiofx.LoudnessEnhancer
import android.net.ConnectivityManager
import android.net.Uri
import android.os.Build
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import com.metrolist.innertube.strategy.ContentHints
import com.snitrix.snitify.MainActivity
import com.snitrix.snitify.constants.AudioQuality
import com.snitrix.snitify.data.db.DatabaseManager
import com.snitrix.snitify.data.model.Song
import com.snitrix.snitify.utils.YTPlayerUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

object PlaybackManager {
    private const val TAG = "PlaybackManager"

    private var exoPlayer: ExoPlayer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var loudnessEnhancerSessionId: Int = C.AUDIO_SESSION_ID_UNSET
    var mediaSession: MediaSession? = null
        private set

    private val scope = CoroutineScope(Dispatchers.Main)
    private var progressJob: Job? = null
    private var playJob: Job? = null
    private var isResolvingUrl = false
    private var appContext: Context? = null

    @Volatile var isPlayRequested: Boolean = false
        private set
    @Volatile private var pendingSeekPositionMs: Long? = null
    private var lastRequestedSongId: String? = null
    private var lastLocalPath: String? = null
    private var lastTitle: String? = null
    private var lastArtist: String? = null
    private var lastArtUrl: String? = null
    private var lastStreamResolvedAtMs: Long = 0L
    private var hasRetriedCurrentStream: Boolean = false
    @Volatile private var currentSpeed: Float = 1.0f

    fun setPlaybackSpeed(speed: Float): Float {
        val clamped = speed.coerceIn(0.5f, 2.5f)
        currentSpeed = clamped
        exoPlayer?.setPlaybackParameters(PlaybackParameters(clamped))
        return clamped
    }

    fun getPlaybackSpeed(): Float = currentSpeed

    fun skipRelative(deltaMs: Long) {
        val player = exoPlayer ?: return
        val duration = player.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
        val target = (player.currentPosition + deltaMs).coerceIn(0L, duration)
        pendingSeekPositionMs = target
        player.seekTo(target)
        notifyStateChange()
    }

    fun getAudioSessionId(): Int {
        return exoPlayer?.audioSessionId ?: C.AUDIO_SESSION_ID_UNSET
    }

    fun applyAudioNormalization(enabled: Boolean) {
        try {
            val sessionId = exoPlayer?.audioSessionId ?: C.AUDIO_SESSION_ID_UNSET
            if (sessionId != C.AUDIO_SESSION_ID_UNSET && sessionId != 0) {
                if (enabled) {
                    if (loudnessEnhancer != null && loudnessEnhancerSessionId != sessionId) {
                        loudnessEnhancer?.release()
                        loudnessEnhancer = null
                        loudnessEnhancerSessionId = C.AUDIO_SESSION_ID_UNSET
                    }
                    if (loudnessEnhancer == null) {
                        loudnessEnhancer = LoudnessEnhancer(sessionId)
                        loudnessEnhancerSessionId = sessionId
                    }
                    loudnessEnhancer?.setTargetGain(800) // +8 dB leveling
                    loudnessEnhancer?.enabled = true
                } else {
                    loudnessEnhancer?.enabled = false
                    loudnessEnhancer?.release()
                    loudnessEnhancer = null
                    loudnessEnhancerSessionId = C.AUDIO_SESSION_ID_UNSET
                }
            }
        } catch (e: Throwable) {
            Timber.tag(TAG).e(e, "Error applying audio normalization")
        }
    }

    fun setGaplessPlayback(enabled: Boolean) {
        exoPlayer?.pauseAtEndOfMediaItems = !enabled
    }

    fun getPreferredAudioQuality(context: Context): AudioQuality {
        val prefs = context.getSharedPreferences("snitify_settings", Context.MODE_PRIVATE)
        val isDataSaver = prefs.getBoolean("data_saver_mode", false)
        if (isDataSaver) return AudioQuality.LOW

        val option = prefs.getString("audio_quality_option", "auto") ?: "auto"
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val isMetered = cm?.isActiveNetworkMetered == true

        return when (option.lowercase()) {
            "low" -> AudioQuality.LOW
            "high", "very_high" -> AudioQuality.HIGH
            "normal" -> if (isMetered) AudioQuality.LOW else AudioQuality.HIGH
            else -> if (isMetered) AudioQuality.LOW else AudioQuality.AUTO
        }
    }

    private var stateChangeListener: ((isPlaying: Boolean, progressMs: Long, durationMs: Long, isLoading: Boolean) -> Unit)? = null

    @Volatile var notifTitle: String = ""
    @Volatile var notifArtist: String = ""
    @Volatile var notifArtUrl: String = ""

    private var trackEndedListener: (() -> Unit)? = null
    private var nextCallback: (() -> Unit)? = null
    private var prevCallback: (() -> Unit)? = null

    fun setOnTrackEndedListener(listener: () -> Unit) {
        trackEndedListener = listener
    }

    fun setOnNextRequestedListener(listener: () -> Unit) {
        nextCallback = listener
    }

    fun setOnPrevRequestedListener(listener: () -> Unit) {
        prevCallback = listener
    }

    private val sessionCallback = object : MediaSession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
        ): MediaSession.ConnectionResult {
            val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                .build()
            val playerCommands = MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS.buildUpon()
                .add(Player.COMMAND_SEEK_TO_NEXT)
                .add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                .add(Player.COMMAND_SEEK_TO_PREVIOUS)
                .add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                .add(Player.COMMAND_PLAY_PAUSE)
                .add(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM)
                .build()
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(sessionCommands)
                .setAvailablePlayerCommands(playerCommands)
                .build()
        }

        override fun onPlayerCommandRequest(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            playerCommand: Int
        ): Int {
            when (playerCommand) {
                Player.COMMAND_SEEK_TO_NEXT, Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM -> {
                    scope.launch(Dispatchers.Main) {
                        nextCallback?.invoke()
                    }
                }
                Player.COMMAND_SEEK_TO_PREVIOUS, Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM -> {
                    scope.launch(Dispatchers.Main) {
                        prevCallback?.invoke()
                    }
                }
            }
            return super.onPlayerCommandRequest(session, controller, playerCommand)
        }
    }

    private var wakeLock: android.os.PowerManager.WakeLock? = null
    private var wifiLock: android.net.wifi.WifiManager.WifiLock? = null
    private val streamUrlCache = java.util.concurrent.ConcurrentHashMap<String, String>()
    @Volatile private var fadeGeneration: Int = 0

    private fun acquireWakeLock(context: Context) {
        try {
            val appCtx = context.applicationContext
            if (wakeLock == null) {
                val pm = appCtx.getSystemService(Context.POWER_SERVICE) as android.os.PowerManager
                wakeLock = pm.newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK, "Snitify:PlaybackStreamLock")
            }
            if (wakeLock?.isHeld == false) {
                wakeLock?.acquire(60_000L) // 60s timeout
            }
            if (wifiLock == null) {
                val wm = appCtx.getSystemService(Context.WIFI_SERVICE) as? android.net.wifi.WifiManager
                val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    android.net.wifi.WifiManager.WIFI_MODE_FULL_LOW_LATENCY
                } else {
                    @Suppress("DEPRECATION")
                    android.net.wifi.WifiManager.WIFI_MODE_FULL_HIGH_PERF
                }
                wifiLock = wm?.createWifiLock(mode, "Snitify:PlaybackWifiLock")?.apply {
                    setReferenceCounted(false)
                }
            }
            if (wifiLock?.isHeld == false) {
                wifiLock?.acquire()
            }
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "Failed to acquire wake/wifi lock")
        }
    }

    private fun releaseWakeLock() {
        try {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "Failed to release wake lock")
        }
        try {
            if (wifiLock?.isHeld == true) {
                wifiLock?.release()
            }
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "Failed to release wifi lock")
        }
    }

    fun prefetchNextStreamUrl(context: Context, videoId: String) {
        if (streamUrlCache.containsKey(videoId)) return
        val sandboxPath = DatabaseManager.getDownloadPath(videoId)
        if (sandboxPath != null && java.io.File(sandboxPath).exists()) return

        scope.launch(Dispatchers.IO) {
            try {
                val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
                val playbackData = YTPlayerUtils.playerResponseForPlayback(
                    videoId = videoId,
                    audioQuality = getPreferredAudioQuality(context),
                    connectivityManager = connectivityManager,
                    contentHints = ContentHints()
                ).getOrNull()
                playbackData?.streamUrl?.let { url ->
                    streamUrlCache[videoId] = url
                }
            } catch (e: Exception) {
                Timber.tag(TAG).e(e, "Prefetch failed for $videoId")
            }
        }
    }

    private var streamRetryCount: Int = 0
    private var consecutiveSkipFailures: Int = 0
    private const val MAX_STREAM_RETRIES = 2
    private const val MAX_CONSECUTIVE_SKIP_FAILURES = 3

    private fun isNetworkAvailable(context: Context): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Exception) {
            false
        }
    }

    private fun isNetworkOrTimeoutError(error: androidx.media3.common.PlaybackException): Boolean {
        if (error.errorCode == androidx.media3.common.PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
            error.errorCode == androidx.media3.common.PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ||
            error.errorCode == androidx.media3.common.PlaybackException.ERROR_CODE_TIMEOUT
        ) {
            return true
        }
        var cause: Throwable? = error.cause
        var depth = 0
        while (cause != null && depth < 6) {
            if (cause is java.net.SocketTimeoutException ||
                cause is java.net.UnknownHostException ||
                cause is java.net.ConnectException
            ) {
                return true
            }
            cause = cause.cause
            depth++
        }
        return false
    }

    private fun isHttp403Error(error: androidx.media3.common.PlaybackException): Boolean {
        if (error.errorCode == androidx.media3.common.PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS) {
            val httpCause = error.cause as? androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException
            if (httpCause == null || httpCause.responseCode == 403) return true
        }
        return error.message?.contains("403") == true
    }

    fun shouldKeepServiceAlive(): Boolean {
        return isPlayRequested || isResolvingUrl || isPlaying() || hasPlayableMedia()
    }

    private fun startPlaybackService(promoteForeground: Boolean = false) {
        val ctx = appContext ?: return
        val intent = Intent(ctx, PlaybackService::class.java).apply {
            if (promoteForeground) {
                action = PlaybackService.ACTION_PROMOTE_FOREGROUND
            }
        }
        try {
            androidx.core.content.ContextCompat.startForegroundService(ctx, intent)
        } catch (e: Exception) {
            // Android 12+ may deny FGS launch from background; try plain startService if allowed
            Timber.tag(TAG).e(e, "Failed to start PlaybackService in foreground")
            runCatching { ctx.startService(intent) }
        }
    }

    private fun stopPlaybackService(force: Boolean = false) {
        val ctx = appContext ?: return
        if (!force && (isPlayRequested || isResolvingUrl)) {
            Timber.tag(TAG).d("Skipping stopPlaybackService: playback still requested/resolving")
            return
        }
        val intent = Intent(ctx, PlaybackService::class.java).apply {
            action = PlaybackService.ACTION_STOP_SERVICE
            putExtra(PlaybackService.EXTRA_FORCE_STOP, force)
        }
        try {
            ctx.startService(intent)
        } catch (_: Exception) {
            runCatching { ctx.stopService(Intent(ctx, PlaybackService::class.java)) }
        }
        runCatching {
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as? android.app.NotificationManager
            nm?.cancel(PlaybackService.NOTIFICATION_ID)
        }
    }

    private fun detachPlaybackForeground() {
        if (isPlayRequested || isResolvingUrl) {
            Timber.tag(TAG).d("Skipping detachPlaybackForeground: playback still requested/resolving")
            return
        }
        val ctx = appContext ?: return
        val intent = Intent(ctx, PlaybackService::class.java).apply {
            action = PlaybackService.ACTION_DETACH_FOREGROUND
        }
        try {
            ctx.startService(intent)
        } catch (_: Exception) {}
    }

    fun init(context: Context) {
        if (appContext == null) {
            appContext = context.applicationContext
        }
        if (exoPlayer == null) {
            val audioAttributes = AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build()

            val cacheFactory = CacheManager.getCacheDataSourceFactory(context.applicationContext)
            val mediaSourceFactory = androidx.media3.exoplayer.source.DefaultMediaSourceFactory(cacheFactory)

            val player = ExoPlayer.Builder(context.applicationContext)
                .setMediaSourceFactory(mediaSourceFactory)
                .setHandleAudioBecomingNoisy(true)
                .setWakeMode(C.WAKE_MODE_NETWORK)
                .setAudioAttributes(audioAttributes, true)
                .build().apply {
                repeatMode = Player.REPEAT_MODE_OFF
                playWhenReady = true
                addListener(object : Player.Listener {
                    override fun onAudioSessionIdChanged(audioSessionId: Int) {
                        val prefs = appContext?.getSharedPreferences("snitify_settings", Context.MODE_PRIVATE)
                        val normEnabled = prefs?.getBoolean("audio_normalization", false) ?: false
                        applyAudioNormalization(normEnabled)
                    }

                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        if (isPlaying) {
                            isPlayRequested = true
                            streamRetryCount = 0
                            consecutiveSkipFailures = 0
                            startProgressPolling()
                            startPlaybackService(promoteForeground = false)
                        } else {
                            stopProgressPolling()
                            // Never strip/stop foreground service during track transitions,
                            // URL resolution, or buffering — OEM ROMs will kill the app immediately.
                            if (!isPlayRequested && !isResolvingUrl) {
                                if (playbackState == Player.STATE_IDLE) {
                                    stopPlaybackService()
                                } else {
                                    detachPlaybackForeground()
                                }
                            }
                        }
                        notifyStateChange()
                    }

                    override fun onPlaybackSuppressionReasonChanged(playbackSuppressionReason: Int) {
                        if (playbackSuppressionReason != Player.PLAYBACK_SUPPRESSION_REASON_NONE) {
                            Timber.tag(TAG).w("Playback suppressed: reason=$playbackSuppressionReason")
                        }
                        notifyStateChange()
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        notifyStateChange()
                        if (playbackState == Player.STATE_ENDED) {
                            stateChangeListener?.invoke(false, duration, duration, false)
                            scope.launch(Dispatchers.Main) {
                                trackEndedListener?.invoke()
                            }
                        }
                    }

                    override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                        Timber.tag(TAG).e(error, "ExoPlayer error (code=${error.errorCode}): ${error.message}")
                        val retryId = lastRequestedSongId
                        val ctx = appContext
                        val online = ctx != null && isNetworkAvailable(ctx)
                        val networkOrTimeout = !online || isNetworkOrTimeoutError(error)

                        // Mark WEB_REMIX failed on HTTP 403 so the retry switches to fallback clients
                        if (retryId != null && isHttp403Error(error)) {
                            Timber.tag(TAG).w("HTTP 403 on $retryId — marking WEB_REMIX failed for fallback")
                            YTPlayerUtils.markWebRemixFailed(retryId)
                        }

                        // Offline: pause immediately without skipping through the queue
                        if (!online && ctx != null && lastLocalPath == null) {
                            isPlayRequested = false
                            streamRetryCount = 0
                            consecutiveSkipFailures = 0
                            notifyStateChange()
                            runCatching {
                                android.widget.Toast.makeText(
                                    ctx.applicationContext,
                                    "No internet connection. Tap play to retry.",
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                            }
                            return
                        }

                        if (streamRetryCount < MAX_STREAM_RETRIES && retryId != null && ctx != null && lastLocalPath == null && isPlayRequested) {
                            val attempt = ++streamRetryCount
                            val backoffMs = if (networkOrTimeout) {
                                if (attempt == 1) 1_500L else 3_500L
                            } else {
                                if (attempt == 1) 1_000L else 2_500L
                            }
                            val savedPosition = currentPosition.coerceAtLeast(0L)
                            streamUrlCache.remove(retryId)
                            Timber.tag(TAG).i("Attempting stream recovery ($attempt/$MAX_STREAM_RETRIES) for $retryId at ${savedPosition}ms in ${backoffMs}ms")
                            playJob?.cancel()
                            playJob = scope.launch(Dispatchers.Main) {
                                delay(backoffMs)
                                if (isPlayRequested && lastRequestedSongId == retryId) {
                                    pendingSeekPositionMs = savedPosition
                                    play(ctx, retryId, lastLocalPath, lastTitle, lastArtist, lastArtUrl)
                                }
                            }
                            return
                        }

                        streamRetryCount = 0

                        // Slow / timeout connection: stay on the current track instead of skipping
                        if (networkOrTimeout) {
                            isPlayRequested = false
                            notifyStateChange()
                            if (ctx != null) {
                                runCatching {
                                    android.widget.Toast.makeText(
                                        ctx.applicationContext,
                                        "Connection is slow. Tap play to retry.",
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                            return
                        }

                        // Unplayable track circuit breaker: cap auto-skip at 3 consecutive failures
                        if (isPlayRequested && consecutiveSkipFailures < MAX_CONSECUTIVE_SKIP_FAILURES) {
                            consecutiveSkipFailures++
                            scope.launch(Dispatchers.Main) {
                                if (isPlayRequested) {
                                    trackEndedListener?.invoke()
                                }
                            }
                        } else {
                            isPlayRequested = false
                            consecutiveSkipFailures = 0
                            notifyStateChange()
                            if (ctx != null) {
                                runCatching {
                                    android.widget.Toast.makeText(
                                        ctx.applicationContext,
                                        "Playback paused after repeated failures.",
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        }
                    }
                })
            }
            exoPlayer = player
            val prefs = context.getSharedPreferences("snitify_settings", Context.MODE_PRIVATE)
            setGaplessPlayback(true)
            val normEnabled = prefs.getBoolean("audio_normalization", false)
            applyAudioNormalization(normEnabled)

            val intent = Intent(context.applicationContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context.applicationContext, 0, intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )

            val forwardingPlayer = object : androidx.media3.common.ForwardingPlayer(player) {
                override fun play() {
                    this@PlaybackManager.resume()
                }

                override fun pause() {
                    this@PlaybackManager.pause()
                }

                override fun isCommandAvailable(command: Int): Boolean {
                    if (command == Player.COMMAND_SEEK_TO_NEXT || command == Player.COMMAND_SEEK_TO_PREVIOUS) {
                        return true
                    }
                    return super.isCommandAvailable(command)
                }

                override fun getAvailableCommands(): Player.Commands {
                    return super.getAvailableCommands().buildUpon()
                        .add(Player.COMMAND_SEEK_TO_NEXT)
                        .add(Player.COMMAND_SEEK_TO_PREVIOUS)
                        .build()
                }
            }

            mediaSession = MediaSession.Builder(context.applicationContext, forwardingPlayer)
                .setSessionActivity(pendingIntent)
                .setCallback(sessionCallback)
                .build()
        }
    }

    fun updateNotificationMetadata(title: String, artist: String, artUrl: String) {
        notifTitle = title
        notifArtist = artist
        notifArtUrl = artUrl
    }

    fun setOnStateChangeListener(listener: (isPlaying: Boolean, progressMs: Long, durationMs: Long, isLoading: Boolean) -> Unit) {
        stateChangeListener = listener
    }



    private fun createMediaItem(videoId: String, localPath: String?, title: String?, artist: String?, artUrl: String?, streamUri: Uri? = null): MediaItem {
        val t = title ?: notifTitle.ifEmpty { "Metrolist" }
        val a = artist ?: notifArtist.ifEmpty { "" }
        val u = artUrl ?: notifArtUrl

        val defaultUri = Uri.parse("android.resource://" + (appContext?.packageName ?: "com.snitrix.snitify") + "/" + com.snitrix.snitify.R.drawable.encore_icon_track_24)

        val metadataBuilder = MediaMetadata.Builder()
            .setTitle(t)
            .setArtist(a)

        val isLocalTrack = (localPath != null && (localPath.startsWith("/") || localPath.startsWith("content://") || localPath.startsWith("file://"))) ||
                           videoId.startsWith("content://") || videoId.startsWith("file://") || videoId.startsWith("local_") || videoId.startsWith("/")

        if (!isLocalTrack && (u.startsWith("http://") || u.startsWith("https://"))) {
            metadataBuilder.setArtworkUri(Uri.parse(u))
        } else {
            metadataBuilder.setArtworkUri(defaultUri)
        }

        val uri = when {
            streamUri != null -> streamUri
            localPath != null && (localPath.startsWith("/") || localPath.startsWith("content://") || java.io.File(localPath).exists()) -> {
                if (localPath.startsWith("content://")) Uri.parse(localPath) else Uri.fromFile(java.io.File(localPath))
            }
            else -> {
                val sandboxPath = DatabaseManager.getDownloadPath(videoId)
                if (sandboxPath != null && java.io.File(sandboxPath).exists()) {
                    Uri.fromFile(java.io.File(sandboxPath))
                } else {
                    Uri.EMPTY
                }
            }
        }

        return MediaItem.Builder()
            .setMediaId(videoId)
            .setUri(uri)
            .setMediaMetadata(metadataBuilder.build())
            .build()
    }

    fun updateQueue(context: Context, queue: List<Song>, currentIndex: Int) {
        init(context)
    }

    private fun playMediaItem(item: MediaItem) {
        val player = exoPlayer ?: return
        player.setMediaItem(item)
        player.prepare()
        val pendingSeek = pendingSeekPositionMs
        if (pendingSeek != null && pendingSeek > 0) {
            player.seekTo(pendingSeek)
            pendingSeekPositionMs = null
        }
        if (isPlayRequested) {
            player.play()
        } else {
            player.pause()
        }
    }

    fun play(context: Context, videoId: String, localPath: String? = null, title: String? = null, artist: String? = null, artUrl: String? = null) {
        init(context)
        DatabaseManager.init(context)
        fadeGeneration++
        isPlayRequested = true
        isResolvingUrl = false
        if (videoId != lastRequestedSongId) {
            pendingSeekPositionMs = null
            lastRequestedSongId = videoId
            hasRetriedCurrentStream = false
            streamRetryCount = 0
        }
        lastLocalPath = localPath
        lastTitle = title
        lastArtist = artist
        lastArtUrl = artUrl

        if (title != null) notifTitle = title
        if (artist != null) notifArtist = artist
        if (artUrl != null) notifArtUrl = artUrl

        startPlaybackService(promoteForeground = true)

        // Ensure full volume in case fadeAndStop or ducking ran previously
        exoPlayer?.volume = 1.0f

        // Check if explicit local path is provided (for device media)
        if (localPath != null && (localPath.startsWith("/") || localPath.startsWith("content://") || java.io.File(localPath).exists())) {
            isResolvingUrl = false
            notifyStateChange()
            playJob?.cancel()
            val uri = if (localPath.startsWith("content://")) Uri.parse(localPath) else Uri.fromFile(java.io.File(localPath))
            val item = createMediaItem(videoId, localPath, title, artist, artUrl, uri)
            playMediaItem(item)
            return
        }

        // Check if track is downloaded locally in sandbox
        val sandboxPath = DatabaseManager.getDownloadPath(videoId)
        if (sandboxPath != null && java.io.File(sandboxPath).exists()) {
            isResolvingUrl = false
            notifyStateChange()
            playJob?.cancel()
            val uri = Uri.fromFile(java.io.File(sandboxPath))
            val item = createMediaItem(videoId, localPath, title, artist, artUrl, uri)
            playMediaItem(item)
            return
        }

        // Check pre-fetched stream URL cache
        val cachedStreamUrl = streamUrlCache.remove(videoId)
        if (cachedStreamUrl != null) {
            isResolvingUrl = false
            lastStreamResolvedAtMs = System.currentTimeMillis()
            notifyStateChange()
            playJob?.cancel()
            val item = createMediaItem(videoId, localPath, title, artist, artUrl, Uri.parse(cachedStreamUrl))
            playMediaItem(item)
            return
        }

        // Pause current audio without calling stop() -> STATE_IDLE so foreground protection never drops
        exoPlayer?.pause()
        isResolvingUrl = true
        notifyStateChange()

        // Abort previous loading coroutine
        playJob?.cancel()

        playJob = scope.launch {
            acquireWakeLock(context)
            val streamUrl = try {
                withContext(Dispatchers.IO) {
                    var resolvedId = videoId
                    var resolvedArtUrl = artUrl

                    // If videoId is an imported non-YouTube ID (e.g. spotify:track:xxx or import_xxx), resolve via YouTube search
                    if (resolvedId.contains("spotify") || resolvedId.contains("import") || resolvedId.contains(":") || resolvedId.length != 11) {
                        val searchQuery = "${title ?: ""} ${artist ?: ""}".trim()
                        if (searchQuery.isNotBlank()) {
                            try {
                                val searchRes = com.metrolist.innertube.YouTube.search(searchQuery, com.metrolist.innertube.YouTube.SearchFilter.FILTER_SONG).getOrNull()
                                val matchedSong = searchRes?.items?.filterIsInstance<com.metrolist.innertube.models.SongItem>()?.firstOrNull()
                                if (matchedSong != null) {
                                    val realId = matchedSong.id
                                    val realCover = matchedSong.thumbnail ?: ""
                                    DatabaseManager.updateImportedSongIdAndCover(videoId, realId, realCover)
                                    resolvedId = realId
                                    if (resolvedArtUrl.isNullOrEmpty() && realCover.isNotEmpty()) {
                                        resolvedArtUrl = realCover
                                        notifArtUrl = realCover
                                    }
                                }
                            } catch (e: Exception) {
                                Timber.tag(TAG).e(e, "Error matching imported song on YouTube")
                            }
                        }
                    }

                    val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                    var resolvedUrl: String? = null
                    val maxAttempts = 3 // initial attempt + 2 transient retries for Wi-Fi <-> 4G handoffs
                    for (attempt in 1..maxAttempts) {
                        try {
                            if (connectivityManager == null) {
                                throw IllegalStateException("ConnectivityManager unavailable")
                            }
                            val playbackData = YTPlayerUtils.playerResponseForPlayback(
                                videoId = resolvedId,
                                audioQuality = getPreferredAudioQuality(context),
                                connectivityManager = connectivityManager,
                                contentHints = ContentHints()
                            ).getOrThrow()
                            resolvedUrl = playbackData.streamUrl
                            break
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Timber.tag(TAG).w(e, "Stream URL resolution attempt $attempt/$maxAttempts failed for $resolvedId")
                            if (attempt < maxAttempts) {
                                delay(if (attempt == 1) 1_200L else 2_500L)
                            }
                        }
                    }
                    resolvedUrl
                }
            } finally {
                releaseWakeLock()
            }

            isResolvingUrl = false
            if (!isPlayRequested || lastRequestedSongId != videoId) {
                notifyStateChange()
                return@launch
            }
            if (streamUrl != null) {
                lastStreamResolvedAtMs = System.currentTimeMillis()
                streamRetryCount = 0
                val item = createMediaItem(videoId, localPath, title, artist, notifArtUrl, Uri.parse(streamUrl))
                playMediaItem(item)
            } else {
                val online = isNetworkAvailable(context)
                if (!online) {
                    isPlayRequested = false
                    consecutiveSkipFailures = 0
                    notifyStateChange()
                    runCatching {
                        android.widget.Toast.makeText(
                            context.applicationContext,
                            "No internet connection. Tap play to retry.",
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                    }
                    return@launch
                }
                if (consecutiveSkipFailures < MAX_CONSECUTIVE_SKIP_FAILURES) {
                    consecutiveSkipFailures++
                    notifyStateChange()
                    runCatching {
                        android.widget.Toast.makeText(
                            context.applicationContext,
                            "Couldn't load track — skipping...",
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                    }
                    trackEndedListener?.invoke()
                } else {
                    isPlayRequested = false
                    consecutiveSkipFailures = 0
                    notifyStateChange()
                    runCatching {
                        android.widget.Toast.makeText(
                            context.applicationContext,
                            "Playback paused after repeated failures.",
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        }
    }

    fun pause() {
        isPlayRequested = false
        if (isResolvingUrl) {
            playJob?.cancel()
            playJob = null
            isResolvingUrl = false
            releaseWakeLock()
        }
        exoPlayer?.pause()
        notifyStateChange()
    }

    fun resume() {
        val player = exoPlayer ?: return
        val ctx = appContext
        fadeGeneration++
        isPlayRequested = true
        if (player.volume < 1f) {
            player.volume = 1f
        }
        // Promote PlaybackService to foreground BEFORE calling player.play() so Android/ColorOS
        // does not silence audio output when resuming from lock screen or background.
        startPlaybackService(promoteForeground = true)

        val retryId = lastRequestedSongId
        val streamAgeMs = if (lastStreamResolvedAtMs > 0L) System.currentTimeMillis() - lastStreamResolvedAtMs else 0L
        val isRemoteStream = lastLocalPath == null && retryId != null &&
            DatabaseManager.getDownloadPath(retryId) == null
        val isUrlLikelyExpired = isRemoteStream && streamAgeMs > 4 * 60 * 60 * 1000L

        if ((player.playbackState == Player.STATE_IDLE || isUrlLikelyExpired) && ctx != null && retryId != null) {
            val savedPosition = player.currentPosition.coerceAtLeast(0L)
            pendingSeekPositionMs = savedPosition
            streamUrlCache.remove(retryId)
            hasRetriedCurrentStream = false
            streamRetryCount = 0
            play(ctx, retryId, lastLocalPath, lastTitle, lastArtist, lastArtUrl)
            return
        }

        if (player.playbackState == Player.STATE_ENDED) {
            player.seekTo(0)
        }
        player.play()
        notifyStateChange()
    }

    fun setPendingSeek(positionMs: Long) {
        pendingSeekPositionMs = positionMs.coerceAtLeast(0L)
    }

    fun hasCurrentMedia(): Boolean {
        val player = exoPlayer ?: return false
        return player.currentMediaItem != null && player.playbackState != Player.STATE_IDLE
    }

    fun hasPlayableMedia(): Boolean {
        return exoPlayer?.currentMediaItem != null
    }

    fun seekTo(positionMs: Long) {
        val validPos = positionMs.coerceAtLeast(0)
        if (isResolvingUrl || exoPlayer?.currentMediaItem == null) {
            pendingSeekPositionMs = validPos
            val duration = exoPlayer?.duration?.coerceAtLeast(0) ?: 0
            val isPlaying = isPlayRequested && (exoPlayer?.isPlaying == true)
            stateChangeListener?.invoke(isPlaying, validPos, duration, isResolvingUrl && isPlayRequested)
        } else {
            pendingSeekPositionMs = null
            exoPlayer?.seekTo(validPos)
        }
    }

    fun isPlaying(): Boolean {
        return (exoPlayer?.isPlaying == true) && isPlayRequested
    }

    fun getDuration(): Long {
        return exoPlayer?.duration?.coerceAtLeast(0) ?: 0
    }

    fun getCurrentPosition(): Long {
        return pendingSeekPositionMs ?: (exoPlayer?.currentPosition?.coerceAtLeast(0) ?: 0)
    }

    private fun startProgressPolling() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (true) {
                notifyStateChange()
                delay(500)
            }
        }
    }

    private fun stopProgressPolling() {
        progressJob?.cancel()
        progressJob = null
        notifyStateChange()
    }

    fun syncState() {
        if (exoPlayer?.isPlaying == true) {
            isPlayRequested = true
        }
        notifyStateChange()
    }

    private fun notifyStateChange() {
        val isPlaying = (exoPlayer?.isPlaying == true)
        val duration = exoPlayer?.duration?.coerceAtLeast(0) ?: 0
        val position = pendingSeekPositionMs ?: (exoPlayer?.currentPosition?.coerceAtLeast(0) ?: 0)
        val isLocalFile = exoPlayer?.currentMediaItem?.localConfiguration?.uri?.scheme == "file"
        val isBuffering = exoPlayer?.playbackState == Player.STATE_BUFFERING
        val isLoading = (isResolvingUrl || (isBuffering && !isLocalFile)) && isPlayRequested
        stateChangeListener?.invoke(isPlaying, position, duration, isLoading)
        broadcastPlaybackStatus(notifTitle, notifArtist, isPlaying)
    }

    private fun broadcastPlaybackStatus(songTitle: String?, artist: String?, isPlaying: Boolean) {
        val ctx = appContext ?: return
        val prefs = ctx.getSharedPreferences("snitify_settings", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("device_broadcast_status", false)) return

        try {
            val intent = Intent("com.android.music.metachanged").apply {
                putExtra("track", songTitle ?: "")
                putExtra("artist", artist ?: "")
                putExtra("playing", isPlaying)
                putExtra("package", ctx.packageName)
            }
            ctx.sendBroadcast(intent)
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "Error sending music broadcast")
        }
    }

    fun fadeAndStop(onComplete: () -> Unit) {
        val gen = ++fadeGeneration
        scope.launch {
            val player = exoPlayer ?: run {
                onComplete()
                return@launch
            }
            val startVolume = player.volume
            val steps = 10
            val delayPerStep = 35L
            for (i in steps downTo 0) {
                if (fadeGeneration != gen) {
                    player.volume = startVolume
                    return@launch
                }
                player.volume = startVolume * (i.toFloat() / steps)
                delay(delayPerStep)
            }
            if (fadeGeneration != gen) {
                player.volume = startVolume
                return@launch
            }
            stopPlaybackAndService()
            player.volume = startVolume
            onComplete()
        }
    }

    fun stopPlaybackAndService() {
        fadeGeneration++
        isPlayRequested = false
        pendingSeekPositionMs = null
        lastRequestedSongId = null
        streamRetryCount = 0
        playJob?.cancel()
        playJob = null
        isResolvingUrl = false
        releaseWakeLock()
        exoPlayer?.stop()
        exoPlayer?.clearMediaItems()
        stopPlaybackService(force = true)
        notifyStateChange()
    }

    fun release() {
        fadeGeneration++
        isPlayRequested = false
        isResolvingUrl = false
        progressJob?.cancel()
        playJob?.cancel()
        releaseWakeLock()
        stopPlaybackService(force = true)
        mediaSession?.release()
        mediaSession = null
        loudnessEnhancer?.release()
        loudnessEnhancer = null
        loudnessEnhancerSessionId = C.AUDIO_SESSION_ID_UNSET
        exoPlayer?.release()
        exoPlayer = null
    }
}
