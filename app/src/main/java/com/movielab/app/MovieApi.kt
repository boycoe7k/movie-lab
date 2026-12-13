package com.movielab.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

object MovieApi {
    private const val BASE = "https://api.omegatech.app"

    suspend fun home(): List<Movie> = requestMovies(
        "$BASE/api/movie/MovieBox-pro-4?action=home&mode=auto"
    )

    suspend fun search(query: String, page: Int = 1): List<Movie> {
        val q = URLEncoder.encode(query.trim(), "UTF-8")
        return requestMovies("$BASE/api/movie/MovieBox-pro?action=search&keyword=$q&page=$page")
    }

    private suspend fun requestMovies(address: String): List<Movie> = withContext(Dispatchers.IO) {
        val connection = (URL(address).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15000
            readTimeout = 20000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "MovieLab-Android/1.0")
        }
        try {
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream.bufferedReader().use { it.readText() }
            if (code !in 200..299) throw IllegalStateException("Request failed ($code)")
            val root = JSONObject(body)
            extractMovies(root)
        } finally {
            connection.disconnect()
        }
    }

    private fun extractMovies(root: JSONObject): List<Movie> {
        val found = LinkedHashMap<String, Movie>()
        fun visit(value: Any?, depth: Int) {
            if (depth > 12 || found.size >= 100) return
            when (value) {
                is JSONObject -> {
                    val title = value.optString("title").ifBlank {
                        value.optString("subjectName").ifBlank { value.optString("name") }
                    }
                    val id = value.optString("subjectId").ifBlank {
                        value.optString("id").ifBlank { value.optString("mid") }
                    }
                    if (title.isNotBlank() && id.isNotBlank()) {
                        val cover = imageValue(value.opt("cover"))
                            .ifBlank { imageValue(value.opt("poster")) }
                            .ifBlank { value.optString("thumbnail") }
                            .ifBlank { value.optString("image") }
                        val typeValue = value.optInt("subjectType", 1)
                        found.putIfAbsent(id, Movie(
                            id = id,
                            title = title,
                            poster = cover,
                            year = value.optString("releaseDate").ifBlank { value.optString("year") },
                            rating = value.optString("imdbRatingValue").ifBlank { value.optString("score") },
                            detailPath = value.optString("detailPath").ifBlank { value.optString("path") },
                            type = if (typeValue == 2) "Series" else "Movie",
                            genres = genreValue(value)
                        ))
                    }
                    val keys = value.keys()
                    while (keys.hasNext()) visit(value.opt(keys.next()), depth + 1)
                }
                is JSONArray -> for (i in 0 until value.length()) visit(value.opt(i), depth + 1)
            }
        }
        visit(root, 0)
        return found.values.toList()
    }

    private fun genreValue(value: JSONObject): String {
        val raw = value.opt("genre") ?: value.opt("genres") ?: value.opt("category") ?: value.opt("tags")
        return when (raw) {
            is String -> raw
            is JSONArray -> (0 until raw.length()).mapNotNull { i ->
                val item = raw.opt(i)
                when (item) { is String -> item; is JSONObject -> item.optString("name").ifBlank { item.optString("title") }; else -> null }
            }.joinToString(", ")
            else -> ""
        }
    }

    private fun imageValue(value: Any?): String = when (value) {
        is String -> value
        is JSONObject -> value.optString("url").ifBlank { value.optString("normal") }
        else -> ""
    }
}
