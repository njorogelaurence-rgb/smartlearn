package com.smartlearn.app

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalUriHandler
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val RELEASES = "https://github.com/njorogelaurence-rgb/smartlearn/releases/latest"

/** Asks GitHub for the newest version number and offers it if this app is older. */
@Composable
fun UpdatePrompt() {
    var newer by remember { mutableStateOf(false) }
    val uri = LocalUriHandler.current
    LaunchedEffect(Unit) {
        newer = withContext(Dispatchers.IO) {
            runCatching {
                val c = URL(RELEASES).openConnection() as HttpURLConnection
                c.instanceFollowRedirects = false
                val latest = c.getHeaderField("Location").substringAfterLast("/v").toInt()
                c.disconnect()
                latest > BuildConfig.VERSION_CODE
            }.getOrDefault(false)
        }
    }
    if (newer) AlertDialog(
        onDismissRequest = { newer = false },
        title = { Text("Update available") },
        text = { Text("A new version of SmartLearn is ready. Download it, then tap the file and choose Update.") },
        confirmButton = { Button({ runCatching { uri.openUri("$RELEASES/download/SmartLearn.apk") }; newer = false }) { Text("Update now") } },
        dismissButton = { TextButton({ newer = false }) { Text("Later") } })
}
