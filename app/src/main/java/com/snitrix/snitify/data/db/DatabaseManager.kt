package com.snitrix.snitify.data.db

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.snitrix.snitify.data.model.Song

data class DownloadedTrack(
    val id: String,
    val title: String,
    val artist: String,
    val coverUrl: String,
    val localPath: String,
    val coverLocalPath: String
)

data class Playlist(
    val id: Long,
    val name: String,
    val logoPath: String?
)

data class TopArtistStat(
    val artist: String,
    val thumbnail: String,
    val playCount: Int,
    val totalMs: Long
)

data class MonthlyListeningStats(
    val totalListenedMs: Long,
    val playCount: Int,
    val topArtist: String?,
    val streakDays: Int,
    val topArtists: List<TopArtistStat>
)

data class EpisodeProgress(
    val episodeId: String,
    val positionMs: Long,
    val durationMs: Long
)

data class FollowedPodcast(
    val id: String,
    val title: String,
    val author: String,
    val thumbnail: String
)

data class SyncOutboxEntry(
    val entityType: String,
    val entityId: String,
    val op: String,
    val payload: String?,
    val updatedAt: Long
)

object DatabaseManager {
    private const val DATABASE_NAME = "metrolist.db"
    private const val DATABASE_VERSION = 8

    @Volatile private var dbHelper: DatabaseHelper? = null
    @Volatile private var isPrivateSessionActive: () -> Boolean = { false }
    @Volatile var isSyncEnabled: () -> Boolean = { false }
    @Volatile var onSyncMutationListener: (() -> Unit)? = null
    @Volatile private var isApplyingRemoteSync: Boolean = false

    private fun recordSyncOp(entityType: String, entityId: String, op: String, payload: String? = null) {
        if (dbHelper == null || isApplyingRemoteSync || !isSyncEnabled()) return
        try {
            val values = ContentValues().apply {
                put("entity_type", entityType)
                put("entity_id", entityId)
                put("op", op)
                put("payload", payload)
                put("updated_at", System.currentTimeMillis())
            }
            db.insertWithOnConflict("sync_outbox", null, values, SQLiteDatabase.CONFLICT_REPLACE)
            onSyncMutationListener?.invoke()
        } catch (e: Exception) {
            timber.log.Timber.w(e, "Failed to enqueue sync op $entityType/$entityId")
        }
    }

    @Synchronized
    fun init(context: Context) {
        if (dbHelper == null) {
            dbHelper = DatabaseHelper(context.applicationContext)
        }
        val prefs = context.applicationContext.getSharedPreferences("snitify_settings", Context.MODE_PRIVATE)
        isPrivateSessionActive = {
            prefs.getBoolean("private_session_mode", false)
        }
    }

    fun warmUp() {
        if (dbHelper == null) return
        db
    }

    private val db: SQLiteDatabase
        get() = dbHelper?.writableDatabase ?: throw IllegalStateException("DatabaseManager not initialized")

    // ─── Recently Played ──────────────────────────────────────────────────────

    fun addRecentlyPlayed(song: Song) {
        if (dbHelper == null || isPrivateSessionActive()) return
        val values = ContentValues().apply {
            put("id", song.id)
            put("title", song.title)
            put("artist", song.artist)
            put("album", song.album)
            put("duration", song.duration)
            put("cover_url", song.coverUrl)
            put("played_at", System.currentTimeMillis())
        }
        db.insertWithOnConflict("recently_played", null, values, SQLiteDatabase.CONFLICT_REPLACE)
        // Prune to top 20
        db.execSQL("DELETE FROM recently_played WHERE id NOT IN (SELECT id FROM recently_played ORDER BY played_at DESC LIMIT 20)")
        recordSyncOp("recent", song.id, "upsert")
    }

    fun removeRecentlyPlayed(songId: String) {
        if (dbHelper == null) return
        try {
            db.delete("recently_played", "id = ?", arrayOf(songId))
        } catch (e: Exception) {
            timber.log.Timber.e(e, "Failed to remove recently played song $songId")
        }
    }

    fun getRecentlyPlayed(): List<Song> {
        val list = mutableListOf<Song>()
        if (dbHelper == null) return list
        val localCovers = getAllLocalCoverPaths()
        val cursor = db.query("recently_played", null, null, null, null, null, "played_at DESC")
        if (cursor.moveToFirst()) {
            do {
                val id       = cursor.getString(cursor.getColumnIndexOrThrow("id"))
                val title    = cursor.getString(cursor.getColumnIndexOrThrow("title"))
                val artist   = cursor.getString(cursor.getColumnIndexOrThrow("artist"))
                val album    = cursor.getString(cursor.getColumnIndexOrThrow("album"))
                val duration = cursor.getInt(cursor.getColumnIndexOrThrow("duration"))
                val coverUrl = cursor.getString(cursor.getColumnIndexOrThrow("cover_url"))
                val offlineCover = localCovers[id]
                list.add(Song(id, title, artist, album, duration, offlineCover ?: coverUrl))
            } while (cursor.moveToNext())
        }
        cursor.close()
        return list
    }

    // ─── Downloads ────────────────────────────────────────────────────────────

    fun insertDownload(
        id: String, title: String, artist: String, album: String,
        duration: Int, coverUrl: String, localPath: String, coverLocalPath: String
    ) {
        val values = ContentValues().apply {
            put("id", id)
            put("title", title)
            put("artist", artist)
            put("album", album)
            put("duration", duration)
            put("cover_url", coverUrl)
            put("local_path", localPath)
            put("cover_local_path", coverLocalPath)
        }
        db.insertWithOnConflict("downloads", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun isDownloaded(id: String): Boolean {
        if (dbHelper == null) return false
        val cursor = db.query("downloads", arrayOf("id"), "id = ?", arrayOf(id), null, null, null)
        val exists = cursor.count > 0
        cursor.close()
        return exists
    }

    fun getDownloadPath(id: String): String? {
        if (dbHelper == null) return null
        val cursor = db.query("downloads", arrayOf("local_path"), "id = ?", arrayOf(id), null, null, null)
        var path: String? = null
        if (cursor.moveToFirst()) path = cursor.getString(0)
        cursor.close()
        return path
    }

    private fun getAllLocalCoverPaths(): Map<String, String> {
        if (dbHelper == null) return emptyMap()
        val map = HashMap<String, String>()
        val cursor = db.query(
            "downloads",
            arrayOf("id", "cover_local_path"),
            "cover_local_path IS NOT NULL AND cover_local_path != ''",
            null, null, null, null
        )
        if (cursor.moveToFirst()) {
            do {
                val id = cursor.getString(0)
                val path = cursor.getString(1)
                if (!id.isNullOrBlank() && !path.isNullOrBlank()) {
                    map[id] = path
                }
            } while (cursor.moveToNext())
        }
        cursor.close()
        return map
    }

    fun getLocalCoverPath(id: String): String? {
        if (dbHelper == null) return null
        val cursor = db.query("downloads", arrayOf("cover_local_path"), "id = ?", arrayOf(id), null, null, null)
        var path: String? = null
        if (cursor.moveToFirst()) path = cursor.getString(0)
        cursor.close()
        return path
    }

    fun getAllDownloads(): List<Song> {
        val list = mutableListOf<Song>()
        if (dbHelper == null) return list
        val cursor = db.query("downloads", null, null, null, null, null, "rowid DESC")
        if (cursor.moveToFirst()) {
            do {
                val id       = cursor.getString(cursor.getColumnIndexOrThrow("id"))
                val title    = cursor.getString(cursor.getColumnIndexOrThrow("title"))
                val artist   = cursor.getString(cursor.getColumnIndexOrThrow("artist"))
                val album    = cursor.getString(cursor.getColumnIndexOrThrow("album"))
                val duration = cursor.getInt(cursor.getColumnIndexOrThrow("duration"))
                val coverUrl = cursor.getString(cursor.getColumnIndexOrThrow("cover_url"))
                val coverLocal = cursor.getString(cursor.getColumnIndexOrThrow("cover_local_path"))
                val finalCoverStr = when {
                    coverLocal.isNotBlank() && java.io.File(coverLocal).exists() && java.io.File(coverLocal).length() > 0 -> coverLocal
                    coverUrl.isNotBlank() && coverUrl != "null" && coverUrl != "defaultthumbnail" -> coverUrl
                    id.length == 11 && id.all { it.isLetterOrDigit() || it == '_' || it == '-' } -> "https://img.youtube.com/vi/$id/hqdefault.jpg"
                    else -> coverLocal.ifEmpty { coverUrl }
                }
                list.add(Song(id, title, artist, album, duration, finalCoverStr))
            } while (cursor.moveToNext())
        }
        cursor.close()
        return list
    }

    fun deleteDownload(id: String) {
        db.delete("downloads", "id = ?", arrayOf(id))
    }

    // ─── Playlists ────────────────────────────────────────────────────────────

    fun createPlaylist(name: String, logoPath: String?): Long {
        val remoteId = java.util.UUID.randomUUID().toString()
        val values = ContentValues().apply {
            put("name", name)
            put("logo_path", logoPath)
            put("remote_id", remoteId)
        }
        val id = db.insert("playlists", null, values)
        if (id > 0L) {
            recordSyncOp("playlist", remoteId, "upsert")
        }
        return id
    }

    fun getAllPlaylists(): List<Playlist> {
        val list = mutableListOf<Playlist>()
        if (dbHelper == null) return list
        val cursor = db.query("playlists", null, null, null, null, null, "id DESC")
        if (cursor.moveToFirst()) {
            do {
                val id       = cursor.getLong(cursor.getColumnIndexOrThrow("id"))
                val name     = cursor.getString(cursor.getColumnIndexOrThrow("name"))
                val logoPath = cursor.getString(cursor.getColumnIndexOrThrow("logo_path"))
                list.add(Playlist(id, name, logoPath))
            } while (cursor.moveToNext())
        }
        cursor.close()
        return list
    }

    fun deletePlaylist(playlistId: Long) {
        val remoteId = getPlaylistRemoteId(playlistId)
        db.delete("playlists", "id = ?", arrayOf(playlistId.toString()))
        db.delete("playlist_songs", "playlist_id = ?", arrayOf(playlistId.toString()))
        if (!remoteId.isNullOrBlank()) {
            recordSyncOp("playlist", remoteId, "delete")
        }
    }

    fun updatePlaylist(id: Long, name: String, logoPath: String?) {
        val values = ContentValues().apply {
            put("name", name)
            put("logo_path", logoPath)
        }
        db.update("playlists", values, "id = ?", arrayOf(id.toString()))
        val remoteId = getOrCreatePlaylistRemoteId(id)
        if (!remoteId.isNullOrBlank()) {
            recordSyncOp("playlist", remoteId, "upsert")
        }
    }

    fun playlistExists(name: String, excludeId: Long? = null): Boolean {
        val selection = if (excludeId != null) "name = ? COLLATE NOCASE AND id != ?" else "name = ? COLLATE NOCASE"
        val selectionArgs = if (excludeId != null) arrayOf(name, excludeId.toString()) else arrayOf(name)
        val cursor = db.query("playlists", arrayOf("id"), selection, selectionArgs, null, null, null)
        val exists = cursor.count > 0
        cursor.close()
        return exists
    }

    fun addSongToPlaylist(
        playlistId: Long, songId: String, title: String, artist: String,
        album: String, duration: Int, coverUrl: String
    ) {
        val values = ContentValues().apply {
            put("playlist_id", playlistId)
            put("song_id", songId)
            put("title", title)
            put("artist", artist)
            put("album", album)
            put("duration", duration)
            put("cover_url", coverUrl)
        }
        db.insertWithOnConflict("playlist_songs", null, values, SQLiteDatabase.CONFLICT_REPLACE)
        val remoteId = getOrCreatePlaylistRemoteId(playlistId)
        if (!remoteId.isNullOrBlank()) {
            recordSyncOp("playlist_song", "$remoteId::$songId", "upsert")
        }
    }

    fun removeSongFromPlaylist(playlistId: Long, songId: String) {
        db.delete("playlist_songs", "playlist_id = ? AND song_id = ?",
            arrayOf(playlistId.toString(), songId))
        val remoteId = getPlaylistRemoteId(playlistId)
        if (!remoteId.isNullOrBlank()) {
            recordSyncOp("playlist_song", "$remoteId::$songId", "delete")
        }
    }

    fun getPlaylistSongs(playlistId: Long): List<Song> {
        val list = mutableListOf<Song>()
        if (dbHelper == null) return list
        val localCovers = getAllLocalCoverPaths()
        val cursor = db.query("playlist_songs", null, "playlist_id = ?",
            arrayOf(playlistId.toString()), null, null, "rowid ASC")
        if (cursor.moveToFirst()) {
            do {
                val songId   = cursor.getString(cursor.getColumnIndexOrThrow("song_id"))
                val title    = cursor.getString(cursor.getColumnIndexOrThrow("title"))
                val artist   = cursor.getString(cursor.getColumnIndexOrThrow("artist"))
                val album    = cursor.getString(cursor.getColumnIndexOrThrow("album"))
                val duration = cursor.getInt(cursor.getColumnIndexOrThrow("duration"))
                val coverUrl = cursor.getString(cursor.getColumnIndexOrThrow("cover_url"))
                val offlineCoverPath = localCovers[songId]
                val validOfflineCover = offlineCoverPath?.takeIf { it.isNotBlank() && java.io.File(it).exists() }
                val finalCoverUrl = when {
                    validOfflineCover != null -> validOfflineCover
                    coverUrl.isNotBlank() && coverUrl != "null" && coverUrl != "defaultthumbnail" -> coverUrl
                    songId.length == 11 && songId.all { it.isLetterOrDigit() || it == '_' || it == '-' } -> "https://img.youtube.com/vi/$songId/hqdefault.jpg"
                    else -> coverUrl
                }
                list.add(Song(songId, title, artist, album, duration, finalCoverUrl))
            } while (cursor.moveToNext())
        }
        cursor.close()
        return list
    }

    // ─── Favorites ────────────────────────────────────────────────────────────

    fun addFavorite(id: String, title: String, artist: String, album: String, duration: Int, coverUrl: String) {
        val values = ContentValues().apply {
            put("id", id)
            put("title", title)
            put("artist", artist)
            put("album", album)
            put("duration", duration)
            put("cover_url", coverUrl)
        }
        db.insertWithOnConflict("favorites", null, values, SQLiteDatabase.CONFLICT_REPLACE)
        recordSyncOp("favorite", id, "upsert")
    }

    fun updateFavoriteCover(oldId: String, newId: String, newCoverUrl: String) {
        if (dbHelper == null) return
        val values = ContentValues().apply {
            put("id", newId)
            put("cover_url", newCoverUrl)
        }
        db.update("favorites", values, "id = ?", arrayOf(oldId))
    }

    fun addFavoritesBatch(songs: List<Song>) {
        if (dbHelper == null || songs.isEmpty()) return
        db.beginTransaction()
        try {
            for (song in songs) {
                val values = ContentValues().apply {
                    put("id", song.id)
                    put("title", song.title)
                    put("artist", song.artist)
                    put("album", song.album ?: "")
                    put("duration", song.duration)
                    put("cover_url", song.coverUrl ?: "")
                }
                db.insertWithOnConflict("favorites", null, values, SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        songs.forEach { recordSyncOp("favorite", it.id, "upsert") }
    }

    fun addPlaylistSongsBatch(playlistId: Long, songs: List<Song>) {
        if (dbHelper == null || songs.isEmpty()) return
        db.beginTransaction()
        try {
            for (song in songs) {
                val values = ContentValues().apply {
                    put("playlist_id", playlistId)
                    put("song_id", song.id)
                    put("title", song.title)
                    put("artist", song.artist)
                    put("album", song.album ?: "")
                    put("duration", song.duration)
                    put("cover_url", song.coverUrl ?: "")
                }
                db.insertWithOnConflict("playlist_songs", null, values, SQLiteDatabase.CONFLICT_IGNORE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        val remoteId = getOrCreatePlaylistRemoteId(playlistId)
        if (!remoteId.isNullOrBlank()) {
            songs.forEach { recordSyncOp("playlist_song", "$remoteId::${it.id}", "upsert") }
        }
    }

    fun removeFavorite(id: String) {
        db.delete("favorites", "id = ?", arrayOf(id))
        recordSyncOp("favorite", id, "delete")
    }

    fun isFavorite(id: String): Boolean {
        if (dbHelper == null) return false
        val cursor = db.query("favorites", arrayOf("id"), "id = ?", arrayOf(id), null, null, null)
        val exists = cursor.count > 0
        cursor.close()
        return exists
    }

    fun getAllFavorites(): List<Song> {
        val list = mutableListOf<Song>()
        if (dbHelper == null) return list
        val localCovers = getAllLocalCoverPaths()
        val cursor = db.query("favorites", null, null, null, null, null, "rowid DESC")
        if (cursor.moveToFirst()) {
            do {
                val id       = cursor.getString(cursor.getColumnIndexOrThrow("id"))
                val title    = cursor.getString(cursor.getColumnIndexOrThrow("title"))
                val artist   = cursor.getString(cursor.getColumnIndexOrThrow("artist"))
                val album    = cursor.getString(cursor.getColumnIndexOrThrow("album"))
                val duration = cursor.getInt(cursor.getColumnIndexOrThrow("duration"))
                val coverUrl = cursor.getString(cursor.getColumnIndexOrThrow("cover_url"))
                val offlineCover = localCovers[id]
                list.add(Song(id, title, artist, album, duration, offlineCover ?: coverUrl))
            } while (cursor.moveToNext())
        }
        cursor.close()
        return list
    }

    fun updateImportedSongIdAndCover(oldId: String, newId: String, newCoverUrl: String) {
        if (dbHelper == null) return
        val favValues = ContentValues().apply {
            put("id", newId)
            if (newCoverUrl.isNotBlank()) put("cover_url", newCoverUrl)
        }
        db.update("favorites", favValues, "id = ?", arrayOf(oldId))

        val plValues = ContentValues().apply {
            put("song_id", newId)
            if (newCoverUrl.isNotBlank()) put("cover_url", newCoverUrl)
        }
        db.update("playlist_songs", plValues, "song_id = ?", arrayOf(oldId))
    }

    /**
     * Upgrades the stored cover URL for a song across all local tables
     * (favorites, playlist_songs, recently_played, downloads) when played in high resolution.
     */
    fun updateSongCoverEverywhere(songId: String, newCoverUrl: String) {
        if (dbHelper == null || newCoverUrl.isBlank()) return
        try {
            val values = ContentValues().apply {
                put("cover_url", newCoverUrl)
            }
            db.update("favorites", values, "id = ?", arrayOf(songId))
            db.update("playlist_songs", values, "song_id = ?", arrayOf(songId))
            db.update("recently_played", values, "id = ?", arrayOf(songId))
            db.update("downloads", values, "id = ?", arrayOf(songId))
        } catch (e: Exception) {
            timber.log.Timber.e(e, "Failed to update song cover everywhere for $songId")
        }
    }

    // ─── Search History ───────────────────────────────────────────────────────

    fun addSearchHistory(query: String) {
        if (dbHelper == null || isPrivateSessionActive()) return
        val trimmed = query.trim()
        if (trimmed.isBlank()) return
        val values = ContentValues().apply {
            put("query", trimmed)
            put("timestamp", System.currentTimeMillis())
        }
        db.insertWithOnConflict("search_history", null, values, SQLiteDatabase.CONFLICT_REPLACE)
        // Prune to top 50 entries
        db.execSQL("""
            DELETE FROM search_history WHERE query NOT IN
            (SELECT query FROM search_history ORDER BY timestamp DESC LIMIT 5)
        """.trimIndent())
    }

    fun getSearchHistory(): List<String> {
        val list = mutableListOf<String>()
        if (dbHelper == null) return list
        val cursor = db.query("search_history", arrayOf("query"), null, null, null, null, "timestamp DESC", "5")
        if (cursor.moveToFirst()) {
            do {
                list.add(cursor.getString(0))
            } while (cursor.moveToNext())
        }
        cursor.close()
        return list
    }

    fun removeSearchHistory(query: String) {
        if (dbHelper == null) return
        db.delete("search_history", "query = ?", arrayOf(query.trim()))
    }

    fun clearSearchHistory() {
        if (dbHelper == null) return
        db.delete("search_history", null, null)
    }

    // ─── Lyrics Cache ─────────────────────────────────────────────────────────

    fun getCachedLyrics(songId: String): String? {
        if (dbHelper == null) return null
        val cursor = db.query(
            "lyrics_cache",
            arrayOf("lyrics_json"),
            "song_id = ?",
            arrayOf(songId),
            null,
            null,
            null
        )
        var json: String? = null
        if (cursor.moveToFirst()) {
            json = cursor.getString(0)
        }
        cursor.close()
        return json
    }

    fun saveCachedLyrics(
        songId: String,
        json: String,
        isSynced: Boolean,
        isWordLevel: Boolean,
        provider: String
    ) {
        if (dbHelper == null) return
        val values = ContentValues().apply {
            put("song_id", songId)
            put("lyrics_json", json)
            put("is_synced", if (isSynced) 1 else 0)
            put("is_word_level", if (isWordLevel) 1 else 0)
            put("provider", provider)
            put("cached_at", System.currentTimeMillis())
        }
        db.insertWithOnConflict("lyrics_cache", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    // ─── Schema ───────────────────────────────────────────────────────────────

    private class DatabaseHelper(context: Context) :
        SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL("""
                CREATE TABLE downloads (
                    id               TEXT PRIMARY KEY,
                    title            TEXT NOT NULL,
                    artist           TEXT NOT NULL,
                    album            TEXT NOT NULL DEFAULT '',
                    duration         INTEGER NOT NULL DEFAULT 0,
                    cover_url        TEXT NOT NULL,
                    local_path       TEXT NOT NULL,
                    cover_local_path TEXT NOT NULL
                )
            """.trimIndent())

            db.execSQL("""
                CREATE TABLE playlists (
                    id        INTEGER PRIMARY KEY AUTOINCREMENT,
                    name      TEXT NOT NULL,
                    logo_path TEXT,
                    remote_id TEXT
                )
            """.trimIndent())
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS idx_playlists_remote_id ON playlists(remote_id) WHERE remote_id IS NOT NULL")

            db.execSQL("""
                CREATE TABLE IF NOT EXISTS sync_outbox (
                    entity_type TEXT NOT NULL,
                    entity_id   TEXT NOT NULL,
                    op          TEXT NOT NULL,
                    payload     TEXT,
                    updated_at  INTEGER NOT NULL,
                    PRIMARY KEY (entity_type, entity_id)
                )
            """.trimIndent())

            db.execSQL("""
                CREATE TABLE playlist_songs (
                    playlist_id INTEGER NOT NULL,
                    song_id     TEXT NOT NULL,
                    title       TEXT NOT NULL,
                    artist      TEXT NOT NULL,
                    album       TEXT NOT NULL DEFAULT '',
                    duration    INTEGER NOT NULL DEFAULT 0,
                    cover_url   TEXT NOT NULL,
                    PRIMARY KEY (playlist_id, song_id)
                )
            """.trimIndent())

            db.execSQL("""
                CREATE TABLE favorites (
                    id       TEXT PRIMARY KEY,
                    title    TEXT NOT NULL,
                    artist   TEXT NOT NULL,
                    album    TEXT NOT NULL DEFAULT '',
                    duration INTEGER NOT NULL DEFAULT 0,
                    cover_url TEXT NOT NULL
                )
            """.trimIndent())

            db.execSQL("""
                CREATE TABLE recently_played (
                    id       TEXT PRIMARY KEY,
                    title    TEXT NOT NULL,
                    artist   TEXT NOT NULL,
                    album    TEXT NOT NULL DEFAULT '',
                    duration INTEGER NOT NULL DEFAULT 0,
                    cover_url TEXT NOT NULL,
                    played_at INTEGER NOT NULL
                )
            """.trimIndent())

            db.execSQL("""
                CREATE TABLE search_history (
                    query     TEXT PRIMARY KEY,
                    timestamp INTEGER NOT NULL
                )
            """.trimIndent())

            db.execSQL("""
                CREATE TABLE IF NOT EXISTS lyrics_cache (
                    song_id       TEXT PRIMARY KEY,
                    lyrics_json   TEXT NOT NULL,
                    is_synced     INTEGER NOT NULL DEFAULT 1,
                    is_word_level INTEGER NOT NULL DEFAULT 0,
                    provider      TEXT NOT NULL,
                    cached_at     INTEGER NOT NULL
                )
            """.trimIndent())

            db.execSQL("""
                CREATE TABLE IF NOT EXISTS listening_log (
                    id          INTEGER PRIMARY KEY AUTOINCREMENT,
                    track_id    TEXT NOT NULL,
                    title       TEXT NOT NULL,
                    artist      TEXT NOT NULL,
                    thumbnail   TEXT NOT NULL DEFAULT '',
                    listened_ms INTEGER NOT NULL DEFAULT 0,
                    played_at   INTEGER NOT NULL
                )
            """.trimIndent())

            db.execSQL("""
                CREATE TABLE IF NOT EXISTS episode_progress (
                    episode_id  TEXT PRIMARY KEY,
                    position_ms INTEGER NOT NULL DEFAULT 0,
                    duration_ms INTEGER NOT NULL DEFAULT 0,
                    updated_at  INTEGER NOT NULL
                )
            """.trimIndent())

            db.execSQL("""
                CREATE TABLE IF NOT EXISTS followed_podcasts (
                    podcast_id  TEXT PRIMARY KEY,
                    title       TEXT NOT NULL,
                    author      TEXT NOT NULL DEFAULT '',
                    thumbnail   TEXT NOT NULL DEFAULT '',
                    followed_at INTEGER NOT NULL
                )
            """.trimIndent())
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
            // Migrate existing databases without dropping user data
            if (oldVersion < 5) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS search_history (
                        query     TEXT PRIMARY KEY,
                        timestamp INTEGER NOT NULL
                    )
                """.trimIndent())
            }
            if (oldVersion < 6) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS lyrics_cache (
                        song_id       TEXT PRIMARY KEY,
                        lyrics_json   TEXT NOT NULL,
                        is_synced     INTEGER NOT NULL DEFAULT 1,
                        is_word_level INTEGER NOT NULL DEFAULT 0,
                        provider      TEXT NOT NULL,
                        cached_at     INTEGER NOT NULL
                    )
                """.trimIndent())
            }
            if (oldVersion < 7) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS listening_log (
                        id          INTEGER PRIMARY KEY AUTOINCREMENT,
                        track_id    TEXT NOT NULL,
                        title       TEXT NOT NULL,
                        artist      TEXT NOT NULL,
                        thumbnail   TEXT NOT NULL DEFAULT '',
                        listened_ms INTEGER NOT NULL DEFAULT 0,
                        played_at   INTEGER NOT NULL
                    )
                """.trimIndent())
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS episode_progress (
                        episode_id  TEXT PRIMARY KEY,
                        position_ms INTEGER NOT NULL DEFAULT 0,
                        duration_ms INTEGER NOT NULL DEFAULT 0,
                        updated_at  INTEGER NOT NULL
                    )
                """.trimIndent())
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS followed_podcasts (
                        podcast_id  TEXT PRIMARY KEY,
                        title       TEXT NOT NULL,
                        author      TEXT NOT NULL DEFAULT '',
                        thumbnail   TEXT NOT NULL DEFAULT '',
                        followed_at INTEGER NOT NULL
                    )
                """.trimIndent())
            }
            if (oldVersion < 8) {
                runCatching { db.execSQL("ALTER TABLE playlists ADD COLUMN remote_id TEXT") }
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS idx_playlists_remote_id ON playlists(remote_id) WHERE remote_id IS NOT NULL")
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS sync_outbox (
                        entity_type TEXT NOT NULL,
                        entity_id   TEXT NOT NULL,
                        op          TEXT NOT NULL,
                        payload     TEXT,
                        updated_at  INTEGER NOT NULL,
                        PRIMARY KEY (entity_type, entity_id)
                    )
                """.trimIndent())
            }
        }
    }

    // ─── Listening Stats ──────────────────────────────────────────────────────

    fun recordListeningEvent(song: Song, listenedMs: Long) {
        if (dbHelper == null || isPrivateSessionActive() || listenedMs < 5_000L) return
        val values = ContentValues().apply {
            put("track_id", song.id)
            put("title", song.title)
            put("artist", song.artist.ifBlank { "Unknown Artist" })
            put("thumbnail", song.coverUrl)
            put("listened_ms", listenedMs.coerceAtLeast(0L))
            put("played_at", System.currentTimeMillis())
        }
        db.insert("listening_log", null, values)
    }

    fun getMonthlyListeningStats(): MonthlyListeningStats {
        if (dbHelper == null) {
            return MonthlyListeningStats(0L, 0, null, 0, emptyList())
        }
        val cal = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.DAY_OF_MONTH, 1)
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val monthStartMs = cal.timeInMillis

        var totalMs = 0L
        var playCount = 0
        val artistAgg = mutableMapOf<String, Triple<Int, Long, String>>()
        val artistDisplayNames = mutableMapOf<String, String>()

        val cursor = db.query(
            "listening_log",
            arrayOf("artist", "thumbnail", "listened_ms"),
            "played_at >= ?",
            arrayOf(monthStartMs.toString()),
            null,
            null,
            null
        )
        if (cursor.moveToFirst()) {
            do {
                val rawArtist = cursor.getString(0)?.trim().orEmpty()
                val primaryArtist = rawArtist.split(",", "&").firstOrNull()?.trim().orEmpty()
                val thumb = cursor.getString(1) ?: ""
                val ms = cursor.getLong(2).coerceAtLeast(0L)
                totalMs += ms
                playCount += 1

                if (primaryArtist.isBlank() ||
                    primaryArtist.equals("Unknown", ignoreCase = true) ||
                    primaryArtist.equals("Unknown Artist", ignoreCase = true)
                ) {
                    continue
                }

                val key = primaryArtist.lowercase()
                artistDisplayNames.putIfAbsent(key, primaryArtist)
                val existing = artistAgg[key]
                val nextCount = (existing?.first ?: 0) + 1
                val nextMs = (existing?.second ?: 0L) + ms
                val nextThumb = existing?.third?.takeIf { it.isNotBlank() } ?: thumb
                artistAgg[key] = Triple(nextCount, nextMs, nextThumb)
            } while (cursor.moveToNext())
        }
        cursor.close()

        val topArtists = artistAgg.entries
            .sortedWith(
                compareByDescending<Map.Entry<String, Triple<Int, Long, String>>> { it.value.second }
                    .thenByDescending { it.value.first }
            )
            .take(8)
            .map { (key, stats) ->
                TopArtistStat(
                    artist = artistDisplayNames[key] ?: key,
                    thumbnail = stats.third,
                    playCount = stats.first,
                    totalMs = stats.second
                )
            }

        // Compute consecutive-day streak up to today/yesterday
        val dayCursor = db.rawQuery(
            "SELECT DISTINCT date(played_at / 1000, 'unixepoch', 'localtime') AS d FROM listening_log ORDER BY d DESC",
            null
        )
        val dates = mutableListOf<String>()
        if (dayCursor.moveToFirst()) {
            do {
                dayCursor.getString(0)?.let { dates.add(it) }
            } while (dayCursor.moveToNext())
        }
        dayCursor.close()

        val streakDays = computeStreakDays(dates)
        return MonthlyListeningStats(
            totalListenedMs = totalMs,
            playCount = playCount,
            topArtist = topArtists.firstOrNull()?.artist,
            streakDays = streakDays,
            topArtists = topArtists
        )
    }

    internal fun computeStreakDays(sortedDescIsoDates: List<String>): Int {
        if (sortedDescIsoDates.isEmpty()) return 0
        val fmt = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
        val todayCal = java.util.Calendar.getInstance()
        val todayStr = fmt.format(todayCal.time)
        todayCal.add(java.util.Calendar.DAY_OF_YEAR, -1)
        val yesterdayStr = fmt.format(todayCal.time)

        val startStr = when {
            sortedDescIsoDates.first() == todayStr -> todayStr
            sortedDescIsoDates.first() == yesterdayStr -> yesterdayStr
            else -> return 0
        }

        val checkCal = java.util.Calendar.getInstance().apply {
            time = fmt.parse(startStr) ?: return 0
        }
        var streak = 0
        val dateSet = sortedDescIsoDates.toHashSet()
        while (dateSet.contains(fmt.format(checkCal.time))) {
            streak++
            checkCal.add(java.util.Calendar.DAY_OF_YEAR, -1)
        }
        return streak
    }

    // ─── Podcast Progress & Followed Shows ────────────────────────────────────

    fun saveEpisodeProgress(episodeId: String, positionMs: Long, durationMs: Long) {
        if (dbHelper == null) return
        val values = ContentValues().apply {
            put("episode_id", episodeId)
            put("position_ms", positionMs.coerceAtLeast(0L))
            put("duration_ms", durationMs.coerceAtLeast(0L))
            put("updated_at", System.currentTimeMillis())
        }
        db.insertWithOnConflict("episode_progress", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun getEpisodeProgress(episodeId: String): EpisodeProgress? {
        if (dbHelper == null) return null
        val cursor = db.query(
            "episode_progress",
            arrayOf("position_ms", "duration_ms"),
            "episode_id = ?",
            arrayOf(episodeId),
            null,
            null,
            null
        )
        val result = if (cursor.moveToFirst()) {
            EpisodeProgress(
                episodeId = episodeId,
                positionMs = cursor.getLong(0),
                durationMs = cursor.getLong(1)
            )
        } else null
        cursor.close()
        return result
    }

    fun followPodcast(podcastId: String, title: String, author: String, thumbnail: String) {
        if (dbHelper == null) return
        val values = ContentValues().apply {
            put("podcast_id", podcastId)
            put("title", title)
            put("author", author)
            put("thumbnail", thumbnail)
            put("followed_at", System.currentTimeMillis())
        }
        db.insertWithOnConflict("followed_podcasts", null, values, SQLiteDatabase.CONFLICT_REPLACE)
        recordSyncOp("podcast", podcastId, "upsert")
    }

    fun unfollowPodcast(podcastId: String) {
        if (dbHelper == null) return
        db.delete("followed_podcasts", "podcast_id = ?", arrayOf(podcastId))
        recordSyncOp("podcast", podcastId, "delete")
    }

    fun isPodcastFollowed(podcastId: String): Boolean {
        if (dbHelper == null) return false
        val cursor = db.rawQuery(
            "SELECT 1 FROM followed_podcasts WHERE podcast_id = ? LIMIT 1",
            arrayOf(podcastId)
        )
        val exists = cursor.moveToFirst()
        cursor.close()
        return exists
    }

    fun getFollowedPodcasts(): List<FollowedPodcast> {
        val list = mutableListOf<FollowedPodcast>()
        if (dbHelper == null) return list
        val cursor = db.query("followed_podcasts", null, null, null, null, null, "followed_at DESC")
        if (cursor.moveToFirst()) {
            do {
                list.add(
                    FollowedPodcast(
                        id = cursor.getString(cursor.getColumnIndexOrThrow("podcast_id")),
                        title = cursor.getString(cursor.getColumnIndexOrThrow("title")),
                        author = cursor.getString(cursor.getColumnIndexOrThrow("author")),
                        thumbnail = cursor.getString(cursor.getColumnIndexOrThrow("thumbnail"))
                    )
                )
            } while (cursor.moveToNext())
        }
        cursor.close()
        return list
    }

    // ─── Cloud Sync Helpers (v8) ──────────────────────────────────────────────

    fun getPlaylistRemoteId(localId: Long): String? {
        if (dbHelper == null) return null
        return runCatching {
            db.query("playlists", arrayOf("remote_id"), "id = ?", arrayOf(localId.toString()), null, null, null).use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
    }

    fun getOrCreatePlaylistRemoteId(localId: Long): String? {
        if (dbHelper == null) return null
        getPlaylistRemoteId(localId)?.takeIf { it.isNotBlank() }?.let { return it }
        val newUuid = java.util.UUID.randomUUID().toString()
        val values = ContentValues().apply { put("remote_id", newUuid) }
        val updated = runCatching { db.update("playlists", values, "id = ?", arrayOf(localId.toString())) }.getOrDefault(0)
        return if (updated > 0) newUuid else null
    }

    fun getLocalPlaylistIdByRemoteId(remoteId: String): Long? {
        if (dbHelper == null) return null
        return runCatching {
            db.query("playlists", arrayOf("id"), "remote_id = ?", arrayOf(remoteId), null, null, null).use { c ->
                if (c.moveToFirst()) c.getLong(0) else null
            }
        }.getOrNull()
    }

    fun getFavoriteById(songId: String): Song? {
        if (dbHelper == null) return null
        return db.query("favorites", null, "id = ?", arrayOf(songId), null, null, null).use { c ->
            if (c.moveToFirst()) {
                Song(
                    id = c.getString(c.getColumnIndexOrThrow("id")),
                    title = c.getString(c.getColumnIndexOrThrow("title")),
                    artist = c.getString(c.getColumnIndexOrThrow("artist")),
                    album = c.getString(c.getColumnIndexOrThrow("album")),
                    duration = c.getInt(c.getColumnIndexOrThrow("duration")),
                    coverUrl = c.getString(c.getColumnIndexOrThrow("cover_url"))
                )
            } else null
        }
    }

    fun getPlaylistSongForSync(playlistLocalId: Long, songId: String): Song? {
        if (dbHelper == null) return null
        return db.query(
            "playlist_songs", null, "playlist_id = ? AND song_id = ?",
            arrayOf(playlistLocalId.toString(), songId), null, null, null
        ).use { c ->
            if (c.moveToFirst()) {
                Song(
                    id = c.getString(c.getColumnIndexOrThrow("song_id")),
                    title = c.getString(c.getColumnIndexOrThrow("title")),
                    artist = c.getString(c.getColumnIndexOrThrow("artist")),
                    album = c.getString(c.getColumnIndexOrThrow("album")),
                    duration = c.getInt(c.getColumnIndexOrThrow("duration")),
                    coverUrl = c.getString(c.getColumnIndexOrThrow("cover_url"))
                )
            } else null
        }
    }

    fun getPlaylistForSync(remoteId: String): Triple<String, String, String?>? {
        if (dbHelper == null) return null
        return db.query("playlists", arrayOf("remote_id", "name", "logo_path"), "remote_id = ?", arrayOf(remoteId), null, null, null).use { c ->
            if (c.moveToFirst()) Triple(c.getString(0), c.getString(1), c.getString(2)) else null
        }
    }

    fun getFollowedPodcastById(podcastId: String): FollowedPodcast? {
        if (dbHelper == null) return null
        return db.query("followed_podcasts", null, "podcast_id = ?", arrayOf(podcastId), null, null, null).use { c ->
            if (c.moveToFirst()) {
                FollowedPodcast(
                    id = c.getString(c.getColumnIndexOrThrow("podcast_id")),
                    title = c.getString(c.getColumnIndexOrThrow("title")),
                    author = c.getString(c.getColumnIndexOrThrow("author")),
                    thumbnail = c.getString(c.getColumnIndexOrThrow("thumbnail"))
                )
            } else null
        }
    }

    fun getRecentlyPlayedForSync(): List<Pair<Song, Long>> {
        val list = mutableListOf<Pair<Song, Long>>()
        if (dbHelper == null) return list
        db.query("recently_played", null, null, null, null, null, "played_at DESC", "20").use { c ->
            while (c.moveToNext()) {
                val song = Song(
                    id = c.getString(c.getColumnIndexOrThrow("id")),
                    title = c.getString(c.getColumnIndexOrThrow("title")),
                    artist = c.getString(c.getColumnIndexOrThrow("artist")),
                    album = c.getString(c.getColumnIndexOrThrow("album")),
                    duration = c.getInt(c.getColumnIndexOrThrow("duration")),
                    coverUrl = c.getString(c.getColumnIndexOrThrow("cover_url"))
                )
                list.add(song to c.getLong(c.getColumnIndexOrThrow("played_at")))
            }
        }
        return list
    }

    fun enqueueAllLocalForSync() {
        if (dbHelper == null) return
        val now = System.currentTimeMillis()
        db.beginTransaction()
        try {
            fun putOp(type: String, id: String) {
                val v = ContentValues().apply {
                    put("entity_type", type)
                    put("entity_id", id)
                    put("op", "upsert")
                    put("updated_at", now)
                }
                db.insertWithOnConflict("sync_outbox", null, v, SQLiteDatabase.CONFLICT_REPLACE)
            }
            putOp("profile", "singleton")
            putOp("prefs", "singleton")

            db.query("favorites", arrayOf("id"), null, null, null, null, null).use { c ->
                while (c.moveToNext()) putOp("favorite", c.getString(0))
            }
            val plPairs = mutableListOf<Pair<Long, String>>()
            db.query("playlists", arrayOf("id", "remote_id"), null, null, null, null, null).use { c ->
                while (c.moveToNext()) {
                    val localId = c.getLong(0)
                    val remoteId = c.getString(1)?.takeIf { it.isNotBlank() } ?: java.util.UUID.randomUUID().toString().also { uuid ->
                        val pv = ContentValues().apply { put("remote_id", uuid) }
                        db.update("playlists", pv, "id = ?", arrayOf(localId.toString()))
                    }
                    plPairs.add(localId to remoteId)
                    putOp("playlist", remoteId)
                }
            }
            plPairs.forEach { (localId, remoteId) ->
                db.query("playlist_songs", arrayOf("song_id"), "playlist_id = ?", arrayOf(localId.toString()), null, null, null).use { c ->
                    while (c.moveToNext()) putOp("playlist_song", "$remoteId::${c.getString(0)}")
                }
            }
            db.query("followed_podcasts", arrayOf("podcast_id"), null, null, null, null, null).use { c ->
                while (c.moveToNext()) putOp("podcast", c.getString(0))
            }
            db.query("recently_played", arrayOf("id"), null, null, null, null, "played_at DESC", "20").use { c ->
                while (c.moveToNext()) putOp("recent", c.getString(0))
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun getSyncOutboxEntries(limit: Int = 200): List<SyncOutboxEntry> {
        val list = mutableListOf<SyncOutboxEntry>()
        if (dbHelper == null) return list
        db.query("sync_outbox", null, null, null, null, null, "updated_at ASC", limit.toString()).use { c ->
            while (c.moveToNext()) {
                list.add(
                    SyncOutboxEntry(
                        entityType = c.getString(c.getColumnIndexOrThrow("entity_type")),
                        entityId = c.getString(c.getColumnIndexOrThrow("entity_id")),
                        op = c.getString(c.getColumnIndexOrThrow("op")),
                        payload = c.getString(c.getColumnIndexOrThrow("payload")),
                        updatedAt = c.getLong(c.getColumnIndexOrThrow("updated_at"))
                    )
                )
            }
        }
        return list
    }

    fun deleteOutboxEntries(entries: List<SyncOutboxEntry>) {
        if (dbHelper == null || entries.isEmpty()) return
        db.beginTransaction()
        try {
            entries.forEach { e ->
                db.delete(
                    "sync_outbox",
                    "entity_type = ? AND entity_id = ? AND updated_at <= ?",
                    arrayOf(e.entityType, e.entityId, e.updatedAt.toString())
                )
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun clearSyncOutbox() {
        if (dbHelper == null) return
        runCatching { db.delete("sync_outbox", null, null) }
    }

    fun enqueueProfileSync() = recordSyncOp("profile", "singleton", "upsert")
    fun enqueuePrefsSync() = recordSyncOp("prefs", "singleton", "upsert")

    fun runRemoteSyncTransaction(block: (SQLiteDatabase) -> Unit) {
        if (dbHelper == null) return
        isApplyingRemoteSync = true
        db.beginTransaction()
        try {
            block(db)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
            isApplyingRemoteSync = false
        }
    }

    /**
     * During first guest -> existing account sign-in, if a local guest playlist
     * matches a cloud playlist's name (case-insensitive), adopt the cloud UUID so
     * both merge into a single playlist instead of creating duplicates.
     */
    fun remapLocalPlaylistRemoteIdByName(name: String, targetRemoteId: String): Boolean {
        if (dbHelper == null || name.isBlank() || targetRemoteId.isBlank()) return false
        val normalized = name.trim().lowercase()
        var remapped = false
        db.beginTransaction()
        try {
            // Skip if targetRemoteId is already bound to a local playlist
            val alreadyBound = db.query(
                "playlists", arrayOf("id"), "remote_id = ?", arrayOf(targetRemoteId), null, null, null
            ).use { it.moveToFirst() }
            if (alreadyBound) {
                db.setTransactionSuccessful()
                return false
            }

            val matchId = db.query(
                "playlists", arrayOf("id", "name"), null, null, null, null, null
            ).use { c ->
                var found: Long? = null
                while (c.moveToNext()) {
                    if (c.getString(1)?.trim()?.lowercase() == normalized) {
                        found = c.getLong(0)
                        break
                    }
                }
                found
            }
            if (matchId != null) {
                val cv = ContentValues().apply { put("remote_id", targetRemoteId) }
                db.update("playlists", cv, "id = ?", arrayOf(matchId.toString()))
                remapped = true
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return remapped
    }

    fun clearSyncedUserLibraryData() {
        if (dbHelper == null) return
        db.beginTransaction()
        try {
            db.delete("favorites", null, null)
            db.delete("playlist_songs", null, null)
            db.delete("playlists", null, null)
            db.delete("followed_podcasts", null, null)
            db.delete("recently_played", null, null)
            db.delete("listening_log", null, null)
            db.delete("search_history", null, null)
            db.delete("episode_progress", null, null)
            db.delete("sync_outbox", null, null)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }
}
