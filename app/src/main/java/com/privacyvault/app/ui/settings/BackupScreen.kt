package com.privacyvault.app.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.privacyvault.app.ui.components.VaultTopBar
import com.privacyvault.app.ui.util.appViewModel
import com.privacyvault.app.ui.util.armGuard
import com.privacyvault.app.ui.util.formatDate

/**
 * Encrypted backup & restore. The backup file is protected by a password you choose (AES-256) and can be saved anywhere
 * the system file picker offers, including Google Drive, so it is tied to your Google account without giving this app any
 * access to your account.
 */
@Composable
fun BackupScreen(onBack: () -> Unit) {
    val vm = appViewModel<BackupViewModel>()
    val ctx = LocalContext.current
    val busy by vm.busy.collectAsStateWithLifecycle()
    val progress by vm.progress.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val lastBackup by vm.lastBackup.collectAsStateWithLifecycle()

    var showCreate by remember { mutableStateOf(false) }
    var createPassword by remember { mutableStateOf("") }
    var restoreUri by remember { mutableStateOf<Uri?>(null) }

    val createLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) vm.create(uri, createPassword)
        createPassword = ""
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) restoreUri = uri
    }

    Scaffold(topBar = { VaultTopBar("Backup & restore", onBack) }) { pad ->
        Column(
            Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Shield, null, Modifier.size(36.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    Column(Modifier.padding(start = 14.dp)) {
                        Text("Encrypted backup file", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text(
                            if (lastBackup == 0L) "You have not made a backup yet." else "Last backup: ${formatDate(lastBackup)}",
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            Text("What is saved", style = MaterialTheme.typography.titleMedium)
            Text(
                "All photos, videos and documents, plus notes, private contacts and links, with their names, dates and favorites. " +
                    "The decoy vault, your PIN and app settings are not included.",
                style = MaterialTheme.typography.bodyMedium
            )
            Text("Save it to Google Drive", style = MaterialTheme.typography.titleMedium)
            Text(
                "When the save screen opens, tap the menu (☰) or \"Drive\" and pick your Google account's Drive. " +
                    "The file is locked with your password before it leaves the app, so Google (or anyone else) only ever sees an unreadable file. " +
                    "You can also save it to your SD card, a PC, or any cloud app.",
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                "Important: if you forget the backup password, the backup cannot be opened by anyone, not even me.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error
            )

            if (busy) {
                Text("Working… keep the app open", style = MaterialTheme.typography.labelLarge)
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
            }

            Button(
                onClick = { showCreate = true }, enabled = !busy,
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Icon(Icons.Filled.CloudUpload, null)
                Spacer(Modifier.size(8.dp))
                Text("Create backup")
            }
            OutlinedButton(
                onClick = {
                    ctx.armGuard()
                    restoreLauncher.launch(arrayOf("*/*"))
                },
                enabled = !busy, modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Icon(Icons.Filled.Restore, null)
                Spacer(Modifier.size(8.dp))
                Text("Restore from backup")
            }
        }
    }

    if (showCreate) {
        var pw by remember { mutableStateOf("") }
        var pw2 by remember { mutableStateOf("") }
        val error = when {
            pw.isNotEmpty() && pw.length < 6 -> "Use at least 6 characters"
            pw2.isNotEmpty() && pw != pw2 -> "Passwords don't match"
            else -> null
        }
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("Backup password") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Choose a password for this backup. You will need it to restore.", style = MaterialTheme.typography.bodyMedium)
                    OutlinedTextField(
                        pw, { pw = it }, label = { Text("Password") }, singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        pw2, { pw2 = it }, label = { Text("Confirm password") }, singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth()
                    )
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = pw.length >= 6 && pw == pw2,
                    onClick = {
                        createPassword = pw
                        showCreate = false
                        ctx.armGuard()
                        createLauncher.launch(vm.suggestedName())
                    }
                ) { Text("Choose location") }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Cancel") } }
        )
    }

    restoreUri?.let { uri ->
        var pw by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { restoreUri = null },
            title = { Text("Restore backup") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Enter the password you chose when you made this backup. Existing items are kept; nothing is overwritten.", style = MaterialTheme.typography.bodyMedium)
                    OutlinedTextField(
                        pw, { pw = it }, label = { Text("Password") }, singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(enabled = pw.isNotEmpty(), onClick = { restoreUri = null; vm.restore(uri, pw) }) { Text("Restore") }
            },
            dismissButton = { TextButton(onClick = { restoreUri = null }) { Text("Cancel") } }
        )
    }

    message?.let { m ->
        AlertDialog(
            onDismissRequest = { vm.clearMessage() },
            title = { Text("Backup") },
            text = { Text(m) },
            confirmButton = { TextButton(onClick = { vm.clearMessage() }) { Text("OK") } }
        )
    }
}
