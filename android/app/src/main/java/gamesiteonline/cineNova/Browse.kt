@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package gamesiteonline.cineNova

import android.content.Intent
import androidx.activity.*
import androidx.activity.compose.*
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.pager.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cine.*
import coil3.compose.AsyncImage
import kotlinx.coroutines.*

@Composable
fun Explore(open: (Title) -> Unit) {
    val vm = LocalModel.current
    var query by rememberSaveable { mutableStateOf("") }
    var list by rememberSaveable { mutableStateOf(false) }
    val feed by vm.search.collectAsStateWithLifecycle()
    val owner by vm.data.user.collectAsStateWithLifecycle()
    val recent =
        LocalSettings.current["recent.$owner"].orEmpty().split("\n").filter { it.isNotBlank() }
    val all = l("All", "Zote")
    val filters = remember { mutableStateMapOf<String, String>() }
    var expanded by rememberSaveable { mutableStateOf(false) }
    val fields =
        mapOf<String, (Title) -> List<String>>(
            l("Type", "Aina") to { listOf(it.type) },
            l("Genre", "Kundi") to { it.genres },
            l("Year", "Mwaka") to { listOfNotNull(it.year?.toString()) },
            l("Country", "Nchi") to { listOfNotNull(it.country) },
            l("Language", "Lugha") to { it.audio },
            l("Download quality", "Ubora wa kupakua") to { it.downloads.map { q -> "${q}p" } },
            l("Rating", "Ukadiriaji") to
                { t ->
                    (5..9).filter { (t.rating ?: 0.0) >= it }.map { "$it+" }
                },
        )
    val sorts = listOf(l("Popularity", "Umaarufu"), l("Latest", "Mpya"), l("Rating", "Ukadiriaji"))
    var sort by rememberSaveable { mutableIntStateOf(0) }
    val results =
        feed.items
            .filter { t -> fields.all { (k, f) -> filters[k] == null || filters[k] in f(t) } }
            .sortedByDescending {
                when (sort) {
                    1 -> it.year?.toDouble()
                    2 -> it.rating
                    else -> it.popularity
                }
            }
    fun reload(more: Boolean = false) = vm.load(vm.search, "search", query, more)
    var external by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(query,external) { if (!external) reload() }
    Column {
        OutlinedTextField(
            query,
            { query = it.take(120) },
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            placeholder = {
                Text(l("Title, genre, year, actor…", "Jina, aina, mwaka, mwigizaji…"))
            },
            singleLine = true,
            shape = RoundedCornerShape(20.dp),
            leadingIcon = { Icon(Icons.Default.Search, null) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
            ),
            trailingIcon = {
                IconButton({ query = "" }) { Icon(Icons.Default.Close, l("Clear", "Futa")) }
            },
        )
        Row(Modifier.padding(horizontal=16.dp), horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            FilterChip(!external,{ external=false },{ Text("CineNova") })
            FilterChip(external,{ external=true },{ Text("MovieBox") })
        }
        if (external) {
            MovieSearch(query.trim())
            return@Column
        }
        Row {
            TextButton({ expanded = !expanded }) {
                Text(l("Filters", "Vichujio") + " (${filters.size})")
            }
            TextButton({ list = !list }) {
                Text(if (list) l("Grid", "Gridi") else l("List", "Orodha"))
            }
        }
        if (query.isEmpty() && recent.isNotEmpty()) Filters(recent, "") { query = it }
        if (expanded)
            Column(Modifier.heightIn(max = 200.dp).verticalScroll(rememberScrollState())) {
                Filters(sorts, sorts[sort]) { sort = sorts.indexOf(it) }
                fields.forEach { (k, f) ->
                    val options = feed.items.flatMap(f).distinct()
                    if (options.isNotEmpty()) {
                        Hint(k)
                        Filters(listOf(all) + options, filters[k] ?: all) {
                            if (it == all) filters.remove(k) else filters[k] = it
                        }
                    }
                }
            }
        LazyVerticalGrid(
            if (list) GridCells.Fixed(1) else GridCells.Adaptive(115.dp),
            contentPadding = PaddingValues(14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(results, key = { it.id }) { t ->
                val go: (Title) -> Unit = {
                    if (query.isNotBlank())
                        vm.set(
                            "recent.$owner",
                            (listOf(query.trim()) + recent).distinct().take(8).joinToString("\n"),
                        )
                    open(it)
                }
                if (list)
                    ListItem(
                        { Text(t.title) },
                        Modifier.clickable { go(t) },
                        supportingContent = { Text(t.genres.joinToString()) },
                        leadingContent = { AsyncImage(t.poster, null, Modifier.size(60.dp)) },
                    )
                else Poster(t, go, Modifier.fillMaxWidth())
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Status(feed.copy(items = results)) { reload() }
            }
            if (feed.more) item { TextButton({ reload(true) }) { Text(l("More", "Zaidi")) } }
        }
    }
}

@Composable
fun Actions(t: Title, row: Entry?) {
    val vm = LocalModel.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (t.stream)
            Button(
                { vm.request(t) },
                colors =
                    ButtonDefaults.buttonColors(),
            ) {
                Icon(Icons.Default.PlayArrow, null)
                Text(l("Watch", "Tazama"))
            }
        FilledTonalButton({ vm.edit(t) { it.copy(saved = !it.saved) } }) {
            Icon(if (row?.saved == true) Icons.Default.Check else Icons.Default.Add, null)
            Text(l("My list", "Orodha"))
        }
    }
}

@Composable
fun Details(t: Title, open: (Title) -> Unit, back: () -> Unit) {
    val vm = LocalModel.current
    val library by vm.library.collectAsStateWithLifecycle()
    val row = library.find { it.id == t.id }
    val episodes by vm.episodes.collectAsStateWithLifecycle()
    val home by vm.home.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var season by rememberSaveable { mutableStateOf<Int?>(null) }
    val downloads by vm.transfers.collectAsStateWithLifecycle()
    LaunchedEffect(t.id) {
        vm.edit(t) { it }
        if (t.type == "series") vm.load(vm.episodes, "series/${t.id}/episodes")
    }
    LazyColumn(contentPadding = PaddingValues(bottom = 32.dp)) {
        item {
            Box(Modifier.fillMaxWidth().heightIn(max = 380.dp).aspectRatio(1.45f)) {
                AsyncImage(
                    t.backdrop ?: t.poster,
                    t.title,
                    Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
                FilledTonalIconButton(back, Modifier.padding(12.dp)) {
                    Icon(Icons.Default.ArrowBack, l("Back", "Rudi"))
                }
            }
            Column(Modifier.padding(18.dp)) {
                Text(
                    t.title,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    listOfNotNull(
                            t.year,
                            t.runtime?.let { "$it min" },
                            t.age,
                            t.rating?.let { "★ $it" },
                        )
                        .joinToString("  •  ")
                )
                Actions(t, row)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton({ vm.edit(t) { it.copy(favorite = !it.favorite) } }) {
                        Icon(
                            Icons.Default.Favorite,
                            l("Favorite", "Pendwa"),
                            tint = if (row?.favorite == true) Rose else Color.Gray,
                        )
                    }
                    IconButton({
                        context.startActivity(
                            Intent.createChooser(
                                Intent(Intent.ACTION_SEND)
                                    .setType("text/plain")
                                    .putExtra(Intent.EXTRA_TEXT, t.title + " • CineNova"),
                                null,
                            )
                        )
                    }) {
                        Icon(Icons.Default.Share, l("Share", "Shiriki"))
                    }
                    TextButton({ vm.edit(t) { it.copy(watched = !it.watched, progress = 0) } }) {
                        Text(
                            if (row?.watched == true) l("Watched ✓", "Imetazamwa ✓")
                            else l("Mark watched", "Nimetazama")
                        )
                    }
                }
                Text(t.genres.joinToString("  •  "), color = MaterialTheme.colorScheme.primary)
                Text(t.overview, Modifier.padding(vertical = 12.dp), lineHeight = 23.sp)
            }
            listOf(
                    l("Original", "Jina la asili") to t.original,
                    l("Director", "Mkurugenzi") to t.director,
                    l("Cast", "Waigizaji") to t.cast.joinToString(),
                    l("Audio", "Sauti") to t.audio.joinToString(),
                    l("Subtitles", "Manukuu") to t.subtitles.joinToString(),
                )
                .forEach { (k, v) -> if (!v.isNullOrBlank()) Hint("$k  ·  $v") }
            if (t.downloads.isNotEmpty()) {
                Heading(l("Download", "Pakua"))
                Filters(t.downloads.map { "${it}p" }, "") { vm.request(t, it.dropLast(1).toInt()) }
            }
            downloads
                .firstOrNull { it.ticket().title.id == t.id && it.valid(context) }
                ?.let { d ->
                    TextButton({ vm.playing.value = Screen(t, download = d) }) {
                        Text(l("Play offline", "Tazama nje ya mtandao"))
                    }
                }
        }
        if (t.type == "series") {
            val data = episodes.items.filter { it.seriesId == t.id }
            val seasons = data.mapNotNull { it.season }.distinct().sorted()
            val active = season ?: seasons.firstOrNull()
            item {
                if (seasons.isNotEmpty()) {
                    Heading(l("Season", "Msimu"))
                    Filters(seasons.map { it.toString() }, active.toString()) {
                        season = it.toInt()
                    }
                }
            }
            items(data.filter { it.season == active }) { e ->
                ListItem(
                    { Text("${e.episode?:""}  ${e.title}") },
                    Modifier.clickable { open(e) },
                    supportingContent = {
                        Text(e.overview, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    },
                    leadingContent = {
                        AsyncImage(
                            e.backdrop,
                            null,
                            Modifier.size(80.dp, 60.dp),
                            contentScale = ContentScale.Crop,
                        )
                    },
                    trailingContent = {
                        if (library.any { it.id == e.id && it.watched })
                            Icon(Icons.Default.Check, null)
                    },
                )
            }
            item {
                Status(episodes) { vm.load(vm.episodes, "series/${t.id}/episodes") }
                if (episodes.more)
                    TextButton({ vm.load(vm.episodes, "series/${t.id}/episodes", next = true) }) {
                        Text(l("More", "Zaidi"))
                    }
            }
        }
        item {
            Rail(
                l("Similar titles", "Zinazofanana"),
                home.items.filter { other ->
                    other.id != t.id && other.genres.any { it in t.genres }
                },
                open,
            )
            if(BuildConfig.API.isNotBlank()) Report(t)
        }
    }
}

@Composable
fun Report(t: Title?) {
    val vm = LocalModel.current
    var visible by remember { mutableStateOf(false) }
    var body by remember { mutableStateOf("") }
    val title = l("Report a problem", "Ripoti tatizo")
    TextButton({ visible = true }) { Text(title) }
    if (visible)
        AlertDialog(
            onDismissRequest = { visible = false },
            title = { Text(title) },
            text = { OutlinedTextField(body, { body = it.take(1200) }) },
            confirmButton = {
                TextButton(
                    {
                        vm.report(t, body)
                        visible = false
                        body = ""
                    },
                    enabled = body.trim().length >= 3,
                ) {
                    Text(l("Send", "Tuma"))
                }
            },
        )
}

@Composable
fun LibraryPage(open: (Title) -> Unit) {
    val entries by LocalModel.current.library.collectAsStateWithLifecycle()
    val options =
        listOf(
            l("Watchlist", "Orodha"),
            l("Favorites", "Pendwa"),
            l("Continue", "Endelea"),
            l("Completed", "Zimeisha"),
            l("History", "Historia"),
            l("Recent", "Karibuni"),
        )
    var index by rememberSaveable { mutableIntStateOf(0) }
    val rows =
        entries.filter {
            when (index) {
                0 -> it.saved
                1 -> it.favorite
                2 -> it.progress > 0
                3 -> it.watched
                4 -> it.watched || it.progress > 0
                else -> true
            }
        }
    Column {
        Filters(options, options[index]) { index = options.indexOf(it) }
        if (rows.isEmpty()) EmptyPanel(Icons.Default.Favorite, l("No titles here yet", "Hakuna filamu hapa bado"),
            l("Saved movies and series will appear in your collection.", "Filamu na tamthilia ulizohifadhi zitaonekana hapa."))
        LazyVerticalGrid(
            GridCells.Adaptive(122.dp),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(rows, key = { it.id }) { Poster(it.item(), open, Modifier.fillMaxWidth()) }
        }
    }
}

private val publicClient = okhttp3.OkHttpClient.Builder().followRedirects(false)
    .callTimeout(16, java.util.concurrent.TimeUnit.SECONDS).build()

@Composable
private fun MovieSearch(term:String) {
    val context=LocalContext.current
    val keyboard=LocalFocusManager.current
    val fallback=l("No browser available","Hakuna kivinjari")
    fun visit(url:String) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW,android.net.Uri.parse(url)))
        } catch (_: android.content.ActivityNotFoundException) {
            android.widget.Toast.makeText(context,fallback,android.widget.Toast.LENGTH_SHORT).show()
        }
    }
    val url=android.net.Uri.parse(MovieBox.origin+"/web/searchResult").buildUpon()
        .appendQueryParameter("keyword",term).build().toString()
    var attempt by remember(term) { mutableIntStateOf(0) }
    var busy by remember(term) { mutableStateOf(false) }
    var entries by remember(term) { mutableStateOf<List<PublicFilm>?>(null) }
    LaunchedEffect(term,attempt) {
        if (attempt==0) return@LaunchedEffect
        busy=true
        entries=try {
            withContext(Dispatchers.IO) {
                val request=okhttp3.Request.Builder().url(url).build()
                publicClient.newCall(request).execute().use { response ->
                    check(response.isSuccessful)
                    val source=requireNotNull(response.body).source()
                    check(!source.request(4_000_001L))
                    MovieBox.read(source.readUtf8())
                }
            }
        } catch(e:CancellationException) { throw e }
          catch(_:Exception) { emptyList() }
        busy=false
    }
    Column(Modifier.fillMaxWidth().padding(horizontal=16.dp)) {
        Text(l("Search sends your title to MovieBox. Open a result there to see viewing and download options.",
            "Utafutaji hutuma jina kwa MovieBox. Fungua matokeo huko ili kuona chaguo za kutazama na kupakua."),
            style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment=Alignment.CenterVertically) {
            Button({ keyboard.clearFocus(); attempt++ },enabled=term.isNotEmpty() && !busy) {
                Text(l("Search","Tafuta"))
            }
            TextButton({ visit(if(term.isBlank()) MovieBox.origin else url) }) {
                Text(l("Open MovieBox ↗","Fungua MovieBox ↗"))
            }
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        else if (entries?.isEmpty()==true) Text(l("No results loaded. Try another title or open MovieBox.",
            "Hakuna matokeo yaliyopakiwa. Jaribu jina lingine au fungua MovieBox."))
        key(term) {
            LazyColumn(contentPadding=PaddingValues(bottom=80.dp)) {
                items(entries.orEmpty(),key={it.id}) { film ->
                    ListItem(
                        headlineContent={ Text(android.text.Html.fromHtml(film.name,0).toString(),maxLines=2,overflow=TextOverflow.Ellipsis) },
                        supportingContent={ Text(film.meta) },
                        leadingContent={ AsyncImage(film.poster,null,Modifier.size(56.dp,80.dp).clip(RoundedCornerShape(10.dp)),contentScale=ContentScale.Crop) },
                        trailingContent={ Text("↗") },
                        modifier=Modifier.clickable { visit(film.link) }
                    )
                }
            }
        }
    }
}
