package com.snitrix.snitify.data.lyrics

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import timber.log.Timber

@Serializable
private data class TTMLResponse(
    val ttml: String? = null
)

object BetterLyricsProvider {
    private const val TAG = "BetterLyricsProvider"
    private const val BASE_URL = "https://lyrics-api.boidu.dev/getLyrics"

    suspend fun fetchLyrics(
        title: String,
        artist: String,
        durationSec: Int = -1,
        album: String? = null
    ): LyricsResult? = withContext(Dispatchers.IO) {
        try {
            val urlBuilder = BASE_URL.toHttpUrlOrNull()?.newBuilder() ?: return@withContext null
            urlBuilder.addQueryParameter("s", title)
            urlBuilder.addQueryParameter("a", artist)
            if (durationSec > 0) {
                urlBuilder.addQueryParameter("d", durationSec.toString())
            }
            if (!album.isNullOrBlank()) {
                urlBuilder.addQueryParameter("al", album)
            }

            val request = Request.Builder()
                .url(urlBuilder.build())
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                .header("Accept", "application/json")
                .build()

            val response = LyricsHttpClient.okHttpClient.newCall(request).execute()
            if (!response.isSuccessful) {
                Timber.tag(TAG).d("BetterLyrics returned HTTP ${response.code} for $title by $artist")
                response.close()
                return@withContext null
            }

            val body = response.body?.string()
            response.close()
            if (body.isNullOrBlank()) return@withContext null

            val parsedJson = try {
                LyricsHttpClient.json.decodeFromString<TTMLResponse>(body)
            } catch (e: Exception) {
                Timber.tag(TAG).w(e, "Failed to decode BetterLyrics JSON")
                null
            }

            val ttml = parsedJson?.ttml?.trim()
            if (ttml.isNullOrEmpty()) return@withContext null

            val lines = LrcParser.parseTTML(ttml)
            if (lines.isEmpty()) return@withContext null

            val hasWordTimings = lines.any { it.words?.isNotEmpty() == true }
            Timber.tag(TAG).i("Successfully loaded ${lines.size} TTML lines from BetterLyrics (wordLevel=$hasWordTimings)")

            LyricsResult(
                lines = lines,
                isSynced = true,
                isWordLevel = hasWordTimings,
                providerName = "BetterLyrics"
            )
        } catch (e: Exception) {
            Timber.tag(TAG).w(e, "Error fetching from BetterLyrics for $title")
            null
        }
    }
}
