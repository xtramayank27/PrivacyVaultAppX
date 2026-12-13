package com.privacyvault.app.security

import android.content.Context
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore

/** Best-effort removal of the unprotected originals after they were imported into the vault. */
object OriginalDeleter {

    /** Returns the URIs that could NOT be deleted directly. */
    fun deleteDirect(ctx: Context, uris: List<Uri>): List<Uri> {
        val failed = mutableListOf<Uri>()
        for (u in uris) {
            var ok = false
            try {
                if (DocumentsContract.isDocumentUri(ctx, u)) {
                    ok = DocumentsContract.deleteDocument(ctx.contentResolver, u)
                }
            } catch (e: Exception) {
                ok = false
            }
            if (!ok) {
                ok = try {
                    ctx.contentResolver.delete(u, null, null) > 0
                } catch (e: Exception) {
                    false
                }
            }
            if (!ok) failed += u
        }
        return failed
    }

    /** Android 11+: asks the system to show its own "allow deleting these files?" dialog. */
    fun deleteRequest(ctx: Context, uris: List<Uri>): IntentSender? {
        if (Build.VERSION.SDK_INT < 30) return null
        val mediaUris = uris.mapNotNull { u ->
            try {
                when {
                    u.authority == MediaStore.AUTHORITY -> u
                    Build.VERSION.SDK_INT >= 31 -> MediaStore.getMediaUri(ctx, u)
                    else -> null
                }
            } catch (e: Exception) {
                null
            }
        }
        if (mediaUris.isEmpty()) return null
        return try {
            MediaStore.createDeleteRequest(ctx.contentResolver, mediaUris).intentSender
        } catch (e: Exception) {
            null
        }
    }
}
