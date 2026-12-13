package com.privacyvault.app.ui.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.privacyvault.app.di.AppContainer
import com.privacyvault.app.domain.Note
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class NoteSort(val label: String) {
    UPDATED("Last edited"), CREATED("Date created"), TITLE("Title (A–Z)")
}

/** Remembers the id of the note being edited, so auto-save never creates the same note twice. */
class NoteRef(@Volatile var id: Long)

@OptIn(ExperimentalCoroutinesApi::class)
class NotesViewModel(private val c: AppContainer) : ViewModel() {

    val query = MutableStateFlow("")
    val sort = MutableStateFlow(NoteSort.UPDATED)

    /** null = show every label */
    val labelFilter = MutableStateFlow<String?>(null)

    /** 0 = grid, 1 = list */
    val viewMode: StateFlow<Int> = c.prefs.notesView

    private val saveMutex = Mutex()

    private val allNotes: StateFlow<List<Note>> = c.session.decoy
        .flatMapLatest { d -> c.repo.notes(if (d) 1 else 0) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Every label in use (case-insensitive unique, A–Z). */
    val labels: StateFlow<List<String>> = allNotes
        .map { list ->
            list.map { it.label.trim() }.filter { it.isNotEmpty() }
                .distinctBy { it.lowercase() }.sortedBy { it.lowercase() }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val notes: StateFlow<List<Note>> = combine(allNotes, query, labelFilter, sort) { list, q, lf, s ->
        val needle = q.trim()
        val filtered = list.filter { n ->
            (lf == null || n.label.equals(lf, ignoreCase = true)) &&
                (needle.isEmpty() || n.title.contains(needle, true) || n.body.contains(needle, true) ||
                    n.label.contains(needle, true))
        }
        val sorted = when (s) {
            NoteSort.UPDATED -> filtered.sortedByDescending { it.updatedAt }
            NoteSort.CREATED -> filtered.sortedByDescending { it.createdAt }
            NoteSort.TITLE -> filtered.sortedBy { it.title.lowercase() }
        }
        sorted.sortedByDescending { it.pinned }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun cycleView() {
        c.prefs.setNotesView(if (c.prefs.notesView.value == 0) 1 else 0)
    }

    suspend fun get(id: Long): Note? = c.repo.getNote(id)

    /** Which vault (real = 0, decoy = 1) a NEW note belongs to. Read once when the editor opens. */
    fun space(): Int = c.session.space()

    /** Saves in the background (also works while the app is locking). Blank notes are never created. */
    fun save(ref: NoteRef, space: Int, title: String, body: String, color: Int, pinned: Boolean, label: String) {
        if (title.isBlank() && body.isBlank()) return
        c.appScope.launch {
            saveMutex.withLock {
                ref.id = c.repo.saveNote(ref.id, space, title.trim(), body, color, pinned, label.trim())
            }
        }
    }

    fun duplicate(space: Int, title: String, body: String, color: Int, label: String) {
        if (title.isBlank() && body.isBlank()) return
        val newTitle = if (title.isBlank()) "" else "Copy of ${title.trim()}"
        c.appScope.launch {
            saveMutex.withLock { c.repo.saveNote(0L, space, newTitle, body, color, false, label.trim()) }
        }
    }

    fun trash(ref: NoteRef) {
        c.appScope.launch {
            saveMutex.withLock { if (ref.id != 0L) c.repo.trashNote(ref.id) }
        }
    }
}
