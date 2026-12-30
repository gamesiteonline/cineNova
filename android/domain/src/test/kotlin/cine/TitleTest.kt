package cine

import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class TitleTest {
    private val title =
        Title(
            "a",
            "movie",
            "Fixture",
            year = 2024,
            genres = listOf("Drama"),
            cast = listOf("Test Actor"),
        )

    @Test
    fun search() {
        for (s in listOf("  actOR", "2024", "Drama", "fixt")) assertTrue(title.matches(s))
    }

    @Test
    fun defaults() {
        val item = Json.decodeFromString<Title>("""{"id":"a","title":"t","type":"movie"}""")
        assertFalse(item.stream)
        assertTrue(item.downloads.isEmpty())
    }

    @Test
    fun progress() {
        assertFalse(completed(0, 0))
        assertFalse(completed(940, 1000))
        assertTrue(completed(950, 1000))
    }

    @Test
    fun recommendations() {
        assertTrue(title.score(listOf(title), "en") > title.score(emptyList(), "en"))
    }

    @Test
    fun handles() {
        assertTrue(usernameValid("user_1"))
        for (s in listOf("x", "x/xx", "a.b", "Xyz", "123")) assertFalse(usernameValid(s))
    }
}
