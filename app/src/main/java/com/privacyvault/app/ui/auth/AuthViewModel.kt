package com.privacyvault.app.ui.auth

import androidx.lifecycle.ViewModel
import com.privacyvault.app.di.AppContainer

sealed interface AuthResult {
    object Real : AuthResult
    object Decoy : AuthResult
    data class Wrong(val attempts: Int, val captureIntruder: Boolean) : AuthResult
}

class AuthViewModel(private val c: AppContainer) : ViewModel() {

    fun setup(pin: String, question: String, answer: String) {
        c.prefs.setPin(pin)
        c.prefs.setQuestion(question, answer)
        c.prefs.markSetupDone()
        c.session.unlock(false)
    }

    fun attempt(pin: String): AuthResult {
        if (c.prefs.verifyPin(pin)) {
            c.session.unlock(false)
            return AuthResult.Real
        }
        if (c.prefs.hasDecoy() && c.prefs.verifyDecoy(pin)) {
            c.session.unlock(true)
            return AuthResult.Decoy
        }
        c.session.failedAttempts++
        val n = c.session.failedAttempts
        return AuthResult.Wrong(n, n % 3 == 0)
    }

    fun biometricUnlock() = c.session.unlock(false)

    fun question(): String = c.prefs.question()

    /** Resets the PIN if the security answer is right. */
    fun recover(answer: String, newPin: String): Boolean {
        if (newPin.length !in 4..6 || !c.prefs.verifyAnswer(answer)) return false
        if (c.prefs.hasDecoy() && c.prefs.verifyDecoy(newPin)) return false
        c.prefs.setPin(newPin)
        return true
    }
}
