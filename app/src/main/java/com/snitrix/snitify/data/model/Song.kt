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
    val coverUrl: String
) {
    val isLocal: Boolean
        get() = id.startsWith("content://") || id.startsWith("file://") || id.startsWith("local_") || id.startsWith("/")

    /** Returns a Coil-loadable model: local file, content URI, HTTP URL, or defaultthumbnail fallback */
    val finalCover: Any
        get() = when {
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
                            R.drawable.defaultthumbnail
                        }
                    }
                    else -> coverUrl
                }
            }
            id.startsWith("content://") || id.startsWith("file://") -> android.net.Uri.parse(id)
            id.startsWith("/") -> java.io.File(id)
            id.length == 11 && id.all { it.isLetterOrDigit() || it == '_' || it == '-' } -> {
                getYouTubeLowResThumbnail(id)
            }
            else -> R.drawable.defaultthumbnail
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
