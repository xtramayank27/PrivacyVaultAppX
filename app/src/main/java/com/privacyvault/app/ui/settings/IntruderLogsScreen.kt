package com.privacyvault.app.ui.settings

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.privacyvault.app.domain.IntruderLog
import com.privacyvault.app.ui.components.EmptyState
import com.privacyvault.app.ui.components.VaultTopBar
import com.privacyvault.app.ui.util.appViewModel
import com.privacyvault.app.ui.util.formatDate

@Composable
fun IntruderLogsScreen(onBack: () -> Unit) {
    val vm = appViewModel<IntruderViewModel>()
    val logs by vm.logs.collectAsStateWithLifecycle()

    Scaffold(topBar = { VaultTopBar("Intruder Logs", onBack) }) { pad ->
        if (logs.isEmpty()) {
            EmptyState(
                Icons.Filled.CameraAlt, "No break-in attempts",
                "A silent front-camera photo is saved here after 3 wrong PIN entries.",
                Modifier.padding(pad)
            )
        } else {
            LazyColumn(Modifier.padding(pad), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
                items(logs, key = { it.id }) { log ->
                    LogCard(log, vm)
                }
            }
        }
    }
}

@Composable
private fun LogCard(log: IntruderLog, vm: IntruderViewModel) {
    val bmp by produceState<Bitmap?>(null, log.id) { value = vm.bitmap(log.id) }
    Card(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        Column {
            Box(Modifier.fillMaxWidth().height(240.dp), contentAlignment = Alignment.Center) {
                bmp?.let {
                    Image(
                        it.asImageBitmap(), null,
                        Modifier.fillMaxWidth().height(240.dp).clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Crop
                    )
                } ?: Icon(Icons.Filled.CameraAlt, null, Modifier.size(48.dp))
            }
            Row(Modifier.padding(start = 16.dp, end = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Wrong PIN ×3 · ${formatDate(log.takenAt)}",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { vm.delete(log.id) }) { Icon(Icons.Filled.Delete, "Delete") }
            }
        }
    }
}
