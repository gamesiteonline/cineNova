package cine

data class PublicFilm(val id:String, val name:String, val meta:String, val poster:String?, val link:String)

object MovieBox {
    const val origin = "https://moviebox.ac"
    private val anchor = Regex("""href="(/play/[a-zA-Z0-9_-]+\?id=([0-9]{1,22}))(?:&amp;[^"]*)?"[^>]*>([^<]{1,300})</a>""")
    private val info = Regex("""<span[^>]*>([^<]{1,50})</span>""")
    private val image = Regex("""src="(https://pbcdnw\.aoneroom\.com/image/[a-zA-Z0-9/_.-]+)(?:\?[^"]*)?"""")
    fun read(html:String):List<PublicFilm> =
        html.splitToSequence("<article ").drop(1).mapNotNull { part ->
            val card = part.substringBefore("</article>")
            val (path,id,name) = anchor.find(card)?.destructured ?: return@mapNotNull null
            val meta = info.findAll(card.substringAfter("result-meta","").substringBefore("</div>"))
                .take(3).joinToString("  ·  ") { it.groupValues[1] }
            PublicFilm(id,name,meta,image.find(card)?.groupValues?.get(1),origin+path)
        }.distinctBy { it.id }.take(60).toList()
}
