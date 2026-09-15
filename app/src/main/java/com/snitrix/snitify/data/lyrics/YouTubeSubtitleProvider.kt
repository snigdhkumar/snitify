package com.snitrix.snitify.data.lyrics

import com.metrolist.innertube.YouTube
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber

object YouTubeSubtitleProvider {
    private const val TAG = "YouTubeSubtitleProvider"

    suspend fun fetchLyrics(videoId: String): LyricsResult? = withContext(Dispatchers.IO) {
        if (videoId.isBlank() || videoId.contains("spotify") || videoId.contains("import") || videoId.length != 11) {
            return@withContext null
        }

        try {
            val transcriptResult = YouTube.transcript(videoId).getOrNull()
            if (transcriptResult.isNullOrBlank()) return@withContext null

            val lines = LrcParser.parseLrc(transcriptResult)
            if (lines.isEmpty()) return@withContext null

            Timber.tag(TAG).i("Loaded ${lines.size} subtitle cues from YouTube for $videoId")
            LyricsResult(
                lines = lines,
                isSynced = true,
                isWordLevel = false,
                providerName = "YouTube Subtitles"
            )
        } catch (e: Exception) {
            Timber.tag(TAG).w(e, "Failed to fetch YouTube subtitles for $videoId")
            null
        }
    }
}
