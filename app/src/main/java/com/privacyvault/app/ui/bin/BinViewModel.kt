package com.privacyvault.app.ui.bin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.privacyvault.app.di.AppContainer
import com.privacyvault.app.domain.BinEntry
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class BinViewModel(private val c: AppContainer) : ViewModel() {

    val entries: StateFlow<List<BinEntry>> = c.session.decoy
        .flatMapLatest { d -> c.repo.bin(if (d) 1 else 0) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun restore(e: BinEntry) {
        c.appScope.launch { c.repo.restore(e) }
    }

    fun restoreAll() {
        c.appScope.launch { c.repo.restoreAll(c.session.space()) }
    }

    fun deleteForever(e: BinEntry) {
        c.appScope.launch { c.repo.deleteForever(e) }
    }

    fun emptyBin() {
        c.appScope.launch { c.repo.emptyBin(c.session.space()) }
    }
}
