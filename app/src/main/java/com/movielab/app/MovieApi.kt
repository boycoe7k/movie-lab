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


    suspend fun details(movie: Movie): MovieDetails = withContext(Dispatchers.IO) {
        val id = URLEncoder.encode(movie.id, "UTF-8")
        val path = URLEncoder.encode(movie.detailPath, "UTF-8")
        val address = if (movie.detailPath.isNotBlank()) {
            "https://movie-lab.zone.id/api-metadata/detail?detailPath=$path"
        } else {
            "https://movie-lab.zone.id/api-metadata/detail?subjectId=$id&detailPath="
        }
        val connection = (URL(address).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15000
            readTimeout = 20000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "MovieLab-Android/2.2")
        }
        try {
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream.bufferedReader().use { it.readText() }
            if (code !in 200..299) throw IllegalStateException("Details request failed ($code)")
            parseDetails(JSONObject(body), movie)
        } finally {
            connection.disconnect()
        }
    }

    private fun parseDetails(root: JSONObject, original: Movie): MovieDetails {
        val data = root.optJSONObject("data") ?: root
        val subject = data.optJSONObject("subject")
            ?: data.optJSONObject("subjectDetail")
            ?: data.optJSONObject("detail")
            ?: data.optJSONObject("info")
            ?: data.optJSONObject("data")
            ?: data
        fun text(obj: JSONObject, vararg keys: String): String {
            for (key in keys) {
                val value = obj.opt(key)
                if (value is String && value.isNotBlank() && value != "null") return value
                if (value is Number && value.toString().isNotBlank()) return value.toString()
            }
            return ""
        }
        val description = text(subject, "description", "introduction", "synopsis", "content", "summary", "desc")
        val title = text(subject, "title", "name", "subjectName").ifBlank { original.title }
        val rating = text(subject, "imdbRatingValue", "imdbRating", "rating", "score").ifBlank { original.rating }
        val year = text(subject, "releaseDate", "release_date", "year", "publish_date").ifBlank { original.year }
        val genres = genreValue(subject).ifBlank { original.genres }

        val castArray = data.optJSONArray("stars")
            ?: subject.optJSONArray("staffList")
            ?: data.optJSONArray("staffList")
            ?: subject.optJSONArray("stars")
            ?: subject.optJSONArray("actors")
            ?: data.optJSONObject("resource")?.optJSONArray("staffList")
        val cast = mutableListOf<CastMember>()
        if (castArray != null) {
            for (i in 0 until castArray.length()) {
                val person = castArray.optJSONObject(i) ?: continue
                val avatar = imageValue(person.opt("avatar"))
                    .ifBlank { text(person, "avatarUrl", "photo", "image") }
                cast += CastMember(
                    name = text(person, "name", "enName", "staffName").ifBlank { "Cast member" },
                    role = text(person, "character", "role"),
                    avatar = avatar
                )
            }
        }

        val seasonArray = data.optJSONObject("resource")?.optJSONArray("seasons")
            ?: subject.optJSONObject("resource")?.optJSONArray("seasons")
            ?: subject.optJSONArray("seasons")
            ?: data.optJSONArray("seasons")
        val seasons = mutableListOf<SeasonInfo>()
        if (seasonArray != null) {
            for (i in 0 until seasonArray.length()) {
                val item = seasonArray.optJSONObject(i) ?: continue
                val seasonNumber = item.optInt("seasonNumber", item.optInt("se", i + 1))
                val episodes = item.optJSONArray("episodes")
                val count = item.optInt("episodeCount",
                    item.optInt("maxEp", episodes?.length() ?: item.optInt("totalEpisodes", 0)))
                seasons += SeasonInfo(seasonNumber.coerceAtLeast(1), count.coerceAtLeast(0))
            }
        } else {
            val episodes = subject.optJSONArray("episodes")
            if (episodes != null && episodes.length() > 0) {
                val counts = linkedMapOf<Int, Int>()
                for (i in 0 until episodes.length()) {
                    val ep = episodes.optJSONObject(i) ?: continue
                    val sn = ep.optInt("seasonNumber", ep.optInt("season", 1)).coerceAtLeast(1)
                    counts[sn] = (counts[sn] ?: 0) + 1
                }
                counts.forEach { (sn, count) -> seasons += SeasonInfo(sn, count) }
            } else {
                val totalSeasons = subject.optInt("totalSeasons", 0)
                val totalEpisodes = subject.optInt("totalEpisodes", subject.optInt("episodeCount", 0))
                if (totalSeasons > 0) {
                    for (sn in 1..totalSeasons) seasons += SeasonInfo(sn, totalEpisodes)
                }
            }
        }

        val dubArray = subject.optJSONArray("dubs")
            ?: data.optJSONArray("dubs")
            ?: data.optJSONObject("resource")?.optJSONArray("dubs")
        val dubs = mutableListOf<String>()
        if (dubArray != null) {
            for (i in 0 until dubArray.length()) {
                val item = dubArray.opt(i)
                val label = when (item) {
                    is String -> item
                    is JSONObject -> text(item, "language", "name", "label", "title", "lang")
                    else -> ""
                }
                if (label.isNotBlank() && !dubs.contains(label)) dubs += label
            }
        }
        if (dubs.isEmpty()) dubs += "Original Audio"

        val trailer = subject.optJSONObject("trailer")?.optJSONObject("videoAddress")?.let {
            text(it, "url")
        }.orEmpty().ifBlank {
            subject.optJSONObject("trailer")?.let { text(it, "url") }
                ?: text(subject, "trailerUrl")
        }
        val backdrop = imageValue(subject.opt("cover"))
            .ifBlank { imageValue(subject.opt("backdrop")) }
            .ifBlank { imageValue(subject.opt("horizontal_cover")) }
            .ifBlank { original.poster }

        return MovieDetails(
            title = title,
            description = description,
            year = year,
            rating = rating,
            genres = genres,
            backdrop = backdrop,
            cast = cast,
            seasons = seasons,
            dubs = dubs,
            trailerUrl = trailer
        )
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
