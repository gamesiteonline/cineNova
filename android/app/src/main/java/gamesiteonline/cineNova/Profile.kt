package gamesiteonline.cineNova

import android.content.Intent
import android.net.Uri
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cine.*
import kotlinx.coroutines.*
import kotlinx.coroutines.tasks.await

@Composable
fun Choice(label: String, key: String, options: List<String>) {
    val vm = LocalModel.current
    Text(label, Modifier.padding(start = 18.dp, top = 14.dp, bottom = 4.dp),
        fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
    Filters(options, LocalSettings.current[key] ?: options.first()) { vm.set(key, it) }
}

@Composable
fun Toggle(label: String, key: String, default: Boolean = false, onChange: (Boolean) -> Unit = {}) {
    val vm = LocalModel.current
    val checked = LocalSettings.current[key]?.toBoolean() ?: default
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 14.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f))
        Switch(
            checked,
            {
                vm.set(key, it.toString())
                onChange(it)
            },
        )
    }
}

@Composable
fun Profile() {
    val vm = LocalModel.current
    val owner by vm.data.user.collectAsStateWithLifecycle()
    val auth = vm.data.auth
    val p = LocalSettings.current
    var show by remember { mutableStateOf(false) }
    var name by remember(owner) { mutableStateOf(p["display.$owner"].orEmpty()) }
    val ctx = LocalContext.current
    val config by vm.config.collectAsStateWithLifecycle()
    Column(
        Modifier.fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        key(owner) { Community(owner) }
        Heading(l("Appearance", "Mwonekano"))
        Hint(l("Language", "Lugha"))
        Filters(listOf("English", "Kiswahili"), if (LocalSw.current) "Kiswahili" else "English") {
            vm.set("lang", if (it == "English") "en" else "sw")
        }
        Choice(
            l("Theme", "Mandhari"),
            "theme",
            listOf("Midnight", "Crimson", "OLED", "Ocean", "Light", "System"),
        )
        Heading(l("Playback", "Uchezaji"))
        Toggle(l("Data Saver", "Okoa data"), "saver")
        Toggle(l("Autoplay next episode", "Cheza kipindi kinachofuata"), "auto")
        Choice(
            l("Maximum resolution", "Ubora wa juu"),
            "quality",
            listOf("Auto", "360", "480", "720", "1080", "1440", "2160"),
        )
        Choice(l("Speed", "Kasi"), "speed", listOf("1.0", "0.5", "0.75", "1.25", "1.5", "2.0"))
        Choice(l("Audio", "Sauti"), "audio", listOf("en", "sw"))
        Choice(l("Subtitles", "Manukuu"), "subs", listOf("Auto", "en", "sw"))
        Heading(l("Downloads", "Vipakuliwa"))
        Toggle(l("Unmetered networks only", "Mitandao isiyo na kikomo tu"), "wifi", true)
        Choice(l("Simultaneous downloads", "Idadi ya vipakuliwa"), "limit", listOf("2", "1", "3"))
        Heading(l("Privacy", "Faragha"))
        Toggle(l("Personalized suggestions", "Mapendekezo binafsi"), "personal", true)
        if (auth != null)
            Toggle(l("Share crash reports", "Tuma ripoti za hitilafu"), "crash") {
                com.google.firebase.crashlytics.FirebaseCrashlytics.getInstance()
                    .setCrashlyticsCollectionEnabled(it)
            }
        TextButton({ vm.set("recent.$owner", "") }) { Text(l("Clear searches", "Futa utafutaji")) }
        TextButton({ vm.action { vm.data.dao.clear(owner) } }) {
            Text(l("Clear playback progress", "Futa historia ya kucheza"))
        }
        HorizontalDivider()
        Heading(l("About CineNova", "Kuhusu CineNova"))
        Hint(
            "CineNova  ${BuildConfig.VERSION_NAME}\nDeveloped by Fahad Mohamed\nPowered by GameSite Online\n© 2026 GameSite Online"
        )
        listOf(
                "GitHub" to "https://github.com/gamesiteonline",
                "GameSite Online" to "https://gamesite-store.web.app",
            )
            .forEach { (label, url) ->
                TextButton({
                    vm.action { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                }) {
                    Text(label)
                }
            }
        if (BuildConfig.API.isNotEmpty()) {
            TextButton({ vm.refresh(showErrors = true) }) { Text(l("Check for updates", "Angalia masasisho")) }
            Hint(l("Server version", "Toleo la seva") + "  " + config.version)
            Report(null)
        }
    }
}
