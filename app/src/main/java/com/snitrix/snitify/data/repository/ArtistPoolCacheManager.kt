package com.snitrix.snitify.data.repository

import android.content.Context
import coil.imageLoader
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.metrolist.innertube.YouTube
import com.metrolist.innertube.models.ArtistItem
import com.snitrix.snitify.ui.viewmodel.OnboardingArtist
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber
import java.io.File

/**
 * Manages persistent disk caching and fast in-memory access for artists
 * discovered in onboarding, bottom sheets, and search queries.
 * Saves data into "artist_pool_cache.json".
 */
class ArtistPoolCacheManager(private val context: Context) {

    private val cacheFile: File
        get() = File(context.filesDir, "artist_pool_cache.json")

    private var memoryCachedArtists: List<OnboardingArtist>? = null

    /**
     * Loads the cached artists from memory or disk.
     * Returns empty list if cache doesn't exist.
     */
    fun loadCache(): List<OnboardingArtist> {
        memoryCachedArtists?.let { return it }

        return synchronized(this) {
            memoryCachedArtists?.let { return it }

            try {
                if (!cacheFile.exists()) return emptyList()
                val jsonStr = cacheFile.readText()
                if (jsonStr.isBlank()) return emptyList()

                val jsonArray = JSONArray(jsonStr)
                val list = mutableListOf<OnboardingArtist>()
                for (i in 0 until jsonArray.length()) {
                    val obj = jsonArray.optJSONObject(i) ?: continue
                    val name = obj.optString("name", "")
                    if (name.isBlank()) continue
                    list.add(
                        OnboardingArtist(
                            name = name,
                            imageUrl = obj.optString("imageUrl", ""),
                            channelId = obj.optString("channelId", ""),
                            category = obj.optString("category", "")
                        )
                    )
                }
                memoryCachedArtists = list
                Timber.d("Loaded ${list.size} cached artists from disk")
                list
            } catch (e: Exception) {
                Timber.e(e, "Failed to read artist pool cache")
                emptyList()
            }
        }
    }

    /**
     * Merges [newArtists] with the existing cached artists (deduplicating by normalized name),
     * saves atomically to disk, and updates memory cache.
     */
    fun saveArtists(newArtists: List<OnboardingArtist>) {
        if (newArtists.isEmpty()) return

        synchronized(this) {
            try {
                val currentList = memoryCachedArtists ?: loadCache()
                val seenNames = HashSet<String>(currentList.size + newArtists.size)
                val merged = ArrayList<OnboardingArtist>(currentList.size + newArtists.size)

                // Preserve existing first
                for (artist in currentList) {
                    val key = artist.name.lowercase().trim()
                    if (seenNames.add(key)) {
                        merged.add(artist)
                    }
                }

                // Add newly discovered artists or update image if missing
                for (artist in newArtists) {
                    val key = artist.name.lowercase().trim()
                    if (seenNames.add(key)) {
                        merged.add(artist)
                    } else {
                        // If previously had no image and new one does, update it
                        val existingIndex = merged.indexOfFirst { it.name.lowercase().trim() == key }
                        if (existingIndex >= 0 && merged[existingIndex].imageUrl.isBlank() && artist.imageUrl.isNotBlank()) {
                            merged[existingIndex] = merged[existingIndex].copy(
                                imageUrl = artist.imageUrl,
                                channelId = if (merged[existingIndex].channelId.isBlank()) artist.channelId else merged[existingIndex].channelId
                            )
                        }
                    }
                }

                val jsonArray = JSONArray()
                for (artist in merged) {
                    val obj = JSONObject().apply {
                        put("name", artist.name)
                        put("imageUrl", artist.imageUrl)
                        put("channelId", artist.channelId)
                        put("category", artist.category)
                    }
                    jsonArray.put(obj)
                }

                val tmpFile = File(context.filesDir, "artist_pool_cache.json.tmp")
                tmpFile.writeText(jsonArray.toString())
                if (tmpFile.renameTo(cacheFile) || (cacheFile.delete() && tmpFile.renameTo(cacheFile))) {
                    memoryCachedArtists = merged
                    Timber.d("Saved ${merged.size} artists to persistent cache")
                } else {
                    Timber.w("Failed to rename temporary artist pool cache file")
                }

                preloadThumbnails(newArtists)
            } catch (e: Exception) {
                Timber.e(e, "Failed to save artist pool cache")
            }
        }
    }

    /**
     * Preloads artist image thumbnails into Coil's disk cache in the background.
     */
    fun preloadThumbnails(artists: List<OnboardingArtist>) {
        try {
            val imageLoader = context.imageLoader
            artists.take(30).forEach { artist ->
                if (artist.imageUrl.isNotBlank()) {
                    val req = ImageRequest.Builder(context)
                        .data(artist.imageUrl)
                        .diskCachePolicy(CachePolicy.ENABLED)
                        .memoryCachePolicy(CachePolicy.ENABLED)
                        .build()
                    imageLoader.enqueue(req)
                }
            }
        } catch (e: Exception) {
            Timber.e(e, "Failed to preload artist thumbnails")
        }
    }

    /**
     * Unified artist fetcher used by both Onboarding and Home screen artist pickers.
     * Checks existing disk cache first. For any language with fewer than 10 artists (or if [forceRefresh]),
     * queries YouTube in parallel for "$lang Singers", tags each with category = lang,
     * saves them to persistent disk cache, and preloads thumbnails.
     */
    suspend fun getOrFetchArtistsForLanguages(
        languages: List<String>,
        forceRefresh: Boolean = false,
        onLanguageBatchDiscovered: (suspend (List<OnboardingArtist>) -> Unit)? = null
    ): List<OnboardingArtist> = withContext(Dispatchers.IO) {
        val currentCache = loadCache()
        val targetLangs = languages.ifEmpty { listOf("Hindi", "English") }

        // Find which languages are missing or sparse (< 10 artists)
        val missingLangs = if (forceRefresh) {
            targetLangs
        } else {
            targetLangs.filter { lang ->
                currentCache.count { it.category.equals(lang, ignoreCase = true) } < 10
            }
        }

        if (missingLangs.isEmpty()) {
            return@withContext currentCache
        }

        val newlyDiscovered = mutableListOf<OnboardingArtist>()
        try {
            coroutineScope {
                missingLangs.forEach { lang ->
                    launch {
                        val langList = mutableListOf<OnboardingArtist>()
                        try {
                            val res = YouTube.search("$lang Singers", YouTube.SearchFilter.FILTER_ARTIST).getOrNull()
                            val items = res?.items?.filterIsInstance<ArtistItem>() ?: emptyList()
                            for (item in items) {
                                langList.add(
                                    OnboardingArtist(
                                        name = item.title,
                                        imageUrl = item.thumbnail ?: "",
                                        channelId = item.id,
                                        category = lang
                                    )
                                )
                            }
                        } catch (e: Exception) {
                            Timber.e(e, "Failed to query singers for language $lang")
                        }

                        if (langList.size < 5) {
                            val seeds = SEED_ARTISTS_BY_LANG[lang] ?: emptyList()
                            for (seedName in seeds) {
                                if (langList.none { it.name.equals(seedName, ignoreCase = true) }) {
                                    langList.add(
                                        OnboardingArtist(
                                            name = seedName,
                                            imageUrl = "",
                                            channelId = "seed_${seedName.hashCode()}",
                                            category = lang
                                        )
                                    )
                                }
                            }
                        }

                        if (langList.isNotEmpty()) {
                            saveArtists(langList)
                            synchronized(newlyDiscovered) {
                                newlyDiscovered.addAll(langList)
                            }
                            onLanguageBatchDiscovered?.invoke(langList)
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Timber.e(e, "Error during getOrFetchArtistsForLanguages")
        }

        loadCache()
    }

    companion object {
        val SEED_ARTISTS_BY_LANG: Map<String, List<String>> = mapOf(
            "Hindi" to listOf("Arijit Singh", "Shreya Ghoshal", "Pritam", "Sonu Nigam", "A. R. Rahman", "Badshah", "KK", "Neha Kakkar", "Sunidhi Chauhan", "Jubin Nautiyal", "Mohit Chauhan", "Atif Aslam"),
            "English" to listOf("Taylor Swift", "The Weeknd", "Ed Sheeran", "Billie Eilish", "Coldplay", "Drake", "Bruno Mars", "Dua Lipa", "Post Malone", "Imagine Dragons", "Eminem", "Ariana Grande"),
            "Punjabi" to listOf("Diljit Dosanjh", "Karan Aujla", "AP Dhillon", "Sidhu Moose Wala", "Shubh", "Amrinder Gill", "B Praak", "Guru Randhawa"),
            "Tamil" to listOf("Anirudh Ravichander", "A. R. Rahman", "Yuvan Shankar Raja", "Sid Sriram", "Harris Jayaraj", "D. Imman"),
            "Telugu" to listOf("Thaman S", "Devi Sri Prasad", "Sid Sriram", "Anurag Kulkarni", "Ram Miriyala", "Mangli"),
            "Bhojpuri" to listOf("Khesari Lal Yadav", "Pawan Singh", "Pramod Premi Yadav", "Shilpi Raj", "Arvind Akela Kallu"),
            "Bengali" to listOf("Anupam Roy", "Rupam Islam", "Arijit Singh", "Shreya Ghoshal", "Nachiketa Chakraborty"),
            "Marathi" to listOf("Ajay-Atul", "Swapnil Bandodkar", "Avadhoot Gupte", "Adarsh Shinde"),
            "Malayalam" to listOf("Sushin Shyam", "Hesham Abdul Wahab", "Jassie Gift", "K. S. Chithra"),
            "Kannada" to listOf("Vijay Prakash", "Sanjith Hegde", "Raghu Dixit", "Charan Raj"),
            "Gujarati" to listOf("Kinjal Dave", "Geeta Rabari", "Jignesh Kaviraj", "Aditya Gadhvi"),
            "Spanish" to listOf("Bad Bunny", "Rosalía", "J Balvin", "Shakira", "Karol G", "Maluma"),
            "K-Pop" to listOf("BTS", "BLACKPINK", "NewJeans", "Stray Kids", "TWICE", "SEVENTEEN")
        )
    }
}
