package com.privacyvault.app.ui.notes

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.StickyNote2
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.privacyvault.app.ui.components.EmptyState
import com.privacyvault.app.ui.components.SearchField
import com.privacyvault.app.ui.components.VaultTopBar
import com.privacyvault.app.ui.util.appViewModel
import com.privacyvault.app.ui.util.formatDate

private val NotePastels = listOf(
    Color(0xFFFFF59D), Color(0xFFA5D6A7), Color(0xFF90CAF9),
    Color(0xFFF48FB1), Color(0xFFCE93D8), Color(0xFFFFCC80)
)
val NoteInk = Color(0xFF1B1B1B)

/** Index 0 = no color tag (theme surface); 1..6 = Keep-style pastel tags. Returns (background, text). */
@Composable
fun noteColors(index: Int): Pair<Color, Color> =
    if (index in 1..NotePastels.size) NotePastels[index - 1] to NoteInk
    else MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant

const val NOTE_COLOR_COUNT = 7

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NotesScreen(onBack: () -> Unit, onOpen: (Long) -> Unit) {
    val vm = appViewModel<NotesViewModel>()
    val notes by vm.notes.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()
    val sort by vm.sort.collectAsStateWithLifecycle()
    val mode by vm.viewMode.collectAsStateWithLifecycle()
    var sortMenu by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            VaultTopBar("Secure Notes", onBack, actions = {
                IconButton(onClick = { vm.cycleView() }) {
                    Icon(if (mode == 0) Icons.Filled.ViewList else Icons.Filled.GridView, "Change view")
                }
                IconButton(onClick = { sortMenu = true }) { Icon(Icons.AutoMirrored.Filled.Sort, "Sort") }
                DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                    NoteSort.values().forEach { s ->
                        DropdownMenuItem(
                            text = { Text(if (s == sort) "✓ ${s.label}" else s.label) },
                            onClick = { vm.sort.value = s; sortMenu = false }
                        )
                    }
                }
            })
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { onOpen(0L) },
                icon = { Icon(Icons.Filled.Add, null) },
                text = { Text("New note") }
            )
        }
    ) { pad ->
        Column(Modifier.padding(pad)) {
            SearchField(query, { vm.query.value = it }, "Search notes")
            if (notes.isEmpty()) {
                EmptyState(
                    Icons.Filled.StickyNote2,
                    if (query.isBlank()) "No notes yet" else "No matches",
                    "Notes are encrypted. Pin important ones, add checklists and color tags."
                )
            } else {
                LazyVerticalStaggeredGrid(
                    columns = StaggeredGridCells.Fixed(if (mode == 0) 2 else 1),
                    contentPadding = PaddingValues(12.dp, 4.dp, 12.dp, 88.dp),
                    verticalItemSpacing = 8.dp,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(notes, key = { it.id }) { n ->
                        val (bg, fg) = noteColors(n.color)
                        Card(
                            onClick = { onOpen(n.id) },
                            colors = CardDefaults.cardColors(containerColor = bg),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.Top) {
                                    if (n.title.isNotBlank()) {
                                        Text(
                                            n.title, style = MaterialTheme.typography.titleMedium, color = fg,
                                            maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
                                        )
                                    } else {
                                        androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                                    }
                                    if (n.pinned) Icon(Icons.Filled.Bookmark, "Pinned", tint = fg, modifier = Modifier.size(18.dp))
                                }
                                if (n.body.isNotBlank()) {
                                    Text(n.body, style = MaterialTheme.typography.bodyMedium, color = fg, maxLines = if (mode == 0) 8 else 4, overflow = TextOverflow.Ellipsis)
                                }
                                Text(
                                    formatDate(n.updatedAt), style = MaterialTheme.typography.labelSmall,
                                    color = fg.copy(alpha = 0.6f), modifier = Modifier.padding(top = 8.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
