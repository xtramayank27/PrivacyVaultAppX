package com.privacyvault.app.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.privacyvault.app.di.AppContainer
import com.privacyvault.app.domain.Category
import com.privacyvault.app.domain.VaultItem
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

data class DashState(
    val media: Int = 0,
    val docs: Int = 0,
    val contacts: Int = 0,
    val notes: Int = 0,
    val bin: Int = 0,
    val links: Int = 0,
    val bytes: Long = 0L,
    val recent: List<VaultItem> = emptyList()
)

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModel(c: AppContainer) : ViewModel() {
    val state: StateFlow<DashState> = c.session.decoy.flatMapLatest { d ->
        val s = if (d) 1 else 0
        val counts = combine(
            c.repo.fileCount(s, Category.MEDIA),
            c.repo.fileCount(s, Category.DOCS),
            c.repo.contactCount(s),
            c.repo.noteCount(s),
            c.repo.binCount(s)
        ) { m, d2, ct, n, b -> DashState(m, d2, ct, n, b) }
        combine(counts, c.repo.totalSize(s), c.repo.files(s, Category.MEDIA), c.repo.linkCount(s)) { st, bytes, media, links ->
            st.copy(bytes = bytes, recent = media.sortedByDescending { it.addedAt }.take(12), links = links)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashState())
}
