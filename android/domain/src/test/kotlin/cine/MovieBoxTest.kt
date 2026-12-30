package cine
import org.junit.Assert.*
import org.junit.Test
class MovieBoxTest {
    @Test fun publicCards() {
        val card="""<article class="search-result-card"><a href="/play/example-abc?id=123&amp;page_from=search_detail">Example</a><div class="result-meta"><span>2025</span><span>Series</span></div></article>"""
        val item=MovieBox.read(card+card).single()
        assertEquals("https://moviebox.ac/play/example-abc?id=123",item.link)
        assertTrue(item.meta.contains("Series"))
        assertTrue(MovieBox.read(card.replace("/play/","https://other.example/play/")).isEmpty())
        assertTrue(MovieBox.read("No results").isEmpty())
        System.getenv("PUBLIC_SEARCH_SAMPLE")?.let { path ->
            val films=MovieBox.read(java.io.File(path).readText())
            assertTrue(films.any{it.name=="Avatar" && it.poster!=null})
            assertTrue(films.any{it.name.contains("Airbender")})
        }
    }
}
