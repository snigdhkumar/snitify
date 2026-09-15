package com.snitrix.snitify.data.model

data class HomeShelf(
    val title: String,
    val subtitle: String? = null,
    val songs: List<Song>
)
