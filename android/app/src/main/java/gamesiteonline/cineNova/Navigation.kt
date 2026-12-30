@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package gamesiteonline.cineNova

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
fun Navigation() {
    val vm = LocalModel.current
    val owner by vm.data.user.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val stack = remember(owner) { mutableStateListOf<Title>() }
    var alerts by rememberSaveable { mutableStateOf(false) }
    val config by vm.config.collectAsStateWithLifecycle()
    val state = rememberSaveableStateHolder()
    val msg by vm.message.collectAsStateWithLifecycle()
    val snack = remember { SnackbarHostState() }
    val message = note(msg)
    LaunchedEffect(msg) {
        if (msg != "") {
            snack.showSnackbar(message)
            vm.message.value = ""
        }
    }
    BackHandler(stack.isNotEmpty() || tab != 0) {
        if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex) else tab = 0
    }
    val open: (Title) -> Unit = { if (stack.lastOrNull()?.id != it.id) stack.add(it) }
    val names =
        listOf(
            l("Home", "Mwanzo"),
            l("Explore", "Gundua"),
            l("Downloads", "Vipakuliwa"),
            l("My Library", "Maktaba"),
            l("Profile", "Wasifu"),
        )
    val icons =
        listOf(
            Icons.Default.Home,
            Icons.Default.Search,
            Icons.Default.KeyboardArrowDown,
            Icons.Default.Favorite,
            Icons.Default.Person,
        )
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snack) },
        bottomBar = {
            if (stack.isEmpty())
                GlassTabBar(names, icons, tab) { tab = it }
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            val detail = stack.lastOrNull()
            if (detail == null) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (tab == 0) Brand()
                    else
                        Text(
                            names[tab],
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    Spacer(Modifier.weight(1f))
                    if (tab == 0) IconButton({ tab = 1 }) { Icon(Icons.Default.Search, names[1]) }
                    IconButton({ alerts = true }) {
                        Icon(Icons.Default.Notifications, l("Notifications", "Arifa"))
                    }
                    if (tab == 0)
                        IconButton({ tab = 4 }) { Icon(Icons.Default.AccountCircle, names[4]) }
                }
                Crossfade(tab, label = "tabs") { i ->
                    state.SaveableStateProvider("$owner-$i") {
                        when (i) {
                            0 -> Home(open)
                            1 -> Explore(open)
                            2 -> Downloads()
                            3 -> LibraryPage(open)
                            else -> Profile()
                        }
                    }
                }
            } else key(detail.id) { Details(detail, open) { stack.removeAt(stack.lastIndex) } }
        }
    }
    if (alerts)
        AlertDialog(
            onDismissRequest = { alerts = false },
            title = { Text(l("Notifications", "Arifa")) },
            text = {
                Text(
                    config.announcement.ifBlank { l("No announcements", "Hakuna matangazo mapya") }
                )
            },
            confirmButton = { TextButton({ alerts = false }) { Text("OK") } },
        )
    val pending by vm.pending.collectAsStateWithLifecycle()
    pending?.let { (t, s) ->
        val free = vm.data.context.noBackupFilesDir.usableSpace / 1048576
        AlertDialog(
            onDismissRequest = { vm.pending.value = null },
            title = { Text(t.title) },
            text = {
                Text(
                    listOfNotNull(
                            "${s.quality}p   •   ${(s.bytes?:0)/1048576} MB",
                            s.audio,
                            "$free MB " + l("available", "zinapatikana"),
                            if (LocalSettings.current["wifi"] == "false")
                                l(
                                    "Mobile data charges may apply.",
                                    "Malipo ya data yanaweza kutozwa.",
                                )
                            else "Wi-Fi",
                        )
                        .joinToString("\n")
                )
            },
            confirmButton = {
                TextButton({
                    vm.pending.value = null
                    vm.action("storage") { vm.offline.enqueue(owner, t, s) }
                }) {
                    Text(l("Download", "Pakua"))
                }
            },
            dismissButton = {
                TextButton({ vm.pending.value = null }) { Text(l("Cancel", "Ghairi")) }
            },
        )
    }
}

@Composable
fun Heading(s: String) =
    Text(
        s,
        fontSize = 22.sp,
        letterSpacing = (-.5).sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
    )

@Composable
fun Hint(s: String) =
    Text(
        s,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
    )

@Composable
fun Filters(options: List<String>, selected: String, pick: (String) -> Unit) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
    ) {
        items(options) { s ->
            FilterChip(s == selected, { pick(s) }, { Text(s, fontWeight = FontWeight.Medium) },
                shape = CircleShape, colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = .17f),
                    selectedLabelColor = MaterialTheme.colorScheme.primary))
        }
    }
}

@Composable
fun Status(feed: Feed, retry: () -> Unit) {
    if (feed.loading) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            repeat(3) {
                Box(
                    Modifier.weight(1f)
                        .aspectRatio(.68f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                )
            }
        }
    } else if (feed.error != null || feed.items.isEmpty()) {
        EmptyPanel(
            Icons.Default.Search,
            if (feed.error != null) note(feed.error) else l("No matches", "Hakuna matokeo"),
            if (feed.error != null) l("Your library and verified downloads are still available.", "Maktaba na vipakuliwa vyako bado vinapatikana.")
            else l("Try a different search or filter.", "Jaribu utafutaji au kichujio kingine."),
            if(feed.error != null) l("Retry", "Jaribu tena") else null,
            retry
        )
    }
}

@Composable
fun Poster(t: Title, open: (Title) -> Unit, modifier: Modifier = Modifier.width(134.dp)) {
    Column(modifier.clip(RoundedCornerShape(18.dp)).clickable { open(t) }) {
        AsyncImage(
            t.poster,
            t.title,
            Modifier.fillMaxWidth()
                .aspectRatio(.68f)
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentScale = ContentScale.Crop,
        )
        Text(
            t.title,
            Modifier.padding(top = 6.dp),
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            listOfNotNull(
                    t.year,
                    t.rating?.let { "★ $it" },
                    t.downloads.maxOrNull()?.let { "${it}p" },
                )
                .joinToString("  "),
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun Rail(name: String, list: List<Title>, open: (Title) -> Unit) {
    if (list.isEmpty()) return
    Heading(name)
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(list, key = { it.id }) { Poster(it, open) }
    }
}

@Composable
fun Home(open: (Title) -> Unit) {
    val vm = LocalModel.current
    val feed by vm.home.collectAsStateWithLifecycle()
    val entries by vm.library.collectAsStateWithLifecycle()
    val config by vm.config.collectAsStateWithLifecycle()
    val history = entries.map { it.item() }
    val titles = feed.items
    val prefs = LocalSettings.current
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Hint(
                l("Welcome, ", "Karibu, ") +
                    (prefs["display.${vm.data.user.value}"] ?: l("Guest", "Mgeni"))
            )
        }
        if (titles.isNotEmpty())
            item {
                val pager = rememberPagerState { titles.size.coerceAtMost(6) }
                HorizontalPager(
                    pager,
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    pageSpacing = 10.dp,
                ) { i ->
                    val t = titles[i]
                    Box(
                        Modifier.fillMaxWidth()
                            .heightIn(max = 440.dp)
                            .aspectRatio(.92f)
                            .clip(RoundedCornerShape(24.dp))
                            .clickable { open(t) }
                    ) {
                        AsyncImage(
                            t.backdrop ?: t.poster,
                            null,
                            Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                        )
                        Column(
                            Modifier.fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, Color(0xf008080d))
                                    )
                                )
                                .padding(18.dp),
                            verticalArrangement = Arrangement.Bottom,
                        ) {
                            Text(
                                t.title,
                                fontSize = 27.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                            Text(
                                listOfNotNull(t.year, t.rating?.let { "★ $it" })
                                    .joinToString("  •  "),
                                color = Color.White,
                            )
                            Actions(t, entries.find { it.id == t.id })
                        }
                    }
                }
            }
        item {
            Rail(
                l("Continue watching", "Endelea kutazama"),
                entries.filter { it.progress > 0 }.map { it.item() },
                open,
            )
        }
        item {
            if (BuildConfig.API.isBlank()) {
                EmptyPanel(Icons.Default.PlayArrow, l("Your cinema awaits", "Sinema yako inakusubiri"),
                    l("The online catalogue isn't connected yet. Your library and appearance settings are available.",
                    "Katalogi ya mtandaoni haijaunganishwa bado. Maktaba na mipangilio ya mwonekano vinapatikana."))
            } else Status(if (config.maintenance) feed.copy(error = "maintenance") else feed) { vm.refresh() }
        }
        if (history.isNotEmpty() && prefs["personal"] != "false")
            item {
                Rail(
                    l("For you", "Kwa ajili yako"),
                    titles
                        .filter { t -> entries.none { it.id == t.id && it.watched } }
                        .sortedByDescending { it.score(history, prefs["audio"] ?: "en") },
                    open,
                )
            }
        val groups =
            titles
                .flatMap { t -> t.categories.map { it to t } }
                .groupBy({ it.first }, { it.second })
        items(groups.keys.toList()) { Rail(it, groups[it].orEmpty(), open) }
        item { Rail(l("Movies", "Filamu"), titles.filter { it.type == "movie" }, open) }
        item { Rail(l("TV series", "Tamthilia"), titles.filter { it.type == "series" }, open) }
        if (feed.more)
            item {
                TextButton({ vm.load(vm.home, "home", next = true) }) { Text(l("More", "Zaidi")) }
            }
    }
}
