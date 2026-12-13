package com.privacyvault.app.ui.bin

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.StickyNote2
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.privacyvault.app.domain.BinEntry
import com.privacyvault.app.domain.BinKind
import com.privacyvault.app.ui.components.ConfirmDialog
import com.privacyvault.app.ui.components.EmptyState
import com.privacyvault.app.ui.components.VaultTopBar
import com.privacyvault.app.ui.util.appViewModel
import com.privacyvault.app.ui.util.daysLeft

@Composable
fun BinScreen(onBack: () -> Unit) {
    val vm = appViewModel<BinViewModel>()
    val entries by vm.entries.collectAsStateWithLifecycle()
    var confirmEmpty by remember { mutableStateOf(false) }
    var confirmOne by remember { mutableStateOf<BinEntry?>(null) }

    Scaffold(
        topBar = {
            VaultTopBar("Bin", onBack, actions = {
                if (entries.isNotEmpty()) {
                    TextButton(onClick = { vm.restoreAll() }) { Text("Restore all") }
                    TextButton(onClick = { confirmEmpty = true }) { Text("Empty") }
                }
            })
        }
    ) { pad ->
        Column(Modifier.padding(pad)) {
            if (entries.isEmpty()) {
                EmptyState(Icons.Filled.Delete, "Bin is empty", "Deleted items stay here for 30 days before being erased for good.")
            } else {
                Text(
                    "Items are permanently deleted 30 days after they were moved here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
                LazyColumn {
                    items(entries, key = { "${it.kind}:${it.key}" }) { e ->
                        ListItem(
                            leadingContent = {
                                Icon(
                                    when (e.kind) {
                                        BinKind.NOTE -> Icons.Filled.StickyNote2
                                        BinKind.CONTACT -> Icons.Filled.Contacts
                                        else -> Icons.Filled.Description
                                    }, null
                                )
                            },
                            headlineContent = { Text(e.title, maxLines = 1) },
                            supportingContent = { Text("${e.subtitle} · ${daysLeft(e.deletedAt)} days left") },
                            trailingContent = {
                                Row {
                                    IconButton(onClick = { vm.restore(e) }) { Icon(Icons.Filled.Restore, "Restore") }
                                    IconButton(onClick = { confirmOne = e }) { Icon(Icons.Filled.DeleteForever, "Delete permanently") }
                                }
                            }
                        )
                        HorizontalDivider()
                    }
                }
            }
        }
    }

    if (confirmEmpty) {
        ConfirmDialog(
            "Empty Bin?", "Everything in the Bin will be permanently erased. This can't be undone.",
            "Empty", { vm.emptyBin() }, { confirmEmpty = false }
        )
    }
    confirmOne?.let { e ->
        ConfirmDialog(
            "Delete permanently?", "\"${e.title}\" will be erased for good.",
            "Delete", { vm.deleteForever(e) }, { confirmOne = null }
        )
    }
}
