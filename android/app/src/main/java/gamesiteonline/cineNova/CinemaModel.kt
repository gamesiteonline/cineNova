@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package gamesiteonline.cineNova

import android.net.Uri
import androidx.lifecycle.*
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.scheduler.Requirements
import cine.*
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.serialization.json.*

data class Feed(
    val items: List<Title> = emptyList(),
    val loading: Boolean = true,
    val more: Boolean = false,
    val error: String? = null,
)

data class Screen(val title: Title, val session: Session? = null, val download: Download? = null)

@HiltViewModel
class CinemaModel @Inject constructor(val data: Data) : ViewModel() {
    val prefs = data.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val library = MutableStateFlow<List<Entry>>(emptyList())
    val home = MutableStateFlow(Feed())
    val search = MutableStateFlow(Feed())
    val episodes = MutableStateFlow(Feed())
    val playing = MutableStateFlow<Screen?>(null)
    val pending = MutableStateFlow<Pair<Title, Session>?>(null)
    val config = MutableStateFlow(Config())
    val message = MutableStateFlow("")
    val offline = Offline.get(data.context)
    val transfers = MutableStateFlow<List<Download>>(emptyList())
    private val jobs = mutableMapOf<MutableStateFlow<Feed>, Job>()
    private val pages = mutableMapOf<MutableStateFlow<Feed>, Int>()

    private fun error(e: Throwable) =
        when ((e as? retrofit2.HttpException)?.code()) {
            403 -> "restricted"
            404 -> "missing"
            410 -> "expired"
            503 -> "unavailable"
            else -> if (e is java.io.IOException) "network" else "unavailable"
        }

    init {
        viewModelScope.launch {
            while(isActive) {
                val ok=runCatching { AccountSession.renew(data) }.isSuccess
                delay(if(ok) 2400000L else 60000L)
            }
        }
        viewModelScope.launch {
            data.user.collectLatest { owner ->
                library.value = emptyList()
                transfers.value = emptyList()
                if(data.auth!=null) launch { runCatching { data.sync(owner) } }
                launch { data.dao.observe(owner).collect { library.value = it } }
                launch {
                    while (isActive) {
                        transfers.value = withContext(Dispatchers.IO) { offline.all(owner) }
                        delay(
                            if (transfers.value.any { it.state == Download.STATE_DOWNLOADING }) 1200
                            else 5000
                        )
                    }
                }
            }
        }
        viewModelScope.launch {
            data.settings.collect {
                offline.manager.maxParallelDownloads =
                    it["limit"]?.toIntOrNull()?.coerceIn(1, 3) ?: 2
                offline.manager.setRequirements(
                    Requirements(
                        if (it["wifi"] != "false") Requirements.NETWORK_UNMETERED
                        else Requirements.NETWORK
                    )
                )
            }
        }
        refresh()
    }

    fun set(k: String, v: String) {
        viewModelScope.launch { data.set(k, v) }
    }

    fun refresh(showErrors: Boolean = false) {
        load(home, "home")
        viewModelScope.launch {
            try {
                config.value = json.decodeFromString<Config>(data.get("config"))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (showErrors) message.value = error(e)
            }
        }
    }

    fun load(target: MutableStateFlow<Feed>, route: String, q: String = "", next: Boolean = false) {
        jobs.remove(target)?.cancel()
        val page = if (next) (pages[target] ?: 1) + 1 else 1
        val previous = if (next) target.value.items else emptyList()
        target.value = Feed(previous)
        jobs[target] =
            viewModelScope.launch {
                val path =
                    "$route?page=$page" + if (q.isBlank()) "" else "&q=${Uri.encode(q.take(120))}"
                try {
                    if (route == "search") delay(350)
                    val result = data.page(path)
                    pages[target] = page
                    target.value =
                        Feed((previous + result.items).distinctBy { it.id }, false, result.more)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    val cached =
                        if (target === home && BuildConfig.CACHE_ALLOWED)
                            data.dao.read(path)?.let { json.decodeFromString<Page>(it).items }
                        else null
                    target.value = Feed(cached ?: previous, false, next, error(e))
                }
            }
    }

    fun action(fail: String? = null, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message.value = fail ?: error(e)
            }
        }
    }

    fun edit(t: Title, change: (Entry) -> Entry) = action { data.change(t, change) }

    fun progress(t: Title, position: Long, duration: Long) =
        edit(t) {
            val done = completed(position, duration)
            it.copy(watched = done, progress = if (done) 0 else position.coerceAtLeast(0))
        }

    fun request(t: Title, quality: Int? = null) = action {
        val owner = data.user.value
        val kind = if (quality == null) "playback" else "download"
        require(if (quality == null) t.stream else quality in t.downloads)
        val s =
            if(BuildConfig.API.isBlank()) Cloud.session(t,quality) else json.decodeFromString<Session>(
                data.post(
                    "$kind/session",
                    buildJsonObject {
                        put("id", t.id)
                        quality?.let { put("quality", it) }
                    },
                )
            )
        require(
            s.id == t.id &&
                s.expires > System.currentTimeMillis() &&
                s.url.startsWith("https://") &&
                owner == data.user.value
        )
        if (quality == null) playing.value = Screen(t, s) else pending.value = t to s
    }

    fun report(t: Title?, body: String) = action {
        data.post(
            "reports",
            buildJsonObject {
                put("kind", if (t == null) "app" else "content")
                t?.let { put("title", it.id) }
                put("message", body)
            },
        )
        message.value = "sent"
    }

    fun logout() {
        playing.value = null
        pending.value = null
        library.value = emptyList()
        transfers.value = emptyList()
        data.auth?.signOut()
        data.user.value = "guest"
    }
}
