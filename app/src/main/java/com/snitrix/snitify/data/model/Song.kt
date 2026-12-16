package com.snitrix.snitify.data.model

import androidx.compose.runtime.Immutable
import com.snitrix.snitify.R
import com.snitrix.snitify.utils.getYouTubeHighResThumbnail
import com.snitrix.snitify.utils.getYouTubeLowResThumbnail
import com.snitrix.snitify.utils.toHighResThumbnail

@Immutable
data class Song(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val duration: Int, // in seconds
    val coverUrl: String,
    val dateAdded: Long = 0L, // timestamp in seconds
    val artistId: String? = null,
    val albumId: String? = null,
    val isEpisode: Boolean = false,
    val podcastId: String? = null
) {
    val isLocal: Boolean
        get() = id.startsWith("content://") || id.startsWith("file://") || id.startsWith("local_") || id.startsWith("/")

    /** Returns a Coil-loadable model: default music logo for local files, HTTP URL for online files, or null if unresolved */
    val finalCover: Any?
        get() = when {
            isLocal -> R.drawable.encore_icon_track_24
            coverUrl.isNotBlank() && coverUrl != "null" && coverUrl != "defaultthumbnail" -> {
                when {
                    coverUrl.startsWith("http://") || coverUrl.startsWith("https://") -> coverUrl
                    coverUrl.startsWith("content://") || coverUrl.startsWith("file://") -> android.net.Uri.parse(coverUrl)
                    coverUrl.startsWith("/") || coverUrl.contains(":") -> {
                        val file = java.io.File(coverUrl)
                        if (file.exists() && file.length() > 0) {
                            file
                        } else if (id.length == 11 && id.all { it.isLetterOrDigit() || it == '_' || it == '-' }) {
                            getYouTubeLowResThumbnail(id)
                        } else {
                            null
                        }
                    }
                    else -> coverUrl
                }
            }
            id.length == 11 && id.all { it.isLetterOrDigit() || it == '_' || it == '-' } -> {
                getYouTubeLowResThumbnail(id)
            }
            else -> null
        }

    /** Returns a new Song instance upgraded with 1080p high-resolution cover URL */
    fun withHighResCover(): Song {
        val highResUrl = when {
            coverUrl.isNotBlank() && coverUrl != "null" && coverUrl != "defaultthumbnail" -> {
                if (coverUrl.startsWith("http://") || coverUrl.startsWith("https://")) {
                    coverUrl.toHighResThumbnail(1080)
                } else {
                    coverUrl
                }
            }
            id.length == 11 && id.all { it.isLetterOrDigit() || it == '_' || it == '-' } -> {
                getYouTubeHighResThumbnail(id)
            }
            else -> coverUrl
        }
        return copy(coverUrl = highResUrl)
    }
}
