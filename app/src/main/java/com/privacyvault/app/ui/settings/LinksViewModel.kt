package com.privacyvault.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.privacyvault.app.di.AppContainer
import com.privacyvault.app.domain.LinkItem
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class LinksViewModel(private val c: AppContainer) : ViewModel() {
    val links: StateFlow<List<LinkItem>> = c.session.decoy
        .flatMapLatest { d -> c.repo.links(if (d) 1 else 0) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun save(id: Long, type: Int, title: String, value: String, note: String) {
        if (title.isBlank() && value.isBlank()) return
        c.appScope.launch { c.repo.saveLink(id, c.session.space(), type, title.trim(), value.trim(), note.trim()) }
    }

    fun delete(id: Long) {
        c.appScope.launch { c.repo.deleteLink(id) }
    }
}
