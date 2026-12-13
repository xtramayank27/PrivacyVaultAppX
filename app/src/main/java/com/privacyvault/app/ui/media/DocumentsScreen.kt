package com.privacyvault.app.ui.media

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import com.privacyvault.app.ui.util.appViewModel

fun fileIcon(name: String, mime: String): ImageVector = when {
    mime.contains("pdf") || name.endsWith(".pdf", true) -> Icons.Filled.PictureAsPdf
    mime.startsWith("audio/") -> Icons.Filled.Audiotrack
    mime.startsWith("image/") -> Icons.Filled.Image
    mime.startsWith("video/") -> Icons.Filled.Videocam
    mime.contains("zip") || name.endsWith(".zip", true) || name.endsWith(".rar", true) ||
        name.endsWith(".7z", true) || name.endsWith(".tar", true) || name.endsWith(".gz", true) -> Icons.Filled.FolderZip
    name.endsWith(".apk", true) -> Icons.Filled.Android
    else -> Icons.Filled.Description
}

@Composable
fun DocumentsScreen(onBack: () -> Unit) {
    val vm = appViewModel<DocsViewModel>()
    FileBrowserScreen(vm, "Documents & Files", onBack, onOpen = {})
}
