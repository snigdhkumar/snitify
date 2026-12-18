package com.snitrix.snitify.data.repository

import android.content.Context
import coil.imageLoader
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.snitrix.snitify.data.model.HomeShelf
import com.snitrix.snitify.data.model.Song
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber
import java.io.File
import java.util.Calendar

data class CachedHomeFeed(
    val timestamp: Long,
    val fallbackShortcuts: List<Song>,
    val shelves: List<HomeShelf>,
    val artists: List<String> = emptyList(),
    val languages: List<String> = emptyList()
)

class HomeFeedCacheManager(private val context: Context) {

    private val cacheFile: File
        get() = File(context.filesDir, "home_feed_cache.json")

    companion object {
        @Volatile
        private var memoryCachedFeed: CachedHomeFeed? = null
        private val feedLock = Any()
    }

    fun getMemoryCachedFeed(): CachedHomeFeed? = memoryCachedFeed

    /**
     * Checks if the cached data was fetched today AND matches the current artist/language selections.
     */
    fun isCacheValidFor(selectedArtists: List<String>, selectedLanguages: List<String>): Boolean {
        val current = memoryCachedFeed ?: loadCache() ?: return false
        if (!isSameDay(current.timestamp, System.currentTimeMillis())) return false
        val cachedArtists = current.artists.map { it.lowercase().trim() }.toSet()
        val targetArtists = selectedArtists.map { it.lowercase().trim() }.toSet()
        val cachedLangs = current.languages.map { it.lowercase().trim() }.toSet()
        val targetLangs = selectedLanguages.map { it.lowercase().trim() }.toSet()
        return cachedArtists == targetArtists && cachedLangs == targetLangs
    }

    fun isSameDay(timeA: Long, timeB: Long): Boolean {
        if (timeA <= 0 || timeB <= 0) return false
        val calA = Calendar.getInstance().apply { timeInMillis = timeA }
        val calB = Calendar.getInstance().apply { timeInMillis = timeB }
        return calA.get(Calendar.YEAR) == calB.get(Calendar.YEAR) &&
                calA.get(Calendar.DAY_OF_YEAR) == calB.get(Calendar.DAY_OF_YEAR)
    }

    /**
     * Loads the cached home feed from disk or memory.
     */
    fun loadCache(): CachedHomeFeed? {
        memoryCachedFeed?.let { return it }

        return synchronized(feedLock) {
            memoryCachedFeed?.let { return it }

            try {
                if (!cacheFile.exists()) return null
                val jsonStr = cacheFile.readText()
                if (jsonStr.isBlank()) return null

                val root = JSONObject(jsonStr)
                val timestamp = root.optLong("timestamp", 0L)
                val shortcuts = parseSongList(root.optJSONArray("fallbackShortcuts"))
                val shelves = parseShelvesList(root.optJSONArray("shelves"))
                val artists = parseStringList(root.optJSONArray("artists"))
                val languages = parseStringList(root.optJSONArray("languages"))

                val feed = CachedHomeFeed(
                    timestamp = timestamp,
                    fallbackShortcuts = shortcuts,
                    shelves = shelves,
                    artists = artists,
                    languages = languages
                )
                memoryCachedFeed = feed
                feed
            } catch (e: Exception) {
                Timber.e(e, "Failed to read home feed cache")
                null
            }
        }
    }

    /**
     * Atomically saves the home feed cache to disk, updates in-memory cache,
     * and preloads song thumbnails into Coil's disk cache.
     */
    fun saveCache(
        shelves: List<HomeShelf>,
        fallbackShortcuts: List<Song>,
        artists: List<String> = memoryCachedFeed?.artists ?: emptyList(),
        languages: List<String> = memoryCachedFeed?.languages ?: emptyList(),
        timestamp: Long = System.currentTimeMillis()
    ) {
        try {
            val root = JSONObject().apply {
                put("timestamp", timestamp)
                put("artists", JSONArray(artists))
                put("languages", JSONArray(languages))

                val shortcutsArray = JSONArray()
                fallbackShortcuts.forEach { song ->
                    shortcutsArray.put(songToJson(song))
                }
                put("fallbackShortcuts", shortcutsArray)

                val shelvesArray = JSONArray()
                shelves.forEach { shelf ->
                    val shelfObj = JSONObject().apply {
                        put("title", shelf.title)
                        shelf.subtitle?.let { put("subtitle", it) }
                        val songsArray = JSONArray()
                        shelf.songs.forEach { song ->
                            songsArray.put(songToJson(song))
                        }
                        put("songs", songsArray)
                    }
                    shelvesArray.put(shelfObj)
                }
                put("shelves", shelvesArray)
            }

            val tmpFile = File(context.filesDir, "home_feed_cache.json.tmp")
            tmpFile.writeText(root.toString())
            if (tmpFile.renameTo(cacheFile) || (cacheFile.delete() && tmpFile.renameTo(cacheFile))) {
                Timber.d("Home feed cache saved successfully (${shelves.size} shelves)")
            }

            val newFeed = CachedHomeFeed(timestamp, fallbackShortcuts, shelves, artists, languages)
            memoryCachedFeed = newFeed

            // Pre-cache song thumbnails on disk so images render instantly offline
            val allSongs = (fallbackShortcuts + shelves.flatMap { it.songs }).distinctBy { it.id }
            preloadThumbnails(allSongs)
        } catch (e: Exception) {
            Timber.e(e, "Failed to save home feed cache")
        }
    }

    private fun preloadThumbnails(songs: List<Song>) {
        val loader = context.imageLoader
        for (song in songs.take(35)) {
            val cover = song.finalCover
            if (cover is String && (cover.startsWith("http://") || cover.startsWith("https://"))) {
                val req = ImageRequest.Builder(context)
                    .data(cover)
                    .diskCachePolicy(CachePolicy.ENABLED)
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .build()
                loader.enqueue(req)
            }
        }
    }

    private fun songToJson(song: Song): JSONObject = JSONObject().apply {
        put("id", song.id)
        put("title", song.title)
        put("artist", song.artist)
        put("album", song.album)
        put("duration", song.duration)
        put("coverUrl", song.coverUrl)
    }

    private fun jsonToSong(obj: JSONObject): Song = Song(
        id = obj.optString("id", ""),
        title = obj.optString("title", "Unknown"),
        artist = obj.optString("artist", "Unknown Artist"),
        album = obj.optString("album", ""),
        duration = obj.optInt("duration", 0),
        coverUrl = obj.optString("coverUrl", "")
    )

    private fun parseSongList(array: JSONArray?): List<Song> {
        if (array == null) return emptyList()
        val list = mutableListOf<Song>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            list.add(jsonToSong(obj))
        }
        return list
    }

    private fun parseStringList(array: JSONArray?): List<String> {
        if (array == null) return emptyList()
        val list = mutableListOf<String>()
        for (i in 0 until array.length()) {
            val value = array.optString(i, "").trim()
            if (value.isNotEmpty()) list.add(value)
        }
        return list
    }

    private fun parseShelvesList(array: JSONArray?): List<HomeShelf> {
        if (array == null) return emptyList()
        val list = mutableListOf<HomeShelf>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val title = obj.optString("title", "")
            val subtitle = if (obj.has("subtitle")) obj.optString("subtitle") else null
            val songs = parseSongList(obj.optJSONArray("songs"))
            if (title.isNotBlank()) {
                list.add(HomeShelf(title = title, subtitle = subtitle, songs = songs))
            }
        }
        return list
    }
}
