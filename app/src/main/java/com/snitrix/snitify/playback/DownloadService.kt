package com.snitrix.snitify.playback

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import android.app.PendingIntent
import com.snitrix.snitify.MainActivity
import com.snitrix.snitify.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class DownloadService : Service() {

    private val serviceJob = Job()
    private val serviceScope = CoroutineScope(Dispatchers.Main + serviceJob)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    private var wakeLock: android.os.PowerManager.WakeLock? = null

    private var isObserving = false

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        when (intent.action) {
            ACTION_CANCEL_DOWNLOAD -> {
                val songId = intent.getStringExtra(EXTRA_SONG_ID)
                if (songId != null) {
                    DownloadManager.cancelDownload(this, songId)
                }
                val remaining = DownloadManager.downloadStatus.value.values.count {
                    it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.PENDING
                }
                if (remaining == 0) {
                    runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
                    runCatching {
                        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
                        nm.cancel(NOTIFICATION_ID)
                    }
                    stopSelf()
                    return START_NOT_STICKY
                }
            }
            ACTION_CANCEL_ALL_DOWNLOADS -> {
                DownloadManager.cancelAllDownloads(this)
                runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
                runCatching {
                    val nm = getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
                    nm.cancel(NOTIFICATION_ID)
                }
                stopSelf()
                return START_NOT_STICKY
            }
        }

        try {
            val pm = getSystemService(Context.POWER_SERVICE) as android.os.PowerManager
            if (wakeLock == null) {
                wakeLock = pm.newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK, "Snitify:DownloadServiceLock")
            }
            if (wakeLock?.isHeld == false) {
                wakeLock?.acquire(60 * 60 * 1000L) // 1 hour max
            }
        } catch (e: Exception) {
            timber.log.Timber.e(e, "Failed to acquire DownloadService WakeLock")
        }

        val openDownloadsIntent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra("navigate_to_downloads", true)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openDownloadsIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Downloading Music")
            .setContentText("Downloading tracks in background...")
            .setSmallIcon(R.drawable.ic_download)
            .setContentIntent(contentPendingIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (e: Exception) {
            timber.log.Timber.e(e, "Failed to start foreground download service")
            stopSelf(startId)
            return START_NOT_STICKY
        }

        if (isObserving) return START_NOT_STICKY
        isObserving = true
        serviceScope.launch {
            DownloadManager.downloadStatus.collectLatest { statusMap ->
                val activeDownloads = statusMap.values.filter {
                    it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.PENDING
                }
                if (activeDownloads.isEmpty()) {
                    try {
                        if (wakeLock?.isHeld == true) {
                            wakeLock?.release()
                        }
                    } catch (e: Exception) {}
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                } else {
                    val current = activeDownloads.firstOrNull { it.status == DownloadStatus.DOWNLOADING }
                        ?: activeDownloads.first()
                    val text = if (activeDownloads.size > 1) {
                        "Downloading '${current.song?.title}' (${current.percent}%) • +${activeDownloads.size - 1} queued"
                    } else {
                        "Downloading '${current.song?.title}' (${current.percent}%)"
                    }

                    val notifBuilder = NotificationCompat.Builder(this@DownloadService, CHANNEL_ID)
                        .setContentTitle("Downloading Music")
                        .setContentText(text)
                        .setSmallIcon(R.drawable.ic_download)
                        .setContentIntent(contentPendingIntent)
                        .setProgress(100, current.percent, current.percent == 0)
                        .setOngoing(true)
                        .setOnlyAlertOnce(true)
                        .setPriority(NotificationCompat.PRIORITY_LOW)

                    current.song?.id?.let { songId ->
                        val cancelIntent = Intent(this@DownloadService, DownloadService::class.java).apply {
                            action = ACTION_CANCEL_DOWNLOAD
                            putExtra(EXTRA_SONG_ID, songId)
                        }
                        val cancelPendingIntent = PendingIntent.getService(
                            this@DownloadService,
                            songId.hashCode(),
                            cancelIntent,
                            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                        )
                        notifBuilder.addAction(
                            NotificationCompat.Action.Builder(
                                R.drawable.ic_close,
                                "Cancel",
                                cancelPendingIntent
                            ).build()
                        )
                    }
                    if (activeDownloads.size > 1) {
                        val cancelAllIntent = Intent(this@DownloadService, DownloadService::class.java).apply {
                            action = ACTION_CANCEL_ALL_DOWNLOADS
                        }
                        val cancelAllPendingIntent = PendingIntent.getService(
                            this@DownloadService,
                            "cancel_all_downloads".hashCode(),
                            cancelAllIntent,
                            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                        )
                        notifBuilder.addAction(
                            NotificationCompat.Action.Builder(
                                R.drawable.ic_close,
                                "Cancel All",
                                cancelAllPendingIntent
                            ).build()
                        )
                    }

                    val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                    notificationManager.notify(NOTIFICATION_ID, notifBuilder.build())
                }
            }
        }

        return START_NOT_STICKY
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        timber.log.Timber.w("DownloadService onTimeout called (fgsType=$fgsType)")
        runCatching {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        }
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        stopSelf(startId)
    }

    override fun onDestroy() {
        try {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        } catch (e: Exception) {}
        serviceJob.cancel()
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Download Service Channel",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    companion object {
        const val CHANNEL_ID = "metrolist_download_channel"
        const val NOTIFICATION_ID = 2001
        const val ACTION_CANCEL_DOWNLOAD = "com.snitrix.snitify.ACTION_CANCEL_DOWNLOAD"
        const val ACTION_CANCEL_ALL_DOWNLOADS = "com.snitrix.snitify.ACTION_CANCEL_ALL_DOWNLOADS"
        const val EXTRA_SONG_ID = "extra_song_id"

        fun startService(context: Context) {
            val intent = Intent(context, DownloadService::class.java)
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (e: Exception) {
                timber.log.Timber.e(e, "Failed to start DownloadService")
            }
        }
    }
}
