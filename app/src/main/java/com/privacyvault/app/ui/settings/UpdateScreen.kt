package com.privacyvault.app.ui.settings

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.privacyvault.app.data.update.UpdateChecker
import com.privacyvault.app.data.update.UpdateInstaller
import com.privacyvault.app.ui.components.VaultTopBar
import com.privacyvault.app.ui.util.appViewModel
import com.privacyvault.app.ui.util.armGuard

/** Manual update check. The only network request this app makes: one GET to the public GitHub releases API. */
@Composable
fun UpdateScreen(onBack: () -> Unit) {
    val vm = appViewModel<UpdateViewModel>()
    val ctx = LocalContext.current
    val state by vm.state.collectAsStateWithLifecycle()
    val install by vm.install.collectAsStateWithLifecycle()

    // Check automatically when this screen opens (nothing runs in the background).
    LaunchedEffect(Unit) { if (vm.state.value == UpdateState.Idle) vm.check() }

    fun installNow(apk: java.io.File) {
        ctx.armGuard()
        try {
            if (!UpdateInstaller.canInstall(ctx)) {
                Toast.makeText(ctx, "Allow \"Install unknown apps\" for Lockr, then come back and tap Install again", Toast.LENGTH_LONG).show()
                ctx.startActivity(UpdateInstaller.allowInstallIntent(ctx))
            } else {
                ctx.startActivity(UpdateInstaller.installIntent(ctx, apk))
            }
        } catch (e: Exception) {
            Toast.makeText(ctx, "Could not open the installer", Toast.LENGTH_SHORT).show()
        }
    }

    fun open(url: String) {
        ctx.armGuard()
        try {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(ctx, "No browser found", Toast.LENGTH_SHORT).show()
        }
    }

    Scaffold(topBar = { VaultTopBar("App updates", onBack) }) { pad ->
        Column(
            Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.SystemUpdate, null, Modifier.size(36.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    Column(Modifier.padding(start = 14.dp)) {
                        Text("Lockr", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text("Installed version: ${vm.currentVersion}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
            }

            when (val s = state) {
                UpdateState.Idle -> Text("Tap the button to see if a newer version has been published.", style = MaterialTheme.typography.bodyMedium)
                UpdateState.Checking -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(24.dp))
                    Text("  Checking GitHub…", style = MaterialTheme.typography.bodyMedium)
                }
                is UpdateState.Failed -> Row(verticalAlignment = Alignment.Top) {
                    Icon(Icons.Filled.ErrorOutline, null, tint = MaterialTheme.colorScheme.error)
                    Text("  ${s.message}", color = MaterialTheme.colorScheme.error)
                }
                is UpdateState.Done -> {
                    val info = s.info
                    if (info.newer) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.FileDownload, null, tint = MaterialTheme.colorScheme.primary)
                            Text("  New version available: ${info.tag}", style = MaterialTheme.typography.titleMedium)
                        }
                        if (info.notes.isNotBlank()) {
                            Text("What's new", style = MaterialTheme.typography.labelLarge)
                            Text(info.notes.take(1200), style = MaterialTheme.typography.bodyMedium)
                        }
                        val apkUrl = info.apkUrl
                        when (val i = install) {
                            is InstallState.Downloading -> {
                                Text("Downloading… ${(i.progress * 100).toInt()}%", style = MaterialTheme.typography.bodyMedium)
                                LinearProgressIndicator(progress = { i.progress }, modifier = Modifier.fillMaxWidth())
                            }
                            is InstallState.Ready -> {
                                Text("Update downloaded and checked: same app, newer version, same signing key.", style = MaterialTheme.typography.bodyMedium)
                                Button(onClick = { installNow(i.apk) }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                                    Icon(Icons.Filled.SystemUpdate, null)
                                    Spacer(Modifier.size(8.dp))
                                    Text("Install update")
                                }
                            }
                            else -> {
                                if (i is InstallState.Error) {
                                    Row(verticalAlignment = Alignment.Top) {
                                        Icon(Icons.Filled.ErrorOutline, null, tint = MaterialTheme.colorScheme.error)
                                        Text("  ${i.message}", color = MaterialTheme.colorScheme.error)
                                    }
                                }
                                Button(
                                    onClick = { if (apkUrl != null) vm.downloadUpdate(apkUrl) else open(info.pageUrl) },
                                    modifier = Modifier.fillMaxWidth().height(52.dp)
                                ) {
                                    Icon(Icons.Filled.FileDownload, null)
                                    Spacer(Modifier.size(8.dp))
                                    Text(if (apkUrl != null) "Download & install update" else "Open release page")
                                }
                            }
                        }
                        OutlinedButton(onClick = { open(info.pageUrl) }, modifier = Modifier.fillMaxWidth()) { Text("Open release page") }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.CheckCircle, null, tint = Color(0xFF43A047))
                            Text("  You have the latest version (${info.tag}).", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }

            Button(
                onClick = { vm.check() }, enabled = state != UpdateState.Checking,
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) { Text(if (state is UpdateState.Done) "Check again" else "Check for updates") }

            Text("How updating keeps your data", style = MaterialTheme.typography.titleMedium)
            Text(
                "The update is downloaded inside the app and checked (same app, newer version, same signing key). " +
                    "Then Android asks you to tap Update, and keeps all your photos, files, notes and settings. " +
                    "You never need to uninstall first. The first time, Android may ask you to allow \"Install unknown apps\" for Lockr.\n\n" +
                    "Tip: make a backup before big updates.",
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                "Privacy: opening this screen sends one request to api.github.com for the latest release of ${UpdateChecker.REPO}, and the APK is " +
                    "downloaded from GitHub only when you tap the button. No personal data, vault data or identifiers are sent, and nothing runs in the background.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
