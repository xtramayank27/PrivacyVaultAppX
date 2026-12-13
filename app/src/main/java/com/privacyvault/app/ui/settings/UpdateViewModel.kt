package com.privacyvault.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.privacyvault.app.data.update.UpdateChecker
import com.privacyvault.app.data.update.UpdateInfo
import com.privacyvault.app.data.update.UpdateInstaller
import com.privacyvault.app.di.AppContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.io.File

sealed interface UpdateState {
    object Idle : UpdateState
    object Checking : UpdateState
    data class Done(val info: UpdateInfo) : UpdateState
    data class Failed(val message: String) : UpdateState
}

sealed interface InstallState {
    object Idle : InstallState
    data class Downloading(val progress: Float) : InstallState
    data class Ready(val apk: File) : InstallState
    data class Error(val message: String) : InstallState
}

class UpdateViewModel(private val c: AppContainer) : ViewModel() {
    val state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val install = MutableStateFlow<InstallState>(InstallState.Idle)

    /** Downloads the APK inside the app and verifies package name, version and signing key before offering to install. */
    fun downloadUpdate(url: String) {
        if (install.value is InstallState.Downloading) return
        install.value = InstallState.Downloading(0f)
        viewModelScope.launch {
            install.value = try {
                val apk = UpdateInstaller.download(c.context, url) { p -> install.value = InstallState.Downloading(p) }
                UpdateInstaller.verify(c.context, apk)
                InstallState.Ready(apk)
            } catch (e: Exception) {
                InstallState.Error(e.message ?: "Download failed. Check your internet connection.")
            }
        }
    }

    val currentVersion: String = try {
        c.context.packageManager.getPackageInfo(c.context.packageName, 0).versionName ?: "0"
    } catch (e: Exception) {
        "0"
    }

    fun check() {
        if (state.value == UpdateState.Checking) return
        state.value = UpdateState.Checking
        viewModelScope.launch {
            state.value = try {
                UpdateState.Done(UpdateChecker.check(currentVersion))
            } catch (e: Exception) {
                UpdateState.Failed(e.message ?: "Could not reach GitHub. Check your internet connection.")
            }
        }
    }
}
