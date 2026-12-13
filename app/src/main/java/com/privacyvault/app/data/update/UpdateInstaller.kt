package com.privacyvault.app.data.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * In-app update: downloads the new APK, checks that it is really this app (same package, newer version, SAME signing key),
 * and only then hands it to Android's installer. Android keeps all app data because it is an update, not a new install.
 */
object UpdateInstaller {
    private const val MAX_BYTES = 300L * 1024 * 1024

    suspend fun download(ctx: Context, url: String, onProgress: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        if (!url.startsWith("https://")) throw IOException("Update link is not secure (https required)")
        val dir = File(ctx.cacheDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val target = File(dir, "update.apk")
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 15_000
            conn.readTimeout = 30_000
            conn.instanceFollowRedirects = true
            conn.setRequestProperty("User-Agent", "Lockr-Android")
            val code = conn.responseCode
            if (code != 200) throw IOException("Download failed (HTTP $code)")
            val total = conn.contentLengthLong
            var done = 0L
            conn.inputStream.use { input ->
                target.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        done += n
                        if (done > MAX_BYTES) throw IOException("Update file is too large")
                        if (total > 0) onProgress((done.toFloat() / total).coerceIn(0f, 1f))
                    }
                }
            }
            if (done < 1024) throw IOException("Downloaded file is incomplete")
        } catch (e: Exception) {
            target.delete()
            throw if (e is IOException) e else IOException(e.message ?: "Download failed", e)
        } finally {
            conn.disconnect()
        }
        target
    }

    /** Throws an IOException with a readable message if the APK must NOT be installed. */
    @Suppress("DEPRECATION")
    fun verify(ctx: Context, apk: File) {
        val pm = ctx.packageManager
        val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
        val archive = pm.getPackageArchiveInfo(apk.absolutePath, flags)
            ?: throw IOException("The downloaded file is not a valid app package")
        if (archive.packageName != ctx.packageName) throw IOException("The downloaded file is a different app, so it was not installed")
        val installed = pm.getPackageInfo(ctx.packageName, flags)
        if (versionCodeOf(archive) <= versionCodeOf(installed)) throw IOException("The downloaded file is not newer than the installed version")
        val newKeys = signers(archive)
        if (newKeys.isEmpty() || newKeys != signers(installed)) {
            throw IOException("This update is signed with a different key, so Android would refuse it and your data would be at risk. It was not installed.")
        }
    }

    fun canInstall(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 26 || ctx.packageManager.canRequestPackageInstalls()

    /** Opens the system screen where the user allows this app to install updates (one-time). */
    fun allowInstallIntent(ctx: Context): Intent =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + ctx.packageName))

    fun installIntent(ctx: Context, apk: File): Intent {
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", apk)
        return Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    @Suppress("DEPRECATION")
    private fun versionCodeOf(p: PackageInfo): Long =
        if (Build.VERSION.SDK_INT >= 28) p.longVersionCode else p.versionCode.toLong()

    @Suppress("DEPRECATION")
    private fun signers(p: PackageInfo): Set<String> {
        val sigs: Array<Signature>? =
            if (Build.VERSION.SDK_INT >= 28) p.signingInfo?.apkContentsSigners else p.signatures
        return sigs?.map { sha256(it.toByteArray()) }?.toSet() ?: emptySet()
    }

    private fun sha256(b: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }
}
