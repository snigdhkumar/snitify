package com.snitrix.snitify.utils

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.snitrix.snitify.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.CacheControl
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import timber.log.Timber
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

data class UpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val apkSize: String,
    val downloadUrl: String,
    val forceUpdate: Boolean,
    val releaseNotes: List<String>
)

@Serializable
data class AppUpdateNotification(
    val versionCode: Int,
    val versionName: String,
    val apkSize: String,
    val releaseNotes: List<String> = emptyList(),
    val timestampMs: Long = System.currentTimeMillis()
)

sealed interface UpdateDownloadState {
    data object Idle : UpdateDownloadState

    data class Downloading(
        val versionCode: Int,
        val downloadedBytes: Long,
        val totalBytes: Long,
        val progress: Float
    ) : UpdateDownloadState

    data class ReadyToInstall(
        val apkFile: File,
        val versionCode: Int,
        val versionName: String
    ) : UpdateDownloadState

    data class Error(
        val versionCode: Int,
        val message: String
    ) : UpdateDownloadState
}

object UpdateManager {

    const val UPDATE_JSON_URL = "https://raw.githubusercontent.com/snigdhkumar/snitify/main/version.json"
    private const val FALLBACK_RELEASES_URL = "https://github.com/snigdhkumar/snitify/releases/latest"
    private const val PREFS_NAME = "snitify_update_prefs"
    private const val KEY_LAST_DISMISSED = "last_dismissed_timestamp"
    private const val KEY_DISMISSED_VERSION_CODE = "dismissed_version_code"
    private const val KEY_EXPECTED_APK_SIZE_PREFIX = "expected_apk_size_v"
    private const val KEY_UPDATE_NOTIFICATIONS = "update_notifications_json"
    private const val COOLDOWN_24H_MS = 24 * 60 * 60 * 1000L

    private val _updateNotifications = MutableStateFlow<List<AppUpdateNotification>>(emptyList())
    val updateNotifications: StateFlow<List<AppUpdateNotification>> = _updateNotifications.asStateFlow()

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .build()
    }

    private val downloadMutex = Mutex()
    @Volatile private var activeCall: Call? = null

    private val _downloadState = MutableStateFlow<UpdateDownloadState>(UpdateDownloadState.Idle)
    val downloadState: StateFlow<UpdateDownloadState> = _downloadState.asStateFlow()

    /**
     * Asynchronously fetch version.json from GitHub.
     */
    suspend fun checkForUpdates(): UpdateInfo? = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url(UPDATE_JSON_URL)
                .cacheControl(CacheControl.FORCE_NETWORK)
                .header("Cache-Control", "no-cache")
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val jsonStr = response.body?.string().orEmpty()
                    return@withContext parseUpdateJson(jsonStr, BuildConfig.VERSION_CODE)
                } else {
                    Timber.w("Update check HTTP ${response.code}")
                }
            }
        } catch (e: Exception) {
            Timber.e(e, "Update check failed")
        }
        return@withContext null
    }

    @Serializable
    private data class RemoteVersionJson(
        val versionCode: Int = 0,
        val versionName: String = "",
        val apkSize: String = "",
        val downloadUrl: String = "",
        val forceUpdate: Boolean = false,
        val releaseNotes: List<String> = emptyList()
    )

    private val jsonParser = Json { ignoreUnknownKeys = true; isLenient = true }

    internal fun parseUpdateJson(jsonStr: String, installedVersionCode: Int): UpdateInfo? {
        if (jsonStr.isBlank()) return null
        val root = jsonParser.decodeFromString<RemoteVersionJson>(jsonStr)

        if (root.versionCode <= installedVersionCode) return null

        return UpdateInfo(
            versionCode = root.versionCode,
            versionName = root.versionName.ifBlank { root.versionCode.toString() },
            apkSize = root.apkSize.ifBlank { "Update APK" },
            downloadUrl = root.downloadUrl.ifBlank { FALLBACK_RELEASES_URL },
            forceUpdate = root.forceUpdate,
            releaseNotes = root.releaseNotes.map { it.trim() }.filter { it.isNotEmpty() }
        )
    }

    /**
     * Determines whether to prompt the user:
     * - Always if forceUpdate is true
     * - Immediately if a newer versionCode is available than the one skipped
     * - Otherwise only after 24 hours have passed since the user tapped Later
     */
    fun shouldShowUpdateDialog(context: Context, updateInfo: UpdateInfo): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lastDismissed = prefs.getLong(KEY_LAST_DISMISSED, 0L)
        val dismissedVersionCode = prefs.getInt(KEY_DISMISSED_VERSION_CODE, 0)
        return shouldShowUpdateDialog(
            forceUpdate = updateInfo.forceUpdate,
            updateVersionCode = updateInfo.versionCode,
            dismissedVersionCode = dismissedVersionCode,
            lastDismissedMs = lastDismissed,
            nowMs = System.currentTimeMillis()
        )
    }

    internal fun shouldShowUpdateDialog(
        forceUpdate: Boolean,
        updateVersionCode: Int,
        dismissedVersionCode: Int,
        lastDismissedMs: Long,
        nowMs: Long
    ): Boolean {
        if (forceUpdate) return true
        if (updateVersionCode > dismissedVersionCode) return true
        return (nowMs - lastDismissedMs) >= COOLDOWN_24H_MS
    }

    /**
     * Save current timestamp and skipped versionCode when user taps 'Later'.
     */
    fun saveLaterDismissalTimestamp(context: Context, versionCode: Int = 0) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putLong(KEY_LAST_DISMISSED, System.currentTimeMillis())
            .putInt(KEY_DISMISSED_VERSION_CODE, versionCode)
            .apply()
    }

    fun loadUpdateNotifications(context: Context): List<AppUpdateNotification> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_UPDATE_NOTIFICATIONS, null)
        val list = if (raw.isNullOrBlank()) {
            emptyList()
        } else {
            runCatching { jsonParser.decodeFromString<List<AppUpdateNotification>>(raw) }
                .getOrDefault(emptyList())
                .sortedByDescending { it.versionCode }
        }
        _updateNotifications.value = list
        return list
    }

    fun recordUpdateNotification(context: Context, info: UpdateInfo) {
        val current = loadUpdateNotifications(context).toMutableList()
        if (current.any { it.versionCode == info.versionCode }) return
        current.add(
            0,
            AppUpdateNotification(
                versionCode = info.versionCode,
                versionName = info.versionName,
                apkSize = info.apkSize,
                releaseNotes = info.releaseNotes,
                timestampMs = System.currentTimeMillis()
            )
        )
        val trimmed = current.sortedByDescending { it.versionCode }.take(10)
        persistUpdateNotifications(context, trimmed)
    }

    fun dismissUpdateNotification(context: Context, versionCode: Int) {
        val updated = loadUpdateNotifications(context).filterNot { it.versionCode == versionCode }
        persistUpdateNotifications(context, updated)
    }

    private fun persistUpdateNotifications(context: Context, list: List<AppUpdateNotification>) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_UPDATE_NOTIFICATIONS, jsonParser.encodeToString(kotlinx.serialization.builtins.ListSerializer(AppUpdateNotification.serializer()), list))
            .apply()
        _updateNotifications.value = list
    }

    /** Eagerly removes any cached APKs and size preferences older than [latestVersionCode]. */
    fun pruneOlderUpdates(context: Context, latestVersionCode: Int) {
        runCatching {
            val updatesDir = getUpdatesDir(context)
            val keepName = "snitify_v$latestVersionCode.apk"
            updatesDir.listFiles()?.forEach { file ->
                if (file.name.startsWith("snitify_v") && file.name.endsWith(".apk") && file.name != keepName) {
                    file.delete()
                }
            }
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val editor = prefs.edit()
            prefs.all.keys.forEach { key ->
                if (key.startsWith(KEY_EXPECTED_APK_SIZE_PREFIX)) {
                    val code = key.removePrefix(KEY_EXPECTED_APK_SIZE_PREFIX).toIntOrNull()
                    if (code != null && code < latestVersionCode) {
                        editor.remove(key)
                    }
                }
            }
            editor.apply()
        }
    }

    fun getUpdatesDir(context: Context): File {
        return File(context.filesDir, "updates").apply { mkdirs() }
    }

    fun getDownloadedApkFile(context: Context, versionCode: Int): File {
        return File(getUpdatesDir(context), "snitify_v$versionCode.apk")
    }

    fun isApkAlreadyDownloaded(context: Context, versionCode: Int): Boolean {
        val apkFile = getDownloadedApkFile(context, versionCode)
        if (!apkFile.exists() || apkFile.length() <= 0L) return false
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val expectedSize = prefs.getLong("$KEY_EXPECTED_APK_SIZE_PREFIX$versionCode", -1L)
        return expectedSize <= 0L || apkFile.length() == expectedSize
    }

    fun syncReadyStateIfCached(context: Context, updateInfo: UpdateInfo): File? {
        if (isApkAlreadyDownloaded(context, updateInfo.versionCode)) {
            val file = getDownloadedApkFile(context, updateInfo.versionCode)
            _downloadState.value = UpdateDownloadState.ReadyToInstall(
                apkFile = file,
                versionCode = updateInfo.versionCode,
                versionName = updateInfo.versionName
            )
            return file
        }
        return null
    }

    /**
     * Downloads the APK from [updateInfo.downloadUrl] into app-private storage (`filesDir/updates/`).
     * If already downloaded for this [UpdateInfo.versionCode], reuses it immediately.
     */
    suspend fun downloadUpdate(context: Context, updateInfo: UpdateInfo): File? = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        downloadMutex.withLock {
            if (isApkAlreadyDownloaded(appContext, updateInfo.versionCode)) {
                val existing = getDownloadedApkFile(appContext, updateInfo.versionCode)
                _downloadState.value = UpdateDownloadState.ReadyToInstall(
                    apkFile = existing,
                    versionCode = updateInfo.versionCode,
                    versionName = updateInfo.versionName
                )
                return@withLock existing
            }

            val updatesDir = getUpdatesDir(appContext)
            val targetFile = getDownloadedApkFile(appContext, updateInfo.versionCode)
            val tempFile = File(updatesDir, "${targetFile.name}.tmp")
            if (tempFile.exists()) tempFile.delete()

            _downloadState.value = UpdateDownloadState.Downloading(
                versionCode = updateInfo.versionCode,
                downloadedBytes = 0L,
                totalBytes = -1L,
                progress = 0f
            )

            try {
                val request = Request.Builder()
                    .url(updateInfo.downloadUrl)
                    .header("User-Agent", "Snitify-Android")
                    .build()

                val call = httpClient.newCall(request)
                activeCall = call

                call.execute().use { response ->
                    if (!response.isSuccessful) {
                        val msg = "Download failed (HTTP ${response.code})"
                        _downloadState.value = UpdateDownloadState.Error(updateInfo.versionCode, msg)
                        return@withLock null
                    }

                    val body = response.body ?: run {
                        _downloadState.value = UpdateDownloadState.Error(updateInfo.versionCode, "Empty download response")
                        return@withLock null
                    }

                    val contentType = response.header("Content-Type").orEmpty()
                    if (contentType.contains("text/html", ignoreCase = true)) {
                        _downloadState.value = UpdateDownloadState.Error(
                            updateInfo.versionCode,
                            "Download URL returned a web page instead of an APK"
                        )
                        return@withLock null
                    }

                    val totalBytes = body.contentLength()
                    var downloadedBytes = 0L
                    var lastEmitTime = 0L

                    body.byteStream().use { input ->
                        FileOutputStream(tempFile).use { output ->
                            val buffer = ByteArray(16 * 1024)
                            while (true) {
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                downloadedBytes += read

                                val now = System.currentTimeMillis()
                                if (now - lastEmitTime >= 120L || (totalBytes > 0 && downloadedBytes >= totalBytes)) {
                                    lastEmitTime = now
                                    val progress = if (totalBytes > 0) {
                                        (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                                    } else {
                                        0f
                                    }
                                    _downloadState.value = UpdateDownloadState.Downloading(
                                        versionCode = updateInfo.versionCode,
                                        downloadedBytes = downloadedBytes,
                                        totalBytes = totalBytes,
                                        progress = progress
                                    )
                                }
                            }
                            output.fd.sync()
                        }
                    }

                    if (downloadedBytes <= 0L || (totalBytes > 0L && downloadedBytes != totalBytes)) {
                        tempFile.delete()
                        _downloadState.value = UpdateDownloadState.Error(
                            updateInfo.versionCode,
                            "Incomplete download"
                        )
                        return@withLock null
                    }

                    if (targetFile.exists()) targetFile.delete()
                    if (!tempFile.renameTo(targetFile)) {
                        tempFile.copyTo(targetFile, overwrite = true)
                        tempFile.delete()
                    }

                    // Remove older cached APKs
                    updatesDir.listFiles()?.forEach { file ->
                        if (file.name.endsWith(".apk") && file.name != targetFile.name) {
                            file.delete()
                        }
                    }

                    val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    prefs.edit()
                        .putLong("$KEY_EXPECTED_APK_SIZE_PREFIX${updateInfo.versionCode}", downloadedBytes)
                        .apply()

                    _downloadState.value = UpdateDownloadState.ReadyToInstall(
                        apkFile = targetFile,
                        versionCode = updateInfo.versionCode,
                        versionName = updateInfo.versionName
                    )
                    Timber.d("Downloaded update v${updateInfo.versionName} (${downloadedBytes} bytes) to ${targetFile.absolutePath}")
                    return@withLock targetFile
                }
            } catch (e: CancellationException) {
                tempFile.delete()
                _downloadState.value = UpdateDownloadState.Idle
                throw e
            } catch (e: Exception) {
                tempFile.delete()
                Timber.e(e, "Failed to download update APK")
                val message = if (activeCall?.isCanceled() == true) {
                    _downloadState.value = UpdateDownloadState.Idle
                    return@withLock null
                } else {
                    e.localizedMessage ?: "Download failed"
                }
                _downloadState.value = UpdateDownloadState.Error(updateInfo.versionCode, message)
                return@withLock null
            } finally {
                activeCall = null
            }
        }
    }

    fun cancelDownload() {
        try {
            activeCall?.cancel()
        } catch (_: Exception) {
        }
        if (_downloadState.value is UpdateDownloadState.Downloading) {
            _downloadState.value = UpdateDownloadState.Idle
        }
    }

    fun hasInstallPermission(context: Context): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            context.packageManager.canRequestPackageInstalls()
    }

    fun createInstallPermissionIntent(context: Context): Intent {
        return Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        )
    }

    fun installApk(context: Context, apkFile: File): Boolean {
        if (!apkFile.exists()) return false
        return try {
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.provider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            Timber.e(e, "Failed to launch APK installer")
            false
        }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 MB"
        val mb = bytes / (1024.0 * 1024.0)
        return String.format("%.2f MB", mb)
    }
}
