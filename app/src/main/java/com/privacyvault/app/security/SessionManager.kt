package com.privacyvault.app.security

import android.os.Handler
import android.os.Looper
import com.privacyvault.app.data.crypto.CryptoManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Holds the in-memory lock state (never persisted, so a process kill always leaves the vault locked).
 * "decoy" means the secondary PIN was used: every screen then reads/writes the separate decoy space.
 */
class SessionManager(private val crypto: CryptoManager) {

    private val _unlocked = MutableStateFlow(false)
    val unlocked: StateFlow<Boolean> = _unlocked.asStateFlow()

    private val _decoy = MutableStateFlow(false)
    val decoy: StateFlow<Boolean> = _decoy.asStateFlow()

    var failedAttempts = 0
    /** true while the shake-test dialog is open, so testing does not lock the vault */
    @Volatile var shakeSuspended = false
    var onLock: (() -> Unit)? = null

    /** Seconds to wait after the app is minimized before locking (0 = immediately). */
    var delayProvider: () -> Int = { 0 }

    private val handler = Handler(Looper.getMainLooper())
    private var guardArmed = false
    private val disarm = Runnable { guardArmed = false }
    private val delayedLock = Runnable { lock() }

    fun space(): Int = if (_decoy.value) 1 else 0

    fun unlock(decoyMode: Boolean) {
        failedAttempts = 0
        _decoy.value = decoyMode
        _unlocked.value = true
    }

    fun lock() {
        handler.removeCallbacks(delayedLock)
        _unlocked.value = false
        _decoy.value = false
        crypto.wipeTemp()
        onLock?.invoke()
    }

    /**
     * Call right before launching something outside the app (file picker, permission dialog, dialer...).
     * The next ON_PAUSE will then not lock immediately; instead a 2-minute safety timer is started.
     */
    fun armGuard() {
        guardArmed = true
        handler.removeCallbacks(disarm)
        handler.postDelayed(disarm, 2_000)
    }

    fun onActivityPause(changingConfig: Boolean) {
        if (changingConfig) return
        handler.removeCallbacks(delayedLock)
        if (guardArmed) {
            guardArmed = false
            handler.removeCallbacks(disarm)
            handler.postDelayed(delayedLock, 120_000)
        } else {
            val d = delayProvider()
            if (d <= 0) lock() else handler.postDelayed(delayedLock, d * 1000L)
        }
    }

    fun onActivityResume() {
        handler.removeCallbacks(delayedLock)
    }
}
