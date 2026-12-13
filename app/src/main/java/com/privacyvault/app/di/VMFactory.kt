package com.privacyvault.app.di

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.privacyvault.app.ui.auth.AuthViewModel
import com.privacyvault.app.ui.bin.BinViewModel
import com.privacyvault.app.ui.contacts.ContactsViewModel
import com.privacyvault.app.ui.dashboard.DashboardViewModel
import com.privacyvault.app.ui.media.DocsViewModel
import com.privacyvault.app.ui.media.PhotosViewModel
import com.privacyvault.app.ui.notes.NotesViewModel
import com.privacyvault.app.ui.settings.BackupViewModel
import com.privacyvault.app.ui.settings.IntruderViewModel
import com.privacyvault.app.ui.settings.LinksViewModel
import com.privacyvault.app.ui.settings.UpdateViewModel
import com.privacyvault.app.ui.settings.SettingsViewModel

class VMFactory(private val c: AppContainer) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        val vm: ViewModel = when {
            modelClass.isAssignableFrom(AuthViewModel::class.java) -> AuthViewModel(c)
            modelClass.isAssignableFrom(DashboardViewModel::class.java) -> DashboardViewModel(c)
            modelClass.isAssignableFrom(PhotosViewModel::class.java) -> PhotosViewModel(c)
            modelClass.isAssignableFrom(DocsViewModel::class.java) -> DocsViewModel(c)
            modelClass.isAssignableFrom(ContactsViewModel::class.java) -> ContactsViewModel(c)
            modelClass.isAssignableFrom(NotesViewModel::class.java) -> NotesViewModel(c)
            modelClass.isAssignableFrom(BinViewModel::class.java) -> BinViewModel(c)
            modelClass.isAssignableFrom(SettingsViewModel::class.java) -> SettingsViewModel(c)
            modelClass.isAssignableFrom(IntruderViewModel::class.java) -> IntruderViewModel(c)
            modelClass.isAssignableFrom(LinksViewModel::class.java) -> LinksViewModel(c)
            modelClass.isAssignableFrom(BackupViewModel::class.java) -> BackupViewModel(c)
            modelClass.isAssignableFrom(UpdateViewModel::class.java) -> UpdateViewModel(c)
            else -> throw IllegalArgumentException("Unknown ViewModel: ${modelClass.name}")
        }
        return vm as T
    }
}
