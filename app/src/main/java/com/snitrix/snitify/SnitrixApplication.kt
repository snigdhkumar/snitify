package com.snitrix.snitify

import android.app.Application
import android.os.Build
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.imageLoader
import coil.memory.MemoryCache
import coil.request.CachePolicy
import com.snitrix.snitify.data.datastore.OnboardingDataStore
import com.snitrix.snitify.data.db.DatabaseManager
import com.snitrix.snitify.data.repository.ArtistPoolCacheManager
import com.snitrix.snitify.data.repository.HomeFeedCacheManager
import com.snitrix.snitify.playback.CacheManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import timber.log.Timber
import java.util.concurrent.TimeUnit

class SnitrixApplication : Application(), ImageLoaderFactory {

    private val startupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        com.snitrix.snitify.utils.CrashLogger.install(this)
        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
        }

        // Pre-warm disk caches, SQLite DB, ExoPlayer SimpleCache, DataStore, and Coil ImageLoader
        // in parallel with Activity startup so Main Thread never stalls on disk I/O during cold start.
        startupScope.launch {
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_LESS_FAVORABLE)
            kotlinx.coroutines.delay(120L)
            runCatching { DatabaseManager.init(this@SnitrixApplication); DatabaseManager.warmUp() }
            runCatching { HomeFeedCacheManager(this@SnitrixApplication).loadCache() }
            runCatching { ArtistPoolCacheManager(this@SnitrixApplication).loadCache() }
            runCatching { OnboardingDataStore(this@SnitrixApplication).isOnboardingCompleted.first() }
            runCatching { CacheManager.getCache(this@SnitrixApplication) }
            runCatching { this@SnitrixApplication.imageLoader }
        }
    }

    override fun newImageLoader(): ImageLoader {
        // Increase per-host concurrency above OkHttp's default (5) so artist/album grids on
        // lh3.googleusercontent.com / yt3.ggpht.com load in parallel instead of queuing.
        val imageDispatcher = Dispatcher().apply {
            maxRequests = 64
            maxRequestsPerHost = 20
        }
        val imageHttpClient = OkHttpClient.Builder()
            .dispatcher(imageDispatcher)
            .connectionPool(ConnectionPool(10, 5, TimeUnit.MINUTES))
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()

        return ImageLoader.Builder(this)
            .okHttpClient(imageHttpClient)
            .dispatcher(Dispatchers.IO)
            .crossfade(true)
            .allowHardware(Build.VERSION.SDK_INT >= Build.VERSION_CODES.P)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.20)
                    .build()
            }
            .diskCachePolicy(CachePolicy.ENABLED)
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(512 * 1024 * 1024L) // 512MB Disk Cache
                    .build()
            }
            .build()
    }
}
