package com.privacyvault.app.ui.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Notes
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.privacyvault.app.domain.LinkItem
import com.privacyvault.app.domain.LinkType
import com.privacyvault.app.ui.components.ConfirmDialog
import com.privacyvault.app.ui.components.EmptyState
import com.privacyvault.app.ui.components.VaultTopBar
import com.privacyvault.app.ui.util.appViewModel
import com.privacyvault.app.ui.util.armGuard

private data class Preset(val label: String, val type: Int, val title: String, val value: String)

private val PRESETS = listOf(
    Preset("Developer name", LinkType.TEXT, "Developer", ""),
    Preset("UPI support", LinkType.UPI, "UPI support", ""),
    Preset("Website", LinkType.URL, "Website", "https://"),
    Preset("GitHub", LinkType.URL, "GitHub", "https://github.com/"),
    Preset("Telegram", LinkType.URL, "Telegram", "https://t.me/"),
    Preset("Instagram", LinkType.URL, "Instagram", "https://instagram.com/"),
    Preset("YouTube", LinkType.URL, "YouTube", "https://youtube.com/"),
    Preset("Email", LinkType.EMAIL, "Email", ""),
    Preset("Phone", LinkType.PHONE, "Phone", "")
)

private val TYPE_LABELS = listOf(
    LinkType.URL to "Link", LinkType.UPI to "UPI ID", LinkType.PHONE to "Phone", LinkType.EMAIL to "Email", LinkType.TEXT to "Text"
)

private fun typeIcon(type: Int): ImageVector = when (type) {
    LinkType.URL -> Icons.Filled.Link
    LinkType.UPI -> Icons.Filled.AccountBalanceWallet
    LinkType.PHONE -> Icons.Filled.Call
    LinkType.EMAIL -> Icons.Filled.Email
    else -> Icons.Filled.Notes
}

private fun launch(ctx: Context, intent: Intent) {
    ctx.armGuard()
    try {
        ctx.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(ctx, "No app found to open this", Toast.LENGTH_SHORT).show()
    }
}

private fun openLink(ctx: Context, item: LinkItem) {
    when (item.type) {
        LinkType.URL -> {
            val url = if (item.value.contains("://")) item.value else "https://${item.value}"
            launch(ctx, Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
        LinkType.UPI -> {
            val uri = Uri.parse("upi://pay").buildUpon()
                .appendQueryParameter("pa", item.value)
                .appendQueryParameter("pn", item.title)
                .appendQueryParameter("cu", "INR")
                .build()
            launch(ctx, Intent(Intent.ACTION_VIEW, uri))
        }
        LinkType.PHONE -> launch(ctx, Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(item.value))))
        LinkType.EMAIL -> launch(ctx, Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + Uri.encode(item.value))))
    }
}

/** A private folder for your own links, UPI IDs, contacts and text notes (developer name, support links, ...). All encrypted. */
@Composable
fun LinksScreen(onBack: () -> Unit) {
    val vm = appViewModel<LinksViewModel>()
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val links by vm.links.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<LinkItem?>(null) }
    var showAdd by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<LinkItem?>(null) }

    Scaffold(
        topBar = { VaultTopBar("Links & Notes", onBack) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAdd = true },
                icon = { Icon(Icons.Filled.Add, null) },
                text = { Text("Add") }
            )
        }
    ) { pad ->
        if (links.isEmpty()) {
            EmptyState(
                Icons.Filled.Link, "Nothing here yet",
                "Save your developer name, UPI support ID, social links, phone numbers or any text. Everything is encrypted.",
                Modifier.padding(pad)
            )
        } else {
            LazyColumn(
                Modifier.padding(pad), contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(links, key = { it.id }) { item ->
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    Modifier.size(40.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) { Icon(typeIcon(item.type), null, tint = MaterialTheme.colorScheme.onPrimaryContainer) }
                                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                    Text(item.title.ifBlank { "Untitled" }, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(item.value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            if (item.note.isNotBlank()) {
                                Text(item.note, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
                            }
                            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (item.type != LinkType.TEXT) {
                                    AssistChip(
                                        onClick = { openLink(ctx, item) },
                                        label = { Text(when (item.type) { LinkType.UPI -> "Pay"; LinkType.PHONE -> "Call"; LinkType.EMAIL -> "Email"; else -> "Open" }) },
                                        leadingIcon = { Icon(Icons.Filled.OpenInNew, null, Modifier.size(18.dp)) }
                                    )
                                }
                                AssistChip(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(item.value))
                                        Toast.makeText(ctx, "Copied", Toast.LENGTH_SHORT).show()
                                    },
                                    label = { Text("Copy") },
                                    leadingIcon = { Icon(Icons.Filled.ContentCopy, null, Modifier.size(18.dp)) }
                                )
                                Spacer(Modifier.weight(1f))
                                IconButton(onClick = { editing = item }) { Icon(Icons.Filled.Edit, "Edit") }
                                IconButton(onClick = { deleting = item }) { Icon(Icons.Filled.Delete, "Delete") }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) LinkDialog(null, onDismiss = { showAdd = false }) { type, t, v, n -> vm.save(0L, type, t, v, n) }
    editing?.let { e -> LinkDialog(e, onDismiss = { editing = null }) { type, t, v, n -> vm.save(e.id, type, t, v, n) } }
    deleting?.let { d ->
        ConfirmDialog("Delete this entry?", "\"${d.title}\" will be removed permanently.", "Delete", { vm.delete(d.id) }, { deleting = null })
    }
}

@Composable
private fun LinkDialog(initial: LinkItem?, onDismiss: () -> Unit = {}, onSave: (Int, String, String, String) -> Unit) {
    var type by remember { mutableIntStateOf(initial?.type ?: LinkType.URL) }
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var value by remember { mutableStateOf(initial?.value ?: "") }
    var note by remember { mutableStateOf(initial?.note ?: "") }
    val hint = when (type) {
        LinkType.URL -> "Link (https://...)"
        LinkType.UPI -> "UPI ID (name@bank)"
        LinkType.PHONE -> "Phone number"
        LinkType.EMAIL -> "Email address"
        else -> "Text"
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add entry" else "Edit entry") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (initial == null) {
                    Text("Quick add", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(PRESETS) { p ->
                            AssistChip(onClick = { type = p.type; title = p.title; value = p.value }, label = { Text(p.label) })
                        }
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(TYPE_LABELS) { (t, label) ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(label) })
                    }
                }
                OutlinedTextField(title, { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value, { value = it }, label = { Text(hint) }, singleLine = type != LinkType.TEXT, minLines = if (type == LinkType.TEXT) 3 else 1,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = when (type) {
                            LinkType.PHONE -> KeyboardType.Phone
                            LinkType.EMAIL -> KeyboardType.Email
                            LinkType.URL -> KeyboardType.Uri
                            else -> KeyboardType.Text
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(note, { note = it }, label = { Text("Note (optional)") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(
                enabled = title.isNotBlank() || value.isNotBlank(),
                onClick = { onSave(type, title, value, note); onDismiss() }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
