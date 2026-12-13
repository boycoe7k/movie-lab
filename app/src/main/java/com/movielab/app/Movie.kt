package com.movielab.app

data class Movie(
    val id: String,
    val title: String,
    val poster: String = "",
    val year: String = "",
    val rating: String = "",
    val detailPath: String = "",
    val type: String = "Movie",
    val genres: String = ""
)
