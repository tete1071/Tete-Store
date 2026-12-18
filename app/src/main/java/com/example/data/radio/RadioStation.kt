package com.example.data.radio

data class RadioStation(
    val id: String,
    val name: String,
    val category: String,
    val country: String,
    val genre: String,
    val streamUrl: String,
    val isCustom: Boolean = false,
    val isFavorite: Boolean = false
)
