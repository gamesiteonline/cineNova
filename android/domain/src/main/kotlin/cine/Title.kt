package cine

import kotlinx.serialization.Serializable

@Serializable
data class Title(
    val id: String,
    val type: String,
    val title: String,
    val year: Int? = null,
    val rating: Double? = null,
    val poster: String? = null,
    val backdrop: String? = null,
    val original: String? = null,
    val overview: String = "",
    val runtime: Int? = null,
    val age: String? = null,
    val director: String? = null,
    val cast: List<String> = emptyList(),
    val audio: List<String> = emptyList(),
    val genres: List<String> = emptyList(),
    val categories: List<String> = emptyList(),
    val subtitles: List<String> = emptyList(),
    val aliases: List<String> = emptyList(),
    val country: String? = null,
    val date: String? = null,
    val popularity: Double = 0.0,
    val season: Int? = null,
    val episode: Int? = null,
    val seriesId: String? = null,
    val stream: Boolean = false,
    val downloads: List<Int> = emptyList(),
) {
    fun matches(query: String) =
        query.isBlank() ||
            (genres + cast + aliases + listOfNotNull(title, original, director, year?.toString()))
                .any { it.contains(query.trim(), true) }

    fun score(history: List<Title>, language: String): Double {
        val tags = history.flatMap { it.genres }.toSet()
        return genres.count { it in tags } * 3 +
            (if (language in audio) 2 else 0) +
            (rating ?: 0.0) / 10 +
            popularity.coerceIn(0.0, 100.0) / 100
    }
}

@Serializable data class Page(val items: List<Title>, val more: Boolean = false)

@Serializable
data class Session(
    val id: String,
    val url: String,
    val format: String,
    val expires: Long,
    val bytes: Long? = null,
    val sha256: String? = null,
    val offlineUntil: Long? = null,
    val quality: Int? = null,
    val audio: String? = null,
)

@Serializable
data class Config(
    val maintenance: Boolean = false,
    val announcement: String = "",
    val version: String = "1.0.0",
)

fun usernameValid(value: String) = Regex("[a-z][a-z0-9_]{2,23}").matches(value)

fun completed(position: Long, duration: Long) = duration > 0 && position >= duration * 0.95
