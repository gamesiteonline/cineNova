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
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.exoplayer.offline.Download
import cine.*
import kotlinx.coroutines.*

@Composable
fun Downloads() {
    val vm = LocalModel.current
    val downloads by vm.transfers.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var sort by rememberSaveable { mutableIntStateOf(0) }
    var deleting by remember { mutableStateOf(emptyList<Download>()) }
    val sorts =
        listOf(
            l("Date", "Tarehe"),
            l("Name", "Jina"),
            l("Size", "Ukubwa"),
            l("Status", "Hali"),
            l("Type", "Aina"),
        )
    val rows =
        when (sort) {
            1 -> downloads.sortedBy { it.ticket().title.title }
            2 -> downloads.sortedByDescending { it.bytesDownloaded }
            3 -> downloads.sortedBy { it.state }
            4 -> downloads.sortedBy { it.ticket().title.type }
            else -> downloads.sortedByDescending { it.startTimeMs }
        }
    val finished = rows.filter { it.state == Download.STATE_COMPLETED }
    LazyColumn {
        item {
            Heading(
                "${rows.sumOf{it.bytesDownloaded}/1048576} MB  ·  " +
                    l("On this device", "Kwenye kifaa")
            )
            if (rows.isEmpty()) {
                EmptyPanel(Icons.Default.KeyboardArrowDown, l("Ready for offline viewing", "Tayari kutazama bila intaneti"),
                    l("Download eligible films and episodes to watch them here without internet.",
                    "Pakua filamu na vipindi vinavyoruhusiwa ili uvitazame bila intaneti."))
            } else Filters(sorts, sorts[sort]) { sort = sorts.indexOf(it) }
        }
        items(rows, key = { it.request.id }) { d ->
            val info = d.ticket()
            val done = d.valid(context)
            val status =
                when {
                    info.until <= System.currentTimeMillis() -> note("expired")
                    done -> l("Completed", "Imekamilika")
                    d.state == Download.STATE_COMPLETED ->
                        if (
                            context.getSharedPreferences("verified", 0).getString(d.key(), null) ==
                                "failed"
                        )
                            l("Verification failed", "Uthibitishaji umeshindwa")
                        else l("Verifying", "Inathibitisha")
                    d.state == Download.STATE_STOPPED -> l("Paused", "Imesitishwa")
                    d.state == Download.STATE_DOWNLOADING -> l("Downloading", "Inapakua")
                    d.state == Download.STATE_FAILED -> l("Interrupted", "Imekatizwa")
                    else -> l("Queued", "Inasubiri")
                }
            Heading(info.title.title)
            Hint(
                "$status   ·   ${info.quality}p   ·   ${d.percentDownloaded.coerceAtLeast(0f).toInt()}%"
            )
            LinearProgressIndicator(
                { d.percentDownloaded.coerceIn(0f, 100f) / 100f },
                Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
            )
            Row {
                when {
                    done ->
                        TextButton({ vm.playing.value = Screen(info.title, download = d) }) {
                            Text(l("Play", "Tazama"))
                        }
                    d.state == Download.STATE_STOPPED ->
                        TextButton({ vm.offline.pause(d.key(), false) }) {
                            Text(l("Resume", "Endelea"))
                        }
                    d.state == Download.STATE_FAILED ->
                        TextButton({ vm.request(info.title, info.quality) }) {
                            Text(l("Retry", "Jaribu tena"))
                        }
                    d.state != Download.STATE_COMPLETED ->
                        TextButton({ vm.offline.pause(d.key(), true) }) {
                            Text(l("Pause", "Sitisha"))
                        }
                }
                TextButton({ deleting = listOf(d) }) { Text(l("Remove", "Ondoa")) }
            }
        }
        if (finished.isNotEmpty())
            item {
                TextButton({ deleting = finished }) {
                    Text(l("Clear completed", "Ondoa vilivyokamilika"))
                }
            }
    }
    if (deleting.isNotEmpty())
        AlertDialog(
            onDismissRequest = { deleting = emptyList() },
            title = { Text(l("Delete downloads?", "Futa vipakuliwa?")) },
            text = { Text(deleting.take(4).joinToString("\n") { it.ticket().title.title }) },
            confirmButton = {
                TextButton({
                    deleting.forEach { vm.offline.remove(it.key()) }
                    deleting = emptyList()
                }) {
                    Text(l("Delete", "Futa"))
                }
            },
            dismissButton = {
                TextButton({ deleting = emptyList() }) { Text(l("Cancel", "Ghairi")) }
            },
        )
}
