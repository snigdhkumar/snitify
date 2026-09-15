package com.snitrix.snitify.data.lyrics

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import timber.log.Timber
import kotlin.math.abs

@Serializable
private data class LrcLibTrack(
    val id: Long? = null,
    val trackName: String? = null,
    val artistName: String? = null,
    val albumName: String? = null,
    val duration: Double? = null,
    val instrumental: Boolean? = false,
    val plainLyrics: String? = null,
    val syncedLyrics: String? = null
)

object LrcLibProvider {
    private const val TAG = "LrcLibProvider"
    private const val BASE_SEARCH_URL = "https://lrclib.net/api/search"
    private const val BASE_GET_URL = "https://lrclib.net/api/get"

    private val titleCleanupPatterns = listOf(
        Regex("""\s*\(.*?(official|video|audio|lyrics|lyric|visualizer|hd|hq|4k|remaster|remix|live|acoustic|version|edit|extended|radio|clean|explicit).*?\)""", RegexOption.IGNORE_CASE),
        Regex("""\s*\[.*?(official|video|audio|lyrics|lyric|visualizer|hd|hq|4k|remaster|remix|live|acoustic|version|edit|extended|radio|clean|explicit).*?\]""", RegexOption.IGNORE_CASE),
        Regex("""\s*【.*?】"""),
        Regex("""\s*\|.*$"""),
        Regex("""\s*-\s*(official|video|audio|lyrics|lyric|visualizer).*$""", RegexOption.IGNORE_CASE),
        Regex("""\s*\(feat\..*?\)""", RegexOption.IGNORE_CASE),
        Regex("""\s*\(ft\..*?\)""", RegexOption.IGNORE_CASE),
        Regex("""\s*feat\..*$""", RegexOption.IGNORE_CASE),
        Regex("""\s*ft\..*$""", RegexOption.IGNORE_CASE)
    )

    private val artistSeparators = listOf(" & ", " and ", ", ", " x ", " X ", " feat. ", " feat ", " ft. ", " ft ", " featuring ", " with ")

    fun cleanTitle(title: String): String {
        var cleaned = title.trim()
        for (pattern in titleCleanupPatterns) {
            cleaned = cleaned.replace(pattern, "")
        }
        return cleaned.trim()
    }

    fun cleanArtist(artist: String): String {
        var cleaned = artist.trim()
        for (sep in artistSeparators) {
            if (cleaned.contains(sep, ignoreCase = true)) {
                cleaned = cleaned.split(sep, ignoreCase = true, limit = 2)[0]
                break
            }
        }
        return cleaned.trim()
    }

    suspend fun fetchLyrics(
        title: String,
        artist: String,
        durationSec: Int = -1,
        album: String? = null
    ): LyricsResult? = withContext(Dispatchers.IO) {
        try {
            val cleanedTitle = cleanTitle(title)
            val cleanedArtist = cleanArtist(artist)

            // Step 1: Try exact /api/get if duration is known
            if (durationSec > 0) {
                val getResult = queryExact(cleanedTitle, cleanedArtist, durationSec, album)
                if (getResult != null) return@withContext getResult
            }

            // Step 2: Try /api/search with cleaned parameters
            val searchResults = querySearch(cleanedTitle, cleanedArtist)
            if (searchResults.isNotEmpty()) {
                val best = selectBestMatch(searchResults, durationSec, cleanedTitle)
                if (best != null) {
                    return@withContext buildResult(best)
                }
            }

            // Step 3: Fallback query search if title had different words
            if (cleanedTitle != title.trim()) {
                val rawSearchResults = querySearch(title.trim(), artist.trim())
                if (rawSearchResults.isNotEmpty()) {
                    val best = selectBestMatch(rawSearchResults, durationSec, title.trim())
                    if (best != null) {
                        return@withContext buildResult(best)
                    }
                }
            }

            null
        } catch (e: Exception) {
            Timber.tag(TAG).w(e, "Error fetching lyrics from LRCLIB for $title")
            null
        }
    }

    private fun queryExact(title: String, artist: String, durationSec: Int, album: String?): LyricsResult? {
        return try {
            val urlBuilder = BASE_GET_URL.toHttpUrlOrNull()?.newBuilder() ?: return null
            urlBuilder.addQueryParameter("track_name", title)
            urlBuilder.addQueryParameter("artist_name", artist)
            urlBuilder.addQueryParameter("duration", durationSec.toString())
            if (!album.isNullOrBlank()) {
                urlBuilder.addQueryParameter("album_name", album)
            }

            val request = Request.Builder()
                .url(urlBuilder.build())
                .header("User-Agent", "Snitify/1.0 (Android; https://github.com/snitrix/snitify)")
                .build()

            val response = LyricsHttpClient.okHttpClient.newCall(request).execute()
            if (!response.isSuccessful) {
                response.close()
                return null
            }

            val body = response.body?.string()
            response.close()
            if (body.isNullOrBlank()) return null

            val track = LyricsHttpClient.json.decodeFromString<LrcLibTrack>(body)
            buildResult(track)
        } catch (e: Exception) {
            null
        }
    }

    private fun querySearch(title: String, artist: String): List<LrcLibTrack> {
        return try {
            val urlBuilder = BASE_SEARCH_URL.toHttpUrlOrNull()?.newBuilder() ?: return emptyList()
            urlBuilder.addQueryParameter("track_name", title)
            urlBuilder.addQueryParameter("artist_name", artist)

            val request = Request.Builder()
                .url(urlBuilder.build())
                .header("User-Agent", "Snitify/1.0 (Android; https://github.com/snitrix/snitify)")
                .build()

            val response = LyricsHttpClient.okHttpClient.newCall(request).execute()
            if (!response.isSuccessful) {
                response.close()
                return emptyList()
            }

            val body = response.body?.string()
            response.close()
            if (body.isNullOrBlank()) return emptyList()

            LyricsHttpClient.json.decodeFromString<List<LrcLibTrack>>(body)
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun selectBestMatch(tracks: List<LrcLibTrack>, durationSec: Int, targetTitle: String): LrcLibTrack? {
        val withLyrics = tracks.filter { !it.syncedLyrics.isNullOrBlank() || !it.plainLyrics.isNullOrBlank() }
        if (withLyrics.isEmpty()) return null

        // Prefer syncedLyrics with duration within 4 seconds
        if (durationSec > 0) {
            val closeDurationSynced = withLyrics.filter {
                !it.syncedLyrics.isNullOrBlank() && it.duration != null && abs(it.duration - durationSec) <= 4.0
            }.minByOrNull { abs(it.duration!! - durationSec) }
            if (closeDurationSynced != null) return closeDurationSynced
        }

        // Otherwise first with synced lyrics
        val firstSynced = withLyrics.firstOrNull { !it.syncedLyrics.isNullOrBlank() }
        if (firstSynced != null) return firstSynced

        return withLyrics.firstOrNull()
    }

    private fun buildResult(track: LrcLibTrack): LyricsResult? {
        val synced = track.syncedLyrics?.trim()
        if (!synced.isNullOrEmpty()) {
            val lines = LrcParser.parseLrc(synced)
            if (lines.isNotEmpty()) {
                return LyricsResult(
                    lines = lines,
                    isSynced = true,
                    isWordLevel = lines.any { it.words?.isNotEmpty() == true },
                    providerName = "LRCLIB"
                )
            }
        }

        val plain = track.plainLyrics?.trim()
        if (!plain.isNullOrEmpty()) {
            val lines = LrcParser.parsePlainText(plain)
            if (lines.isNotEmpty()) {
                return LyricsResult(
                    lines = lines,
                    isSynced = false,
                    isWordLevel = false,
                    providerName = "LRCLIB (Unsynced)"
                )
            }
        }

        return null
    }
}
