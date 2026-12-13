package com.privacyvault.app.ui.notes

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.privacyvault.app.ui.components.VaultTopBar
import com.privacyvault.app.ui.util.appViewModel
import com.privacyvault.app.ui.util.armGuard
import kotlinx.coroutines.delay

/** Everything the user can change in a note. Compared to know whether anything still needs saving. */
private data class NoteDraft(
    val title: String,
    val body: String,
    val color: Int,
    val pinned: Boolean,
    val label: String
)

@Composable
fun NoteEditorScreen(noteId: Long, onBack: () -> Unit) {
    val vm = appViewModel<NotesViewModel>()
    val ctx = LocalContext.current
    val allLabels by vm.labels.collectAsStateWithLifecycle()

    val ref = remember { NoteRef(noteId) }
    val space = remember { vm.space() }

    var loaded by remember { mutableStateOf(noteId == 0L) }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf(TextFieldValue("")) }
    var color by remember { mutableIntStateOf(0) }
    var pinned by remember { mutableStateOf(false) }
    var label by remember { mutableStateOf("") }
    var lastSaved by remember {
        mutableStateOf<NoteDraft?>(if (noteId == 0L) NoteDraft("", "", 0, false, "") else null)
    }
    var showSaved by remember { mutableStateOf(false) }
    var discarded by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }

    LaunchedEffect(noteId) {
        if (noteId != 0L) {
            val n = vm.get(noteId)
            if (n != null) {
                title = n.title
                body = TextFieldValue(n.body)
                color = n.color
                pinned = n.pinned
                label = n.label
                lastSaved = NoteDraft(n.title, n.body, n.color, n.pinned, n.label.trim())
            } else {
                lastSaved = NoteDraft("", "", 0, false, "")
            }
            loaded = true
        }
    }

    val draft = NoteDraft(title, body.text, color, pinned, label.trim())
    val latestDraft by rememberUpdatedState(draft)

    fun persist(d: NoteDraft) {
        vm.save(ref, space, d.title, d.body, d.color, d.pinned, d.label)
        lastSaved = d
    }

    // Auto-save: 1.2 s after you stop typing. Nothing is lost if the vault locks while you write.
    LaunchedEffect(draft, loaded) {
        if (!loaded || discarded || draft == lastSaved) return@LaunchedEffect
        showSaved = false
        delay(1200)
        persist(draft)
        showSaved = true
    }

    // Last chance: when this screen goes away for ANY reason (back, auto-lock, shake-to-lock), save what is pending.
    DisposableEffect(Unit) {
        onDispose {
            val d = latestDraft
            if (loaded && !discarded && d != lastSaved) persist(d)
        }
    }

    fun saveAndExit() {
        if (loaded && !discarded && draft != lastSaved) persist(draft)
        onBack()
    }

    /** Cycles the current line: plain → ☐ item → ☑ done → plain. */
    fun toggleChecklist() {
        val text = body.text
        val sel = body.selection.start.coerceIn(0, text.length)
        val lineStart = if (sel == 0) 0 else text.lastIndexOf('\n', sel - 1).let { if (it < 0) 0 else it + 1 }
        val lineEnd = text.indexOf('\n', sel).let { if (it < 0) text.length else it }
        val line = text.substring(lineStart, lineEnd)
        val newLine = when {
            line.startsWith("☐ ") -> "☑ " + line.drop(2)
            line.startsWith("☑ ") -> line.drop(2)
            else -> "☐ $line"
        }
        val newText = text.substring(0, lineStart) + newLine + text.substring(lineEnd)
        val cursor = (sel + newLine.length - line.length).coerceIn(0, newText.length)
        body = TextFieldValue(newText, TextRange(cursor))
    }

    /** Pressing Enter on a checklist line starts the next ☐ item; Enter on an empty item ends the list. */
    fun onBodyChange(nv: TextFieldValue) {
        val old = body.text
        val pos = nv.selection.start
        if (nv.selection.collapsed && nv.text.length == old.length + 1 && pos > 0 && pos <= nv.text.length && nv.text[pos - 1] == '\n') {
            val prevStart = if (pos < 2) 0 else nv.text.lastIndexOf('\n', pos - 2).let { if (it < 0) 0 else it + 1 }
            val prev = nv.text.substring(prevStart, pos - 1)
            if (prev.startsWith("☐ ") || prev.startsWith("☑ ")) {
                if (prev.length <= 2) {
                    val t = nv.text.removeRange(prevStart, pos)
                    body = TextFieldValue(t, TextRange(prevStart))
                } else {
                    val t = nv.text.substring(0, pos) + "☐ " + nv.text.substring(pos)
                    body = TextFieldValue(t, TextRange(pos + 2))
                }
                return
            }
        }
        body = nv
    }

    fun share() {
        val text = (if (title.isNotBlank()) title.trim() + "\n\n" else "") + body.text
        if (text.isBlank()) return
        ctx.armGuard()
        try {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
            ctx.startActivity(Intent.createChooser(send, "Share note"))
        } catch (e: Exception) {
            Toast.makeText(ctx, "Nothing can handle this", Toast.LENGTH_SHORT).show()
        }
    }

    BackHandler { saveAndExit() }

    val (bg, fg) = noteColors(color)
    val words = body.text.split(Regex("\\s+")).count { it.isNotBlank() }
    val suggestions = allLabels.filter { !it.equals(label.trim(), ignoreCase = true) }.take(8)

    Scaffold(
        containerColor = bg,
        topBar = {
            VaultTopBar("", onBack = { saveAndExit() }, actions = {
                IconButton(onClick = { pinned = !pinned }) {
                    Icon(Icons.Filled.Bookmark, if (pinned) "Unpin" else "Pin", tint = if (pinned) MaterialTheme.colorScheme.primary else fg)
                }
                IconButton(onClick = { toggleChecklist() }) { Icon(Icons.Filled.CheckBox, "Checklist") }
                IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "More") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text("Share as text") },
                        leadingIcon = { Icon(Icons.Filled.Share, null) },
                        onClick = { menu = false; share() }
                    )
                    DropdownMenuItem(
                        text = { Text("Make a copy") },
                        leadingIcon = { Icon(Icons.Filled.ContentCopy, null) },
                        onClick = {
                            menu = false
                            vm.duplicate(space, title, body.text, color, label)
                            Toast.makeText(ctx, "Copy added to your notes", Toast.LENGTH_SHORT).show()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Move to Bin") },
                        leadingIcon = { Icon(Icons.Filled.Delete, null) },
                        onClick = {
                            menu = false
                            discarded = true
                            vm.trash(ref)
                            onBack()
                        }
                    )
                }
            })
        }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (i in 0 until NOTE_COLOR_COUNT) {
                    val (c, _) = noteColors(i)
                    Spacer(
                        Modifier.size(28.dp).background(c, CircleShape)
                            .border(if (i == color) 3.dp else 1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                            .clickable { color = i }
                    )
                }
            }
            val fieldColors = TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                focusedTextColor = fg, unfocusedTextColor = fg, cursorColor = fg,
                focusedPlaceholderColor = fg.copy(alpha = 0.5f), unfocusedPlaceholderColor = fg.copy(alpha = 0.5f)
            )
            TextField(
                value = title, onValueChange = { title = it },
                placeholder = { Text("Title") }, singleLine = true,
                textStyle = MaterialTheme.typography.titleLarge,
                colors = fieldColors, modifier = Modifier.fillMaxWidth()
            )
            // label (tag) + quick picks from labels you already use
            Row(Modifier.padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Sell, null, tint = fg.copy(alpha = 0.6f), modifier = Modifier.size(18.dp))
                TextField(
                    value = label, onValueChange = { if (it.length <= 24) label = it },
                    placeholder = { Text("Add label (Work, Bank, Ideas…)") }, singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium,
                    colors = fieldColors, modifier = Modifier.weight(1f)
                )
            }
            if (suggestions.isNotEmpty()) {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    suggestions.forEach { s ->
                        SuggestionChip(onClick = { label = s }, label = { Text(s) })
                    }
                }
            }
            TextField(
                value = body, onValueChange = { onBodyChange(it) },
                placeholder = { Text("Write here… tap ☑ above for a checklist; Enter keeps the list going") },
                colors = fieldColors, modifier = Modifier.fillMaxWidth().weight(1f)
            )
            Text(
                (if (showSaved) "Saved · " else "") + "$words words · ${body.text.length} characters",
                style = MaterialTheme.typography.labelSmall, color = fg.copy(alpha = 0.6f),
                modifier = Modifier.padding(16.dp).align(Alignment.End)
            )
        }
    }
}
