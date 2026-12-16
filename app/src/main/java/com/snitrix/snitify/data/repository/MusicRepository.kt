package com.snitrix.snitify.data.repository

import android.content.Context
import com.metrolist.innertube.YouTube
import com.metrolist.innertube.models.AlbumItem
import com.metrolist.innertube.models.ArtistItem
import com.metrolist.innertube.models.EpisodeItem
import com.metrolist.innertube.models.SongItem
import com.metrolist.innertube.models.WatchEndpoint
import com.metrolist.innertube.models.YTItem
import com.metrolist.innertube.pages.AlbumPage
import com.metrolist.innertube.pages.ArtistPage
import com.metrolist.innertube.pages.HomePage
import com.metrolist.innertube.pages.PlaylistPage
import com.metrolist.innertube.pages.PodcastPage
import com.metrolist.innertube.pages.SearchSummaryPage
import com.snitrix.snitify.data.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import timber.log.Timber

data class LanguagePageData(
    val language: String,
    val songs: List<Song>,
    val albums: List<AlbumItem>,
    val artists: List<ArtistItem>
)

enum class SearchFilterType(val label: String) {
    ALL("All"),
    SONGS("Songs"),
    ARTISTS("Artists"),
    ALBUMS("Albums"),
    PLAYLISTS("Playlists"),
    PODCASTS("Podcasts")
}

fun SongItem.toSnitifySong(): Song = Song(
    id = id,
    title = title,
    artist = artists.joinToString(", ") { it.name },
    album = album?.name ?: "Unknown Album",
    duration = duration ?: 0,
    coverUrl = thumbnail ?: "",
    artistId = artists.firstOrNull()?.id,
    albumId = album?.id
)

fun EpisodeItem.toSnitifySong(): Song = Song(
    id = id,
    title = title,
    artist = author?.name ?: podcast?.name ?: "Podcast",
    album = podcast?.name ?: "Podcast",
    duration = duration ?: 0,
    coverUrl = thumbnail ?: "",
    artistId = author?.id,
    isEpisode = true,
    podcastId = podcast?.id
)

class MusicRepository {

    suspend fun getRecommendedSongs(): List<Song> = withContext(Dispatchers.IO) {
        try {
            val homePage = YouTube.home().getOrNull()
            val songs = homePage?.sections?.flatMap { section ->
                section.items.filterIsInstance<SongItem>().map { it.toSnitifySong() }
            } ?: emptyList()

            if (songs.isNotEmpty()) {
                Timber.d("Fetched ${songs.size} real songs from YouTube Music home page")
                songs.distinctBy { it.id }
            } else {
                // If YouTube home returns nothing (e.g. at initial sync/auth delay),
                // search for a generic music tag to get real active songs
                searchSongs("acoustic pop").getOrNull() ?: emptyList()
            }
        } catch (e: Exception) {
            Timber.e(e, "Failed to load dynamic home songs")
            emptyList()
        }
    }

    suspend fun searchSongs(query: String): Result<List<Song>> = withContext(Dispatchers.IO) {
        runCatching {
            val result = YouTube.search(query, YouTube.SearchFilter.FILTER_SONG).getOrThrow()
            result.items.filterIsInstance<SongItem>().map { it.toSnitifySong() }
        }
    }

    suspend fun searchSummary(query: String): Result<SearchSummaryPage> = withContext(Dispatchers.IO) {
        YouTube.searchSummary(query)
    }

    suspend fun searchItems(query: String, filter: YouTube.SearchFilter): Result<List<YTItem>> = withContext(Dispatchers.IO) {
        runCatching {
            YouTube.search(query, filter).getOrThrow().items
        }
    }

    suspend fun getArtistPage(browseIdOrName: String): Result<ArtistPage> = withContext(Dispatchers.IO) {
        runCatching {
            val resolvedId = if (browseIdOrName.startsWith("UC") || browseIdOrName.startsWith("FEmusic")) {
                browseIdOrName
            } else {
                val searchRes = YouTube.search(browseIdOrName, YouTube.SearchFilter.FILTER_ARTIST).getOrThrow()
                searchRes.items.filterIsInstance<ArtistItem>().firstOrNull()?.id
                    ?: throw IllegalStateException("Artist not found: $browseIdOrName")
            }
            YouTube.artist(resolvedId).getOrThrow()
        }
    }

    suspend fun getAlbumPage(browseId: String): Result<AlbumPage> = withContext(Dispatchers.IO) {
        YouTube.album(browseId)
    }

    suspend fun getRemotePlaylistPage(playlistId: String): Result<PlaylistPage> = withContext(Dispatchers.IO) {
        YouTube.playlist(playlistId)
    }

    suspend fun getPodcastPage(podcastId: String): Result<PodcastPage> = withContext(Dispatchers.IO) {
        YouTube.podcast(podcastId)
    }

    suspend fun getPodcastDiscover(): Result<List<HomePage.Section>> = withContext(Dispatchers.IO) {
        runCatching {
            YouTube.podcastDiscover().getOrThrow().sections
        }
    }

    suspend fun getRadioSongs(videoId: String): Result<List<Song>> = withContext(Dispatchers.IO) {
        runCatching {
            val nextResult = YouTube.next(WatchEndpoint(videoId = videoId)).getOrThrow()
            nextResult.items.map { it.toSnitifySong() }
        }
    }

    suspend fun getLanguagePage(language: String): Result<LanguagePageData> = withContext(Dispatchers.IO) {
        runCatching {
            coroutineScope {
                val songsDeferred = async {
                    YouTube.search("$language top hits", YouTube.SearchFilter.FILTER_SONG)
                        .getOrNull()?.items?.filterIsInstance<SongItem>()?.map { it.toSnitifySong() }
                        .orEmpty()
                }
                val albumsDeferred = async {
                    YouTube.search("$language hits", YouTube.SearchFilter.FILTER_ALBUM)
                        .getOrNull()?.items?.filterIsInstance<AlbumItem>()
                        .orEmpty()
                }
                val artistsDeferred = async {
                    YouTube.search("$language singers", YouTube.SearchFilter.FILTER_ARTIST)
                        .getOrNull()?.items?.filterIsInstance<ArtistItem>()
                        .orEmpty()
                }
                LanguagePageData(
                    language = language,
                    songs = songsDeferred.await(),
                    albums = albumsDeferred.await(),
                    artists = artistsDeferred.await()
                )
            }
        }
    }

    suspend fun getSuggestions(query: String): Result<List<String>> = withContext(Dispatchers.IO) {
        runCatching {
            val result = YouTube.searchSuggestions(query).getOrThrow()
            result.queries
        }
    }

    private val CALL_RECORDING_PATH_KEYWORDS = listOf(
        "call_rec", "callrecord", "call-record", "call_recording", "call recording",
        "call-recording", "call-recordings", "callrecordings", "call records", "call_records",
        "phonerecord", "phone_record", "phone-record", "phonerecording", "phone_recording",
        "voicecall", "voice_call", "voice-call",
        "recordings/call", "recording/call", "records/call", "record/call",
        "sound_recorder/call", "soundrecorder/call", "voice_recorder/call", "voicerecorder/call",
        "miui/sound_recorder", "cubecallrecorder", "cube call recorder",
        "autocallrecorder", "auto call recorder", "automatic call recorder",
        "truecaller", "callapp", "acrcalls", "boldbeast",
        "whatsapp", "com.whatsapp", "whatsapp audio", "whatsapp voice", "whatsapp business"
    )

    private val CALL_RECORDING_ALBUMS = setOf(
        "call", "calls", "call recording", "call recordings", "call record", "call records",
        "phone record", "phonerecord", "phone records", "sound recorder", "voice recorder",
        "voice call", "call_rec",
        "whatsapp", "whatsapp audio", "whatsapp voice notes",
        "whatsapp business audio", "whatsapp business voice notes"
    )

    private val WHATSAPP_FILENAME_REGEX = Regex("^(ptt|aud)-\\d{8}-wa\\d+.*", RegexOption.IGNORE_CASE)

    fun isCallRecordingOrNonMusic(
        path: String,
        title: String,
        artist: String,
        album: String,
        durationSec: Int
    ): Boolean {
        if (durationSec in 1..9) return true
        if (path.contains("/.") || path.startsWith(".")) return true

        val lowerPath = path.lowercase()
        val lowerTitle = title.lowercase()
        val lowerAlbum = album.lowercase().trim()
        val lowerArtist = artist.lowercase().trim()

        if (CALL_RECORDING_PATH_KEYWORDS.any { lowerPath.contains(it) }) return true

        if (lowerTitle.startsWith("call@") ||
            lowerTitle.startsWith("call_") ||
            lowerTitle.startsWith("call-") ||
            lowerTitle.startsWith("call ") ||
            lowerTitle.contains("call_record") ||
            lowerTitle.contains("call-record")
        ) {
            return true
        }

        if (CALL_RECORDING_ALBUMS.contains(lowerAlbum)) return true

        if (WHATSAPP_FILENAME_REGEX.matches(lowerTitle) || lowerTitle.contains("-wa0")) {
            return true
        }

        if (lowerArtist == "call recording" || lowerArtist == "voice call" || lowerArtist == "phone record") {
            return true
        }

        return false
    }

    fun getDeviceMediaSongs(context: Context): List<Song> = try {
        val songs = mutableListOf<Song>()
        val uri = android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            android.provider.MediaStore.Audio.Media._ID,
            android.provider.MediaStore.Audio.Media.TITLE,
            android.provider.MediaStore.Audio.Media.DISPLAY_NAME,
            android.provider.MediaStore.Audio.Media.ARTIST,
            android.provider.MediaStore.Audio.Media.ALBUM,
            android.provider.MediaStore.Audio.Media.ALBUM_ID,
            android.provider.MediaStore.Audio.Media.DURATION,
            android.provider.MediaStore.Audio.Media.DATA,
            android.provider.MediaStore.Audio.Media.DATE_ADDED
        )
        val selectionBuilder = StringBuilder("${android.provider.MediaStore.Audio.Media.IS_MUSIC} != 0")
        selectionBuilder.append(" AND (${android.provider.MediaStore.Audio.Media.IS_RINGTONE} == 0 OR ${android.provider.MediaStore.Audio.Media.IS_RINGTONE} IS NULL)")
        selectionBuilder.append(" AND (${android.provider.MediaStore.Audio.Media.IS_NOTIFICATION} == 0 OR ${android.provider.MediaStore.Audio.Media.IS_NOTIFICATION} IS NULL)")
        selectionBuilder.append(" AND (${android.provider.MediaStore.Audio.Media.IS_ALARM} == 0 OR ${android.provider.MediaStore.Audio.Media.IS_ALARM} IS NULL)")
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            selectionBuilder.append(" AND (${android.provider.MediaStore.Audio.Media.IS_RECORDING} == 0 OR ${android.provider.MediaStore.Audio.Media.IS_RECORDING} IS NULL)")
        }
        val selection = selectionBuilder.toString()
        val cursor = context.contentResolver.query(uri, projection, selection, null, "${android.provider.MediaStore.Audio.Media.DATE_ADDED} DESC")

        cursor?.use { c ->
            val idCol = c.getColumnIndexOrThrow(android.provider.MediaStore.Audio.Media._ID)
            val titleCol = c.getColumnIndexOrThrow(android.provider.MediaStore.Audio.Media.TITLE)
            val displayNameCol = c.getColumnIndex(android.provider.MediaStore.Audio.Media.DISPLAY_NAME)
            val artistCol = c.getColumnIndexOrThrow(android.provider.MediaStore.Audio.Media.ARTIST)
            val albumCol = c.getColumnIndexOrThrow(android.provider.MediaStore.Audio.Media.ALBUM)
            val albumIdCol = c.getColumnIndex(android.provider.MediaStore.Audio.Media.ALBUM_ID)
            val durationCol = c.getColumnIndexOrThrow(android.provider.MediaStore.Audio.Media.DURATION)
            val dataCol = c.getColumnIndexOrThrow(android.provider.MediaStore.Audio.Media.DATA)
            val dateCol = c.getColumnIndex(android.provider.MediaStore.Audio.Media.DATE_ADDED)

            while (c.moveToNext()) {
                val id = c.getLong(idCol)
                val rawTitle = c.getString(titleCol) ?: "Unknown Title"
                val displayName = if (displayNameCol >= 0) c.getString(displayNameCol) else null
                val fileNameTitle = displayName?.substringBeforeLast(".")?.ifEmpty { null }
                val title = fileNameTitle ?: (if (rawTitle != "<unknown>" && rawTitle.isNotEmpty()) rawTitle else "Unknown Title")
                val rawArtist = c.getString(artistCol) ?: "Unknown Artist"
                val artist = if (rawArtist == "<unknown>") "Unknown Artist" else rawArtist
                val album = c.getString(albumCol) ?: "Unknown Album"
                val duration = (c.getLong(durationCol) / 1000).toInt()
                val dataPath = c.getString(dataCol) ?: ""
                val albumId = if (albumIdCol >= 0) c.getLong(albumIdCol) else -1L
                val dateAdded = if (dateCol >= 0) c.getLong(dateCol) else 0L

                val file = try { java.io.File(dataPath) } catch (e: Exception) { null }
                val actualFileName = if (file != null && file.nameWithoutExtension.isNotBlank()) {
                    file.nameWithoutExtension
                } else {
                    title
                }

                if (isCallRecordingOrNonMusic(dataPath, actualFileName, artist, album, duration)) {
                    continue
                }

                val contentUri = android.content.ContentUris.withAppendedId(
                    android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id
                ).toString()

                val albumArtUri = if (albumId > 0) {
                    android.content.ContentUris.withAppendedId(
                        android.net.Uri.parse("content://media/external/audio/albumart"), albumId
                    ).toString()
                } else {
                    ""
                }

                val folderName = file?.parentFile?.name ?: "Storage"

                songs.add(
                    Song(
                        id = contentUri,
                        title = actualFileName,
                        artist = "$artist - $folderName",
                        album = album,
                        duration = duration,
                        coverUrl = albumArtUri,
                        dateAdded = dateAdded
                    )
                )
            }
        }
        songs
    } catch (e: Exception) {
        Timber.e(e, "Error scanning MediaStore audio")
        emptyList()
    }
}
