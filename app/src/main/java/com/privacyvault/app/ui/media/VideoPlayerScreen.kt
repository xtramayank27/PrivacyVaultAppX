@file:OptIn(
    androidx.media3.common.util.UnstableApi::class,
    androidx.compose.foundation.ExperimentalFoundationApi::class
)

package com.privacyvault.app.ui.media

import android.content.Context
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.net.Uri
import android.view.ViewGroup
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.privacyvault.app.domain.Category
import com.privacyvault.app.domain.VaultItem
import com.privacyvault.app.ui.util.findActivity
import com.privacyvault.app.ui.util.vaultApp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import java.io.File
import kotlin.math.roundToInt

private val SPEEDS = listOf(0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f, 3f)
private val RESIZE_MODES = listOf(
    AspectRatioFrameLayout.RESIZE_MODE_FIT,
    AspectRatioFrameLayout.RESIZE_MODE_FILL,
    AspectRatioFrameLayout.RESIZE_MODE_ZOOM
)
private val RESIZE_LABELS = listOf("Fit", "Stretch", "Crop to fill")
private val ZOOM_STEPS = listOf(1f, 1.5f, 2f, 3f)

private fun fmt(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%02d:%02d".format(m, sec)
}

/**
 * Secure video player. The video is decrypted into the app-private cache (wiped on close / lock / app start).
 * Features: play/pause, ±10 s (buttons + double-tap), seek bar, speed 0.25x–3x, rotate screen, aspect/zoom modes,
 * pinch zoom, loop, mute, brightness (left swipe) + volume (right swipe), screen lock, previous/next video.
 */
@Composable
fun VideoPlayerScreen(id: String, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val activity = ctx.findActivity()
    val container = ctx.vaultApp().container
    val repo = container.repo

    val playlist by produceState<List<VaultItem>>(emptyList()) {
        value = repo.files(container.session.space(), Category.MEDIA).first()
            .filter { it.isVideo }.sortedByDescending { it.addedAt }
    }
    var currentId by rememberSaveable { mutableStateOf(id) }
    val index = playlist.indexOfFirst { it.id == currentId }
    val title = playlist.getOrNull(index)?.name ?: ""

    val tempFiles = remember { mutableListOf<File>() }
    val loaded by produceState<Pair<Boolean, File?>>(false to null, currentId) {
        value = false to null
        val f = repo.decryptVideo(currentId)
        if (f != null) tempFiles += f
        value = true to f
    }

    val player = remember { ExoPlayer.Builder(ctx).build() }
    var isPlaying by remember { mutableStateOf(false) }
    var duration by remember { mutableLongStateOf(0L) }
    var position by remember { mutableLongStateOf(0L) }

    var showControls by remember { mutableStateOf(true) }
    var locked by remember { mutableStateOf(false) }
    var speedIdx by remember { mutableIntStateOf(3) }
    var loop by remember { mutableStateOf(false) }
    var muted by remember { mutableStateOf(false) }
    var resizeIdx by remember { mutableIntStateOf(0) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var orientIdx by remember { mutableIntStateOf(0) }
    var hud by remember { mutableStateOf<String?>(null) }
    var speedMenu by remember { mutableStateOf(false) }
    var seeking by remember { mutableStateOf(false) }
    var seekValue by remember { mutableFloatStateOf(0f) }

    val audio = remember { ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVol = remember { audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var volume by remember { mutableFloatStateOf(audio.getStreamVolume(AudioManager.STREAM_MUSIC) / maxVol.toFloat()) }
    var brightness by remember { mutableFloatStateOf(0.5f) }
    var dragLeft by remember { mutableStateOf(true) }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
            tempFiles.forEach { it.delete() }
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            activity?.window?.let { w ->
                val a = w.attributes
                a.screenBrightness = android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                w.attributes = a
            }
        }
    }

    LaunchedEffect(loaded) {
        val f = loaded.second
        if (f != null) {
            player.setMediaItem(MediaItem.fromUri(Uri.fromFile(f)))
            player.prepare()
            player.playWhenReady = true
            // delete the previous video's temp copy
            tempFiles.removeAll { if (it != f) { it.delete(); true } else false }
        }
    }
    LaunchedEffect(player) {
        while (true) {
            position = player.currentPosition
            duration = player.duration.coerceAtLeast(0L)
            delay(250)
        }
    }
    LaunchedEffect(speedIdx) { player.setPlaybackSpeed(SPEEDS[speedIdx]) }
    LaunchedEffect(loop) { player.repeatMode = if (loop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF }
    LaunchedEffect(muted) { player.volume = if (muted) 0f else 1f }
    LaunchedEffect(orientIdx) {
        activity?.requestedOrientation = when (orientIdx % 3) {
            1 -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            2 -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            else -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }
    LaunchedEffect(showControls, isPlaying) {
        if (showControls && isPlaying) {
            delay(3500)
            showControls = false
        }
    }
    LaunchedEffect(hud) {
        if (hud != null) {
            delay(900)
            hud = null
        }
    }

    val transformState = rememberTransformableState { z, _, _ -> zoom = (zoom * z).coerceIn(1f, 4f) }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        val file = loaded.second
        when {
            !loaded.first -> CircularProgressIndicator(Modifier.align(Alignment.Center))
            file == null -> Text("Couldn't open this video", color = Color.White, modifier = Modifier.align(Alignment.Center))
            else -> AndroidView(
                modifier = Modifier.fillMaxSize().graphicsLayer(scaleX = zoom, scaleY = zoom),
                factory = { c ->
                    PlayerView(c).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        useController = false
                        this.player = player
                    }
                },
                update = { it.resizeMode = RESIZE_MODES[resizeIdx] }
            )
        }

        // gesture layer: tap = show/hide controls, double-tap = ±10 s, vertical swipe = brightness / volume, pinch = zoom
        Box(
            Modifier.fillMaxSize()
                .transformable(state = transformState, canPan = { false }, enabled = !locked)
                .pointerInput(locked) {
                    detectTapGestures(
                        onTap = { showControls = !showControls },
                        onDoubleTap = { off ->
                            if (!locked) {
                                if (off.x < size.width / 2f) {
                                    player.seekTo((player.currentPosition - 10_000).coerceAtLeast(0))
                                    hud = "⏪ 10s"
                                } else {
                                    val end = if (player.duration > 0) player.duration else Long.MAX_VALUE
                                    player.seekTo((player.currentPosition + 10_000).coerceAtMost(end))
                                    hud = "10s ⏩"
                                }
                            }
                        }
                    )
                }
                .pointerInput(locked) {
                    if (!locked) {
                        detectVerticalDragGestures(
                            onDragStart = { dragLeft = it.x < size.width / 2f },
                            onVerticalDrag = { change, dy ->
                                change.consume()
                                val delta = -dy / size.height.toFloat() * 1.3f
                                if (dragLeft) {
                                    brightness = (brightness + delta).coerceIn(0.02f, 1f)
                                    activity?.window?.let { w ->
                                        val a = w.attributes
                                        a.screenBrightness = brightness
                                        w.attributes = a
                                    }
                                    hud = "☀ Brightness ${(brightness * 100).roundToInt()}%"
                                } else {
                                    volume = (volume + delta).coerceIn(0f, 1f)
                                    audio.setStreamVolume(AudioManager.STREAM_MUSIC, (volume * maxVol).roundToInt(), 0)
                                    hud = "🔊 Volume ${(volume * 100).roundToInt()}%"
                                }
                            }
                        )
                    }
                }
        )

        // on-screen message (brightness, volume, seek, speed ...)
        hud?.let {
            Text(
                it, color = Color.White,
                modifier = Modifier.align(Alignment.Center).clip(RoundedCornerShape(12.dp))
                    .background(Color.Black.copy(alpha = 0.6f)).padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }

        // top bar
        AnimatedVisibility(showControls && !locked, modifier = Modifier.align(Alignment.TopStart)) {
            Row(
                Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.55f)).padding(horizontal = 4.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White) }
                Column(Modifier.weight(1f)) {
                    Text(title, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (playlist.size > 1 && index >= 0) {
                        Text("${index + 1} / ${playlist.size}", color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        // lock / unlock button (always reachable while locked)
        if (locked && showControls) {
            IconButton(
                onClick = { locked = false },
                modifier = Modifier.align(Alignment.CenterStart).padding(12.dp)
                    .clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.6f))
            ) { Icon(Icons.Filled.LockOpen, "Unlock controls", tint = Color.White) }
        }

        // bottom controls
        AnimatedVisibility(showControls && !locked, modifier = Modifier.align(Alignment.BottomCenter)) {
            Column(
                Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.6f)).padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(fmt(if (seeking) (seekValue * duration).toLong() else position), color = Color.White, style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = if (seeking) seekValue else if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f,
                        onValueChange = { seeking = true; seekValue = it },
                        onValueChangeFinished = {
                            player.seekTo((seekValue * duration).toLong())
                            seeking = false
                        },
                        modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                    )
                    Text(fmt(duration), color = Color.White, style = MaterialTheme.typography.bodySmall)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                    IconButton(enabled = index > 0, onClick = { currentId = playlist[index - 1].id }) {
                        Icon(Icons.Filled.SkipPrevious, "Previous", tint = if (index > 0) Color.White else Color.Gray)
                    }
                    IconButton(onClick = { player.seekTo((player.currentPosition - 10_000).coerceAtLeast(0)) }) {
                        Icon(Icons.Filled.Replay10, "Back 10 seconds", tint = Color.White)
                    }
                    IconButton(onClick = { if (isPlaying) player.pause() else player.play() }, modifier = Modifier.size(56.dp)) {
                        Icon(if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, "Play / pause", tint = Color.White, modifier = Modifier.size(40.dp))
                    }
                    IconButton(onClick = {
                        val end = if (player.duration > 0) player.duration else Long.MAX_VALUE
                        player.seekTo((player.currentPosition + 10_000).coerceAtMost(end))
                    }) { Icon(Icons.Filled.Forward10, "Forward 10 seconds", tint = Color.White) }
                    IconButton(enabled = index >= 0 && index < playlist.size - 1, onClick = { currentId = playlist[index + 1].id }) {
                        Icon(Icons.Filled.SkipNext, "Next", tint = if (index >= 0 && index < playlist.size - 1) Color.White else Color.Gray)
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                    Box {
                        TextButton(onClick = { speedMenu = true }) {
                            Text("${SPEEDS[speedIdx]}x", color = Color.White)
                        }
                        DropdownMenu(expanded = speedMenu, onDismissRequest = { speedMenu = false }) {
                            SPEEDS.forEachIndexed { i, s ->
                                DropdownMenuItem(
                                    text = { Text(if (i == speedIdx) "✓ ${s}x" else "${s}x") },
                                    onClick = { speedIdx = i; speedMenu = false; hud = "Speed ${s}x" }
                                )
                            }
                        }
                    }
                    IconButton(onClick = {
                        orientIdx++
                        hud = when (orientIdx % 3) { 1 -> "Landscape"; 2 -> "Portrait"; else -> "Auto-rotate" }
                    }) { Icon(Icons.Filled.ScreenRotation, "Rotate screen", tint = Color.White) }
                    IconButton(onClick = {
                        resizeIdx = (resizeIdx + 1) % RESIZE_MODES.size
                        hud = RESIZE_LABELS[resizeIdx]
                    }) { Icon(Icons.Filled.AspectRatio, "Aspect ratio", tint = Color.White) }
                    IconButton(onClick = {
                        val i = ZOOM_STEPS.indexOfFirst { it >= zoom - 0.01f }.let { if (it < 0) 0 else it }
                        zoom = ZOOM_STEPS[(i + 1) % ZOOM_STEPS.size]
                        hud = "Zoom ${zoom}x"
                    }) { Icon(Icons.Filled.ZoomIn, "Zoom", tint = Color.White) }
                    IconButton(onClick = { loop = !loop; hud = if (loop) "Repeat on" else "Repeat off" }) {
                        Icon(if (loop) Icons.Filled.RepeatOne else Icons.Filled.Repeat, "Repeat", tint = if (loop) MaterialTheme.colorScheme.primary else Color.White)
                    }
                    IconButton(onClick = { muted = !muted; hud = if (muted) "Muted" else "Sound on" }) {
                        Icon(if (muted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp, "Mute", tint = Color.White)
                    }
                    IconButton(onClick = { locked = true; showControls = false; hud = "Controls locked" }) {
                        Icon(Icons.Filled.Lock, "Lock controls", tint = Color.White)
                    }
                }
            }
        }
    }
}
