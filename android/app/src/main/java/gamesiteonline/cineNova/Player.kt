@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package gamesiteonline.cineNova

import android.app.PictureInPictureParams
import android.content.pm.PackageManager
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
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.*
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.*
import cine.*
import kotlinx.coroutines.*

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
fun CinemaPlayer(screen: Screen, activity: MainActivity) {
    val vm = LocalModel.current
    val prefs = LocalSettings.current
    val item = screen.title
    val offline = screen.download
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val saved = vm.library.value.firstOrNull { it.id == item.id }?.progress ?: 0L
    var mode by remember { mutableIntStateOf(0) }
    var controls by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf(false) }
    val fits =
        listOf(
            AspectRatioFrameLayout.RESIZE_MODE_FIT,
            AspectRatioFrameLayout.RESIZE_MODE_ZOOM,
            AspectRatioFrameLayout.RESIZE_MODE_FILL,
        )
    val p =
        remember(screen) {
            val builder =
                ExoPlayer.Builder(activity)
                    .setSeekBackIncrementMs(10000)
                    .setSeekForwardIncrementMs(10000)
            if (offline != null)
                builder.setMediaSourceFactory(
                    DefaultMediaSourceFactory(CacheDataSource.Factory().setCache(vm.offline.cache))
                )
            builder.build().apply {
                setAudioAttributes(AudioAttributes.DEFAULT, true)
                setHandleAudioBecomingNoisy(true)
                val height =
                    if (prefs["saver"] == "true") 480
                    else prefs["quality"]?.toIntOrNull() ?: Int.MAX_VALUE
                trackSelectionParameters =
                    trackSelectionParameters
                        .buildUpon()
                        .setMaxVideoSize(Int.MAX_VALUE, height)
                        .setPreferredAudioLanguage(prefs["audio"])
                        .setPreferredTextLanguage(prefs["subs"])
                        .build()
                setPlaybackSpeed(prefs["speed"]?.toFloatOrNull() ?: 1f)
                val media =
                    offline?.request?.toMediaItem()
                        ?: MediaItem.Builder()
                            .setUri(screen.session!!.url)
                            .setMimeType(
                                when (screen.session.format) {
                                    "hls" -> MimeTypes.APPLICATION_M3U8
                                    "dash" -> MimeTypes.APPLICATION_MPD
                                    else -> MimeTypes.VIDEO_MP4
                                }
                            )
                            .build()
                setMediaItem(media, saved)
            }
        }
    val exit = { vm.playing.value = null }
    BackHandler { exit() }
    DisposableEffect(p) {
        val events =
            object : Player.Listener {
                override fun onPlayerError(exception: PlaybackException) {
                    error = true
                }

                override fun onPlaybackStateChanged(state: Int) {
                    if (state == Player.STATE_ENDED) {
                        vm.progress(item, p.currentPosition, p.duration)
                        val list = vm.episodes.value.items
                        val i = list.indexOfFirst { it.id == item.id }
                        if (i >= 0 && prefs["auto"] == "true")
                            list
                                .getOrNull(i + 1)
                                ?.takeIf { it.stream && it.seriesId == item.seriesId }
                                ?.let { vm.request(it) }
                    }
                }
            }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) p.pause()
        }
        lifecycle.addObserver(observer)
        p.addListener(events)
        p.prepare()
        p.play()
        onDispose {
            if (p.duration > 0) vm.progress(item, p.currentPosition, p.duration)
            lifecycle.removeObserver(observer)
            p.removeListener(events)
            p.release()
        }
    }
    LaunchedEffect(p) {
        var count = 0
        while (isActive) {
            if (offline != null && offline.ticket().until <= System.currentTimeMillis()) {
                p.stop()
                error = true
                break
            }
            if (++count % 10 == 0 && p.isPlaying) vm.progress(item, p.currentPosition, p.duration)
            delay(1000)
        }
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { c ->
                PlayerView(c).apply {
                    setShowSubtitleButton(true)
                    setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                    setControllerVisibilityListener(
                        PlayerView.ControllerVisibilityListener {
                            controls = it == android.view.View.VISIBLE
                        }
                    )
                }
            },
            modifier = Modifier.fillMaxSize(),
            update = {
                it.player = p
                it.resizeMode = fits[mode]
            },
        )
        if (controls)
            Row(
                Modifier.fillMaxWidth().safeDrawingPadding().background(Color.Black.copy(.65f)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(exit) {
                    Icon(Icons.Default.Close, l("Close", "Funga"), tint = Color.White)
                }
                Text(item.title, Modifier.weight(1f), color = Color.White, maxLines = 1)
                TextButton({ mode = (mode + 1) % 3 }) { Text(listOf("Fit", "Zoom", "Fill")[mode]) }
                if (
                    activity.packageManager.hasSystemFeature(
                        PackageManager.FEATURE_PICTURE_IN_PICTURE
                    )
                )
                    TextButton({
                        activity.enterPictureInPictureMode(PictureInPictureParams.Builder().build())
                    }) {
                        Text("PiP")
                    }
            }
        if (error)
            AlertDialog(
                onDismissRequest = exit,
                title = { Text(l("Playback interrupted", "Uchezaji umekatizwa")) },
                text = {
                    Text(
                        l(
                            "Check your connection or renew access.",
                            "Angalia intaneti au ruhusa yako.",
                        )
                    )
                },
                confirmButton = {
                    if (offline == null)
                        TextButton({
                            exit()
                            vm.request(item)
                        }) {
                            Text(l("Retry", "Jaribu tena"))
                        }
                },
                dismissButton = { TextButton(exit) { Text(l("Close", "Funga")) } },
            )
    }
}
