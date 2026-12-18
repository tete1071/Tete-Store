package com.example.data.tv

data class TvChannel(
    val id: String,
    val name: String,
    val category: String,
    val streamUrl: String,
    val isCustom: Boolean = false,
    val isFavorite: Boolean = false
)
