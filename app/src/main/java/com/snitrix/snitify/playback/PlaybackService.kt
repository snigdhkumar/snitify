package com.snitrix.snitify.playback

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import androidx.core.app.NotificationCompat
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaNotification
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.google.common.collect.ImmutableList
import com.snitrix.snitify.MainActivity
import com.snitrix.snitify.R
import timber.log.Timber

@UnstableApi
class PlaybackService : MediaSessionService() {
    private var controllerFuture: com.google.common.util.concurrent.ListenableFuture<androidx.media3.session.MediaController>? = null
    @Volatile private var latestMediaNotification: Notification? = null
    @Volatile private var hasStartedForegroundInLifecycle: Boolean = false

    override fun onCreate() {
        super.onCreate()

        // Ensure PlaybackManager and its ExoPlayer/MediaSession exist even if the service is recreated
        PlaybackManager.init(applicationContext)

        setListener(
            object : MediaSessionService.Listener {
                override fun onForegroundServiceStartNotAllowedException() {
                    Timber.tag(TAG).w("Foreground service start denied by OS while resuming in background")
                    ensureForegroundChannelExists()
                    val notification = latestMediaNotification ?: if (!hasStartedForegroundInLifecycle) {
                        createFallbackForegroundNotification()
                    } else {
                        null
                    }
                    if (notification != null) {
                        startForegroundSafely(notification)
                    }
                }
            }
        )

        // Metrolist Pattern: Instantly promote service to foreground on onCreate()
        // before any ExoPlayer setup or I/O to avoid 5-second OS ANR/kill on OEM ROMs (Realme, Oppo, Vivo, Xiaomi)
        ensureForegroundChannelExists()
        hasStartedForegroundInLifecycle = startForegroundSafely(createFallbackForegroundNotification())

        val defaultProvider = DefaultMediaNotificationProvider.Builder(this)
            .setNotificationId(NOTIFICATION_ID)
            .setChannelId(CHANNEL_ID)
            .build()

        // Track the latest MediaStyle notification so foreground promotion never clobbers Live Alerts
        setMediaNotificationProvider(
            object : MediaNotification.Provider {
                override fun createNotification(
                    mediaSession: MediaSession,
                    customLayout: ImmutableList<CommandButton>,
                    actionFactory: MediaNotification.ActionFactory,
                    onNotificationChangedCallback: MediaNotification.Provider.Callback
                ): MediaNotification {
                    val trackingCallback = MediaNotification.Provider.Callback { updated ->
                        latestMediaNotification = updated.notification
                        onNotificationChangedCallback.onNotificationChanged(updated)
                    }
                    return defaultProvider.createNotification(
                        mediaSession,
                        customLayout,
                        actionFactory,
                        trackingCallback
                    ).also { created ->
                        latestMediaNotification = created.notification
                    }
                }

                override fun handleCustomCommand(
                    session: MediaSession,
                    action: String,
                    extras: Bundle
                ): Boolean = defaultProvider.handleCustomCommand(session, action, extras)

                override fun getNotificationChannelInfo(): MediaNotification.Provider.NotificationChannelInfo =
                    defaultProvider.notificationChannelInfo
            }
        )

        // Self-connected MediaController (Metrolist Pattern) ensures active system notification
        try {
            val sessionToken = androidx.media3.session.SessionToken(
                this,
                android.content.ComponentName(this, PlaybackService::class.java)
            )
            controllerFuture = androidx.media3.session.MediaController.Builder(this, sessionToken).buildAsync()
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "Failed to initialize internal MediaController")
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureForegroundChannelExists()
        when (intent?.action) {
            ACTION_STOP_SERVICE -> {
                stopForeground(STOP_FOREGROUND_REMOVE)
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
                nm.cancel(NOTIFICATION_ID)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_DETACH_FOREGROUND -> {
                stopForeground(STOP_FOREGROUND_DETACH)
                return START_NOT_STICKY
            }
        }
        if (intent?.action == ACTION_PROMOTE_FOREGROUND || PlaybackManager.isPlayRequested) {
            val mediaNotif = latestMediaNotification
            if (mediaNotif != null) {
                startForegroundSafely(mediaNotif)
            } else if (!hasStartedForegroundInLifecycle) {
                hasStartedForegroundInLifecycle = startForegroundSafely(createFallbackForegroundNotification())
            }
        }
        return super.onStartCommand(intent, flags, startId)
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (!PlaybackManager.isPlaying()) {
            PlaybackManager.stopPlaybackAndService()
            stopSelf()
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        PlaybackManager.init(applicationContext)
        return PlaybackManager.mediaSession
    }

    override fun onDestroy() {
        latestMediaNotification = null
        hasStartedForegroundInLifecycle = false
        controllerFuture?.let {
            androidx.media3.session.MediaController.releaseFuture(it)
        }
        super.onDestroy()
    }

    private fun ensureForegroundChannelExists() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Metrolist Playback",
                NotificationManager.IMPORTANCE_LOW
            )
            nm.createNotificationChannel(channel)
        }
    }

    private fun createFallbackForegroundNotification(): Notification {
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Playing Music")
            .setContentText("Snitify playback active")
            .setSmallIcon(R.drawable.ic_download)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun startForegroundSafely(notification: Notification): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            true
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "Failed to start foreground playback service")
            false
        }
    }

    companion object {
        private const val TAG = "PlaybackService"
        const val CHANNEL_ID = "metrolist_playback_channel"
        const val NOTIFICATION_ID = 1001
        const val ACTION_PROMOTE_FOREGROUND = "com.snitrix.snitify.PROMOTE_FOREGROUND"
        const val ACTION_STOP_SERVICE = "com.snitrix.snitify.STOP_PLAYBACK_SERVICE"
        const val ACTION_DETACH_FOREGROUND = "com.snitrix.snitify.DETACH_FOREGROUND"
    }
}
