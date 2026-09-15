package com.snitrix.snitify.utils

/**
 * Transforms low-res thumbnail URLs (from YouTube Music API / Google UserContent)
 * into high-resolution (1080x1080 / 544x544) crisp album art.
 */
fun String.toHighResThumbnail(size: Int = 1080): String {
    if (this.isBlank()) return this

    // Handle Google User Content URLs (lh3.googleusercontent.com, yt3.googleusercontent.com, etc.)
    // YouTube Music returns low-res params like =w60-h60-l90-rj, =w120-h120-l90-rj, =s120, etc.
    if (this.contains("googleusercontent.com")) {
        val base = this.substringBefore("=w").substringBefore("=s")
        return "$base=w$size-h$size-p-l90-rj"
    }

    // Handle yt3.ggpht.com URLs
    if (this.contains("ggpht.com")) {
        val base = this.substringBefore("=s").substringBefore("=w")
        return "$base=s$size-c"
    }

    // Handle YouTube Video Thumbnails (img.youtube.com / i.ytimg.com)
    // Replace hqdefault.jpg, mqdefault.jpg, default.jpg, sddefault.jpg with maxresdefault.jpg
    if (this.contains("youtube.com/vi/") || this.contains("ytimg.com/vi/")) {
        return this
            .replace("/hqdefault.jpg", "/maxresdefault.jpg")
            .replace("/mqdefault.jpg", "/maxresdefault.jpg")
            .replace("/default.jpg", "/maxresdefault.jpg")
            .replace("/sddefault.jpg", "/maxresdefault.jpg")
    }

    return this
}

/**
 * Returns a high-res YouTube video thumbnail URL for an 11-character video ID.
 */
fun getYouTubeHighResThumbnail(videoId: String): String {
    return "https://i.ytimg.com/vi/$videoId/maxresdefault.jpg"
}

/**
 * Transforms thumbnail URLs into bandwidth-friendly low-resolution (226x226) format
 * for fast searches, lightweight playlist imports, and list scrolling.
 */
fun String.toLowResThumbnail(size: Int = 226): String {
    if (this.isBlank()) return this

    if (this.contains("googleusercontent.com")) {
        val base = this.substringBefore("=w").substringBefore("=s")
        return "$base=w$size-h$size-l90-rj"
    }

    if (this.contains("ggpht.com")) {
        val base = this.substringBefore("=s").substringBefore("=w")
        return "$base=s$size-c"
    }

    if (this.contains("youtube.com/vi/") || this.contains("ytimg.com/vi/")) {
        return this
            .replace("/maxresdefault.jpg", "/hqdefault.jpg")
            .replace("/sddefault.jpg", "/hqdefault.jpg")
    }

    return this
}

/**
 * Returns a low-res YouTube video thumbnail URL for search lists and feeds.
 */
fun getYouTubeLowResThumbnail(videoId: String): String {
    return "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
}
