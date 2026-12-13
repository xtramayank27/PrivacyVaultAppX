package com.privacyvault.app.ui.notes

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.privacyvault.app.ui.components.VaultTopBar
import com.privacyvault.app.ui.util.appViewModel

@Composable
fun NoteEditorScreen(noteId: Long, onBack: () -> Unit) {
    val vm = appViewModel<NotesViewModel>()
    var loaded by remember { mutableStateOf(noteId == 0L) }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf(TextFieldValue("")) }
    var color by remember { mutableIntStateOf(0) }
    var pinned by remember { mutableStateOf(false) }

    LaunchedEffect(noteId) {
        if (noteId != 0L) {
            vm.get(noteId)?.let {
                title = it.title
                body = TextFieldValue(it.body)
                color = it.color
                pinned = it.pinned
            }
            loaded = true
        }
    }

    fun saveAndExit() {
        if (loaded) vm.save(noteId, title, body.text, color, pinned)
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

    BackHandler { saveAndExit() }

    val (bg, fg) = noteColors(color)
    val words = body.text.split(Regex("\\s+")).count { it.isNotBlank() }

    Scaffold(
        containerColor = bg,
        topBar = {
            VaultTopBar("", onBack = { saveAndExit() }, actions = {
                IconButton(onClick = { pinned = !pinned }) {
                    Icon(Icons.Filled.Bookmark, if (pinned) "Unpin" else "Pin", tint = if (pinned) MaterialTheme.colorScheme.primary else fg)
                }
                IconButton(onClick = { toggleChecklist() }) { Icon(Icons.Filled.CheckBox, "Checklist") }
                if (noteId != 0L) {
                    IconButton(onClick = { vm.trash(noteId); onBack() }) { Icon(Icons.Filled.Delete, "Move to Bin") }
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
            TextField(
                value = body, onValueChange = { body = it },
                placeholder = { Text("Note — tap ☑ above to make a checklist") },
                colors = fieldColors, modifier = Modifier.fillMaxWidth().weight(1f)
            )
            Text(
                "$words words · ${body.text.length} characters",
                style = MaterialTheme.typography.labelSmall, color = fg.copy(alpha = 0.6f),
                modifier = Modifier.padding(16.dp).align(Alignment.End)
            )
        }
    }
}
