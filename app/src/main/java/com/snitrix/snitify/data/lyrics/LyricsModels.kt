package com.snitrix.snitify.data.lyrics

import kotlinx.serialization.Serializable

@Serializable
data class WordTimestamp(
    val text: String,
    val startMs: Long,
    val endMs: Long,
    val hasTrailingSpace: Boolean = true
)

@Serializable
data class LyricsEntry(
    val timeMs: Long,
    val text: String,
    val words: List<WordTimestamp>? = null,
    val isBackground: Boolean = false
) : Comparable<LyricsEntry> {
    override fun compareTo(other: LyricsEntry): Int = timeMs.compareTo(other.timeMs)
}

@Serializable
data class LyricsResult(
    val lines: List<LyricsEntry>,
    val isSynced: Boolean = true,
    val isWordLevel: Boolean = false,
    val providerName: String = ""
)

sealed interface LyricsUiState {
    data object Idle : LyricsUiState
    data object Loading : LyricsUiState
    data class Success(val result: LyricsResult) : LyricsUiState
    data class Error(val message: String) : LyricsUiState
}
