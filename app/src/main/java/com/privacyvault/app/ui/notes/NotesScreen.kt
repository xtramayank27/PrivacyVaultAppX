package com.privacyvault.app.ui.notes

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.StickyNote2
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.privacyvault.app.domain.Note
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

private sealed interface NoteRow {
    data class Header(val text: String) : NoteRow
    data class Item(val note: Note) : NoteRow
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NotesScreen(onBack: () -> Unit, onOpen: (Long) -> Unit) {
    val vm = appViewModel<NotesViewModel>()
    val notes by vm.notes.collectAsStateWithLifecycle()
    val labels by vm.labels.collectAsStateWithLifecycle()
    val labelFilter by vm.labelFilter.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()
    val sort by vm.sort.collectAsStateWithLifecycle()
    val mode by vm.viewMode.collectAsStateWithLifecycle()
    var sortMenu by remember { mutableStateOf(false) }

    // if the last note of a label is gone, go back to "All"
    LaunchedEffect(labels, labelFilter) {
        val f = labelFilter
        if (f != null && labels.none { it.equals(f, ignoreCase = true) }) vm.labelFilter.value = null
    }

    val rows = remember(notes) {
        val pinned = notes.filter { it.pinned }
        val others = notes.filter { !it.pinned }
        val headers = pinned.isNotEmpty() && others.isNotEmpty()
        buildList<NoteRow> {
            if (headers) add(NoteRow.Header("PINNED"))
            pinned.forEach { add(NoteRow.Item(it)) }
            if (headers) add(NoteRow.Header("OTHERS"))
            others.forEach { add(NoteRow.Item(it)) }
        }
    }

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
            SearchField(query, { vm.query.value = it }, "Search notes and labels")
            if (labels.isNotEmpty()) {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = labelFilter == null,
                        onClick = { vm.labelFilter.value = null },
                        label = { Text("All") }
                    )
                    labels.forEach { l ->
                        FilterChip(
                            selected = labelFilter.equals(l, ignoreCase = true),
                            onClick = { vm.labelFilter.value = if (labelFilter.equals(l, ignoreCase = true)) null else l },
                            label = { Text(l) }
                        )
                    }
                }
            }
            if (notes.isEmpty()) {
                EmptyState(
                    Icons.Filled.StickyNote2,
                    if (query.isBlank() && labelFilter == null) "No notes yet" else "No matches",
                    "Notes are encrypted on this phone and saved automatically. Pin important ones, add labels and checklists."
                )
            } else {
                LazyVerticalStaggeredGrid(
                    columns = StaggeredGridCells.Fixed(if (mode == 0) 2 else 1),
                    contentPadding = PaddingValues(12.dp, 4.dp, 12.dp, 88.dp),
                    verticalItemSpacing = 8.dp,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(
                        rows,
                        key = { r ->
                            when (r) {
                                is NoteRow.Header -> "h_" + r.text
                                is NoteRow.Item -> "n_" + r.note.id
                            }
                        },
                        span = { r ->
                            if (r is NoteRow.Header) StaggeredGridItemSpan.FullLine else StaggeredGridItemSpan.SingleLane
                        }
                    ) { r ->
                        when (r) {
                            is NoteRow.Header -> Text(
                                r.text,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 4.dp, top = 6.dp)
                            )
                            is NoteRow.Item -> NoteCard(r.note, mode) { onOpen(r.note.id) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NoteCard(n: Note, mode: Int, onClick: () -> Unit) {
    val (bg, fg) = noteColors(n.color)
    val lines = remember(n.body) { n.body.lines() }
    val total = lines.count { it.startsWith("☐ ") || it.startsWith("☑ ") }
    val done = lines.count { it.startsWith("☑ ") }
    Card(
        onClick = onClick,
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
                    Spacer(Modifier.weight(1f))
                }
                if (n.pinned) Icon(Icons.Filled.Bookmark, "Pinned", tint = fg, modifier = Modifier.size(18.dp))
            }
            if (n.body.isNotBlank()) {
                Text(
                    n.body, style = MaterialTheme.typography.bodyMedium, color = fg,
                    maxLines = if (mode == 0) 8 else 4, overflow = TextOverflow.Ellipsis
                )
            }
            if (total > 0) {
                Text(
                    "☑ $done of $total done", style = MaterialTheme.typography.labelMedium,
                    color = fg.copy(alpha = 0.75f), modifier = Modifier.padding(top = 6.dp)
                )
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (n.label.isNotBlank()) {
                    Text(
                        n.label, style = MaterialTheme.typography.labelSmall, color = fg,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .background(fg.copy(alpha = 0.12f), RoundedCornerShape(50))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
                Spacer(Modifier.weight(1f))
                Text(
                    formatDate(n.updatedAt), style = MaterialTheme.typography.labelSmall,
                    color = fg.copy(alpha = 0.6f), maxLines = 1
                )
            }
        }
    }
}
