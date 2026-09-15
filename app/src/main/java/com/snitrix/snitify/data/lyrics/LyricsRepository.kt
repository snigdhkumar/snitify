package com.snitrix.snitify.data.lyrics

import com.snitrix.snitify.data.db.DatabaseManager
import com.snitrix.snitify.data.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber

object LyricsRepository {
    private const val TAG = "LyricsRepository"

    suspend fun getLyrics(song: Song): LyricsResult? = withContext(Dispatchers.IO) {
        // 1. Check local SQLite cache first (instant & offline)
        try {
            val cachedJson = DatabaseManager.getCachedLyrics(song.id)
            if (!cachedJson.isNullOrBlank()) {
                val cachedResult = LyricsHttpClient.json.decodeFromString<LyricsResult>(cachedJson)
                if (cachedResult.lines.isNotEmpty()) {
                    Timber.tag(TAG).d("Loaded lyrics from SQLite cache for: ${song.title}")
                    return@withContext cachedResult
                }
            }
        } catch (e: Exception) {
            Timber.tag(TAG).w(e, "Failed to read cached lyrics for ${song.id}")
        }

        val durationSec = song.duration

        // 2. Priority 1: BetterLyrics (Word/Syllable-Level TTML)
        val betterResult = BetterLyricsProvider.fetchLyrics(
            title = song.title,
            artist = song.artist,
            durationSec = durationSec,
            album = song.album
        )
        if (betterResult != null && betterResult.lines.isNotEmpty()) {
            cacheResult(song.id, betterResult)
            return@withContext betterResult
        }

        // 3. Priority 2: LRCLIB (Line-Level Millisecond LRC)
        val lrcLibResult = LrcLibProvider.fetchLyrics(
            title = song.title,
            artist = song.artist,
            durationSec = durationSec,
            album = song.album
        )
        if (lrcLibResult != null && lrcLibResult.lines.isNotEmpty()) {
            cacheResult(song.id, lrcLibResult)
            return@withContext lrcLibResult
        }

        // 4. Priority 3: YouTube Subtitles / Captions (InnerTube Timed Captions)
        val ytSubResult = YouTubeSubtitleProvider.fetchLyrics(song.id)
        if (ytSubResult != null && ytSubResult.lines.isNotEmpty()) {
            cacheResult(song.id, ytSubResult)
            return@withContext ytSubResult
        }

        Timber.tag(TAG).w("No lyrics found across all providers for ${song.title} by ${song.artist}")
        null
    }

    private fun cacheResult(songId: String, result: LyricsResult) {
        try {
            val json = LyricsHttpClient.json.encodeToString(LyricsResult.serializer(), result)
            DatabaseManager.saveCachedLyrics(
                songId = songId,
                json = json,
                isSynced = result.isSynced,
                isWordLevel = result.isWordLevel,
                provider = result.providerName
            )
        } catch (e: Exception) {
            Timber.tag(TAG).w(e, "Failed to cache lyrics for $songId")
        }
    }
}
