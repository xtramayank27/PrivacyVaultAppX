package com.privacyvault.app

import android.app.Application
import com.privacyvault.app.di.AppContainer

class VaultApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.crypto.wipeTemp()
    }
}
