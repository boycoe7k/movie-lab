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


data class CastMember(
    val name: String,
    val role: String = "",
    val avatar: String = ""
)

data class SeasonInfo(
    val number: Int,
    val episodeCount: Int
)

data class MovieDetails(
    val title: String,
    val description: String = "",
    val year: String = "",
    val rating: String = "",
    val genres: String = "",
    val backdrop: String = "",
    val cast: List<CastMember> = emptyList(),
    val seasons: List<SeasonInfo> = emptyList(),
    val dubs: List<String> = listOf("Original Audio"),
    val trailerUrl: String = ""
)
