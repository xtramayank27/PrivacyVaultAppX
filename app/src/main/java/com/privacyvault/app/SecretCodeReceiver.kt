package com.privacyvault.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Lets the vault be opened from the phone dialer by typing  *#*#7777#*#*  when its icon is hidden. */
class SecretCodeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val launch = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        context.startActivity(launch)
    }
}
