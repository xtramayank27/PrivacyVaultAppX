package com.privacyvault.app.ui.media

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.RotateLeft
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.privacyvault.app.domain.Category
import com.privacyvault.app.ui.components.VaultTopBar
import com.privacyvault.app.ui.util.vaultApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

private val ASPECT_LABELS = listOf("Original", "1:1", "4:3", "3:4", "16:9", "9:16")
private val ASPECT_VALUES = listOf<Float?>(null, 1f, 4f / 3f, 3f / 4f, 16f / 9f, 9f / 16f)
private val FILTER_LABELS = listOf("None", "B&W", "Sepia", "Vivid", "Cool", "Warm", "Fade", "Noir", "Invert")

private fun matrixOf(vararg v: Float) = ColorMatrix(floatArrayOf(*v))

private fun filterMatrix(index: Int): ColorMatrix = when (index) {
    1 -> ColorMatrix().apply { setSaturation(0f) }
    2 -> matrixOf(
        0.393f, 0.769f, 0.189f, 0f, 0f,
        0.349f, 0.686f, 0.168f, 0f, 0f,
        0.272f, 0.534f, 0.131f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f
    )
    3 -> ColorMatrix().apply { setSaturation(1.6f) }
    4 -> matrixOf(1f, 0f, 0f, 0f, -8f, 0f, 1f, 0f, 0f, 2f, 0f, 0f, 1f, 0f, 22f, 0f, 0f, 0f, 1f, 0f)
    5 -> matrixOf(1f, 0f, 0f, 0f, 22f, 0f, 1f, 0f, 0f, 6f, 0f, 0f, 1f, 0f, -14f, 0f, 0f, 0f, 1f, 0f)
    6 -> matrixOf(0.85f, 0f, 0f, 0f, 30f, 0f, 0.85f, 0f, 0f, 30f, 0f, 0f, 0.85f, 0f, 30f, 0f, 0f, 0f, 1f, 0f)
    7 -> matrixOf(
        1.5f * 0.213f, 1.5f * 0.715f, 1.5f * 0.072f, 0f, -45f,
        1.5f * 0.213f, 1.5f * 0.715f, 1.5f * 0.072f, 0f, -45f,
        1.5f * 0.213f, 1.5f * 0.715f, 1.5f * 0.072f, 0f, -45f,
        0f, 0f, 0f, 1f, 0f
    )
    8 -> matrixOf(-1f, 0f, 0f, 0f, 255f, 0f, -1f, 0f, 0f, 255f, 0f, 0f, -1f, 0f, 255f, 0f, 0f, 0f, 1f, 0f)
    else -> ColorMatrix()
}

/** filter first, then saturation, then contrast/brightness. b: -0.5..0.5, c: 0.5..1.8, s: 0..2 */
private fun buildMatrix(filter: Int, b: Float, c: Float, s: Float): ColorMatrix {
    val m = ColorMatrix()
    m.postConcat(filterMatrix(filter))
    m.postConcat(ColorMatrix().apply { setSaturation(s) })
    val off = (0.5f * (1f - c) + b) * 255f
    m.postConcat(matrixOf(c, 0f, 0f, 0f, off, 0f, c, 0f, 0f, off, 0f, 0f, c, 0f, off, 0f, 0f, 0f, 1f, 0f))
    return m
}

private fun applyGeometry(src: Bitmap, quarterTurns: Int, flipH: Boolean, flipV: Boolean, aspect: Float?): Bitmap {
    var b = src
    val turns = ((quarterTurns % 4) + 4) % 4
    if (turns != 0 || flipH || flipV) {
        val m = Matrix()
        if (turns != 0) m.postRotate(90f * turns)
        if (flipH) m.postScale(-1f, 1f)
        if (flipV) m.postScale(1f, -1f)
        b = Bitmap.createBitmap(b, 0, 0, b.width, b.height, m, true)
    }
    if (aspect != null) {
        val w = b.width
        val h = b.height
        val cur = w.toFloat() / h
        val nw: Int
        val nh: Int
        if (cur > aspect) {
            nh = h
            nw = (h * aspect).toInt().coerceIn(1, w)
        } else {
            nw = w
            nh = (w / aspect).toInt().coerceIn(1, h)
        }
        b = Bitmap.createBitmap(b, (w - nw) / 2, (h - nh) / 2, nw, nh)
    }
    return b
}

private fun scaleToMax(b: Bitmap, max: Int): Bitmap {
    val m = maxOf(b.width, b.height)
    if (m <= max) return b
    val f = max.toFloat() / m
    return Bitmap.createScaledBitmap(b, (b.width * f).toInt().coerceAtLeast(1), (b.height * f).toInt().coerceAtLeast(1), true)
}

/** Crop (aspect), rotate, flip, brightness/contrast/saturation and 8 filters. Saves as a copy or replaces the original. */
@Composable
fun PhotoEditorScreen(id: String, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val container = ctx.vaultApp().container
    val repo = container.repo
    val scope = rememberCoroutineScope()

    val original by produceState<Bitmap?>(null, id) { value = repo.fullImage(id) }
    val itemName by produceState("photo", id) {
        value = repo.files(container.session.space(), Category.MEDIA).first().firstOrNull { it.id == id }?.name ?: "photo"
    }
    val preview = remember(original) { original?.let { scaleToMax(it, 1280) } }

    var turns by remember { mutableIntStateOf(0) }
    var flipH by remember { mutableStateOf(false) }
    var flipV by remember { mutableStateOf(false) }
    var aspectIdx by remember { mutableIntStateOf(0) }
    var brightness by remember { mutableFloatStateOf(0f) }
    var contrast by remember { mutableFloatStateOf(1f) }
    var saturation by remember { mutableFloatStateOf(1f) }
    var filterIdx by remember { mutableIntStateOf(0) }
    var tab by remember { mutableIntStateOf(0) }
    var saving by remember { mutableStateOf(false) }
    var saveMenu by remember { mutableStateOf(false) }

    val matrix = buildMatrix(filterIdx, brightness, contrast, saturation)
    val shown = remember(preview, turns, flipH, flipV, aspectIdx) {
        preview?.let { applyGeometry(it, turns, flipH, flipV, ASPECT_VALUES[aspectIdx]) }
    }

    fun reset() {
        turns = 0; flipH = false; flipV = false; aspectIdx = 0
        brightness = 0f; contrast = 1f; saturation = 1f; filterIdx = 0
    }

    fun save(replace: Boolean) {
        val src = original ?: return
        saving = true
        val t = turns; val fh = flipH; val fv = flipV; val asp = ASPECT_VALUES[aspectIdx]
        val m = buildMatrix(filterIdx, brightness, contrast, saturation)
        val base = itemName.substringBeforeLast('.', itemName)
        container.appScope.launch {
            try {
                val bytes = withContext(Dispatchers.Default) {
                    val geo = applyGeometry(src, t, fh, fv, asp)
                    val out = Bitmap.createBitmap(geo.width, geo.height, Bitmap.Config.ARGB_8888)
                    val paint = Paint().apply { colorFilter = ColorMatrixColorFilter(m) }
                    Canvas(out).drawBitmap(geo, 0f, 0f, paint)
                    ByteArrayOutputStream().also { out.compress(Bitmap.CompressFormat.JPEG, 92, it) }.toByteArray()
                }
                repo.saveEditedImage(bytes, "${base}_edited.jpg", container.session.space(), if (replace) id else null)
                withContext(Dispatchers.Main) {
                    Toast.makeText(ctx, if (replace) "Photo replaced ✓" else "Saved as a new photo ✓", Toast.LENGTH_SHORT).show()
                    saving = false
                    onBack()
                }
            } catch (e: Throwable) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(ctx, "Could not save the edit", Toast.LENGTH_SHORT).show()
                    saving = false
                }
            }
        }
    }

    Scaffold(
        topBar = {
            VaultTopBar("Edit photo", onBack, actions = {
                IconButton(onClick = { reset() }) { Icon(Icons.Filled.Restore, "Reset") }
                IconButton(onClick = { saveMenu = true }, enabled = !saving && original != null) { Icon(Icons.Filled.Check, "Save") }
                DropdownMenu(expanded = saveMenu, onDismissRequest = { saveMenu = false }) {
                    DropdownMenuItem(text = { Text("Save as new photo") }, onClick = { saveMenu = false; save(false) })
                    DropdownMenuItem(text = { Text("Replace original") }, onClick = { saveMenu = false; save(true) })
                }
            })
        }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxWidth().background(Color.Black), contentAlignment = Alignment.Center) {
                val s = shown
                if (s == null) {
                    CircularProgressIndicator()
                } else {
                    Image(
                        bitmap = s.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Fit,
                        colorFilter = ColorFilter.colorMatrix(androidx.compose.ui.graphics.ColorMatrix(matrix.array)),
                        modifier = Modifier.fillMaxSize().padding(8.dp)
                    )
                }
                if (saving) CircularProgressIndicator()
            }

            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Crop & rotate", "Adjust", "Filters").forEachIndexed { i, label ->
                    FilterChip(selected = tab == i, onClick = { tab = i }, label = { Text(label) })
                }
            }

            Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
                when (tab) {
                    0 -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { turns -= 1 }) { Icon(Icons.Filled.RotateLeft, "Rotate left") }
                            IconButton(onClick = { turns += 1 }) { Icon(Icons.Filled.RotateRight, "Rotate right") }
                            IconButton(onClick = { flipH = !flipH }) { Icon(Icons.Filled.Flip, "Flip horizontally") }
                            Text("Flip ↔", style = MaterialTheme.typography.labelMedium)
                            IconButton(onClick = { flipV = !flipV }) {
                                Icon(Icons.Filled.Flip, "Flip vertically", modifier = Modifier.padding(0.dp))
                            }
                            Text("Flip ↕", style = MaterialTheme.typography.labelMedium)
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            itemsIndexed(ASPECT_LABELS) { i, label ->
                                FilterChip(selected = aspectIdx == i, onClick = { aspectIdx = i }, label = { Text(label) })
                            }
                        }
                    }
                    1 -> {
                        Text("Brightness", style = MaterialTheme.typography.labelMedium)
                        Slider(value = brightness, onValueChange = { brightness = it }, valueRange = -0.5f..0.5f)
                        Text("Contrast", style = MaterialTheme.typography.labelMedium)
                        Slider(value = contrast, onValueChange = { contrast = it }, valueRange = 0.5f..1.8f)
                        Text("Saturation", style = MaterialTheme.typography.labelMedium)
                        Slider(value = saturation, onValueChange = { saturation = it }, valueRange = 0f..2f)
                    }
                    else -> {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            itemsIndexed(FILTER_LABELS) { i, label ->
                                FilterChip(selected = filterIdx == i, onClick = { filterIdx = i }, label = { Text(label) })
                            }
                        }
                    }
                }
            }
        }
    }
}
