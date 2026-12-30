@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package gamesiteonline.cineNova

import android.os.Bundle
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
import cine.*
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.*

val Red = Color(0xffff1744)
val Rose = Color(0xffff416c)
val ink = Color(0xff08080d)
val LocalSw = compositionLocalOf { false }
val LocalModel = staticCompositionLocalOf<CinemaModel> { error("Missing state") }
val LocalSettings = compositionLocalOf<Map<String, String>> { emptyMap() }

@Composable fun l(en: String, sw: String) = if (LocalSw.current) sw else en

@Composable
fun note(code: String) =
    when (code) {
        "restricted" -> l("Unavailable in your region", "Haipatikani katika eneo lako")
        "network" ->
            l("Check your connection and try again.", "Angalia intaneti yako kisha ujaribu tena.")
        "expired" -> l("Session expired. Try again.", "Muda umeisha. Jaribu tena.")
        "missing" -> l("Title unavailable", "Filamu haipatikani")
        "sent" -> l("Report sent", "Ripoti imetumwa")
        "auth" -> l("Check your details and try again.", "Angalia taarifa zako na ujaribu tena.")
        "storage" -> l("Check storage and retry.", "Angalia nafasi kisha ujaribu tena.")
        "maintenance" -> l("Service under maintenance", "Huduma inafanyiwa matengenezo")
        "reset" -> l("Check your email", "Angalia barua pepe yako")
        else -> l("Service unavailable", "Huduma haipatikani")
    }

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val model: CinemaModel by viewModels()

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        setContent {
            val prefs by model.prefs.collectAsStateWithLifecycle()
            val p = prefs.orEmpty()
            val mode = p["theme"]
            val light = mode == "Light" || mode == "System" && !isSystemInDarkTheme()
            val colors = novaColors(mode, light)
            SideEffect {
                androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = light
                    isAppearanceLightNavigationBars = light
                }
            }
            CompositionLocalProvider(
                LocalSw provides (p["lang"] == "sw"),
                LocalModel provides model,
                LocalSettings provides p,
            ) {
                MaterialTheme(colorScheme = colors, typography = NovaTypography, shapes = NovaShapes) {
                    Surface(Modifier.fillMaxSize(), color = colors.background) {
                        val playing by model.playing.collectAsStateWithLifecycle()
                        val screen = playing
                        when {
                            prefs == null -> Box(Modifier.fillMaxSize().background(ink))
                            screen != null -> CinemaPlayer(screen, this)
                            p["welcome"] == null -> Welcome()
                            else -> Navigation()
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun Brand() {
    Row(verticalAlignment=Alignment.CenterVertically) {
        Image(androidx.compose.ui.res.painterResource(R.drawable.cinema_mark),null,Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)))
        Spacer(Modifier.width(7.dp))
        Text("Cine",fontSize=26.sp,fontStyle=FontStyle.Italic,fontWeight=FontWeight.Black,letterSpacing=(-1.3).sp)
        Text("Nova",style=androidx.compose.ui.text.TextStyle(brush=Brush.verticalGradient(listOf(Color(0xffff8850),Color(0xffff1460))),fontSize=26.sp,fontStyle=FontStyle.Italic,fontWeight=FontWeight.Black,letterSpacing=(-1.3).sp))
    }
}

@Composable
fun Welcome() {
    val vm = LocalModel.current
    val finish = { vm.set("welcome", "done") }
    val sw = LocalSw.current
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) { p.animateTo(1f, tween(650)) }
    Column(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xff28213f), Color(0xff151522), ink)))
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 26.dp, vertical = 16.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton({ vm.set("lang", if (sw) "en" else "sw") }) {
                Text(if (sw) "English" else "Kiswahili", color = Color.White)
            }
            Spacer(Modifier.weight(1f))
            TextButton(finish) { Text(l("Skip", "Ruka"), color = Color.White) }
        }
        val logo = approvedLogo()
        Box(
            Modifier.fillMaxWidth().heightIn(max = 340.dp).aspectRatio(1.52f).graphicsLayer {
                alpha = p.value
                translationY = 30 * (1 - p.value)
            },
            contentAlignment = Alignment.Center,
        ) {
            if (logo != 0)
                Image(
                    androidx.compose.ui.res.painterResource(logo),
                    "CineNova",
                    Modifier.fillMaxSize(.84f),
                )
            else Tickets()
        }
        CompositionLocalProvider(LocalContentColor provides Color.White) { Brand() }
        Text(
            l("Your Cinema.\nAnywhere.", "Sinema yako.\nPopote."),
            fontWeight = FontWeight.Bold,
            fontSize = 41.sp,
            lineHeight = 44.sp,
            letterSpacing = (-1.5).sp,
            color = Color.White,
            modifier = Modifier.padding(vertical = 14.dp),
        )
        Text(
            l(
                "Discover movies and series, build your watchlist and watch ad-free. Download eligible titles for your next trip.",
                "Gundua filamu na tamthilia, tengeneza orodha yako na utazame bila matangazo. Pakua zinazopatikana kwa safari yako.",
            ),
            color = Color(0xffb9b6c6),
            fontSize = 16.sp,
            lineHeight = 23.sp,
        )
        Button(
            finish,
            Modifier.fillMaxWidth().padding(vertical = 20.dp).heightIn(min = 56.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xffb9a9ff), contentColor = Color(0xff201a3d)),
        ) {
            Text(l("Explore as guest", "Vinjari kama mgeni"), fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(16.dp))
            Icon(Icons.Default.ArrowForward, null)
        }
    }
}

@Composable
fun Tickets() {
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawCircle(Brush.radialGradient(listOf(Color(0x777928ca), Color.Transparent)), w * .51f)
        repeat(46) {
            val point = Offset((it * 61 % 101) / 101f * w, (it * it * 11 % 97) / 97f * h)
            drawCircle(
                Color.White.copy(alpha = .18f + it % 5 * .08f),
                w * (.001f + it % 3 * .0015f),
                point,
            )
        }
        rotate(-20f) {
            drawOval(
                Color(0x55ff97b2),
                Offset(0f, h * .18f),
                Size(w, h * .64f),
                style = Stroke(w * .002f),
            )
            drawCircle(Color(0xffffb7d6), w * .012f, Offset(w * .5f, h * .18f))
        }
        listOf(17f, -12f).forEachIndexed { i, a ->
            rotate(a) {
                val x = w * (if (i == 0) .21f else .12f)
                val y = h * (if (i == 0) .21f else .35f)
                val color =
                    if (i == 0) listOf(Color(0xffbd92ff), Color(0xff692bbd), Color(0xff260f50))
                    else listOf(Color(0xffffae83), Color(0xffff234c), Color(0xff92004f))
                val r = CornerRadius(w * .038f)
                drawRoundRect(
                    Brush.linearGradient(color, Offset(x, y), Offset(x + w * .66f, y + h * .37f)),
                    Offset(x, y),
                    Size(w * .67f, h * .39f),
                    r,
                )
                drawRoundRect(
                    Color(0x85ffffff),
                    Offset(x, y),
                    Size(w * .67f, h * .39f),
                    r,
                    style = Stroke(w * .003f),
                )
                repeat(11) { j ->
                    listOf(.04f, .316f).forEach { v ->
                        drawRoundRect(
                            Color(0x99210026),
                            Offset(x + w * (.04f + j * .056f), y + h * v),
                            Size(w * .03f, h * .034f),
                            CornerRadius(2f),
                        )
                    }
                }
                if (i == 1)
                    drawPath(
                        Path().apply {
                            moveTo(x + w * .29f, y + h * .11f)
                            lineTo(x + w * .42f, y + h * .19f)
                            lineTo(x + w * .29f, y + h * .28f)
                            close()
                        },
                        Color.White,
                    )
            }
        }
    }
}
