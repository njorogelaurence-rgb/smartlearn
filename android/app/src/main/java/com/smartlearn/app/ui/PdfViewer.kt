package com.smartlearn.app.ui

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn

import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.smartlearn.app.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** View only: no download or share button, screenshots blocked, temporary copy deleted on exit. */
@Composable
fun PdfViewer(auth: String, chapter: Chapter, onBack: () -> Unit) {
    val context = LocalContext.current
    var pdf by remember { mutableStateOf<PdfRenderer?>(null) }
    var message by remember { mutableStateOf("Opening...") }
    var zoom by remember { mutableStateOf(false) }
    val file = remember { File(context.cacheDir, "chapter.tmp") }
    BackHandler(onBack = onBack)
    DisposableEffect(Unit) {
        val window = (context as Activity).window
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            pdf?.let { synchronized(it) { it.close() } }
            pdf = null
            file.delete()
        }
    }
    LaunchedEffect(chapter.id) {
        try {
            pdf = withContext(Dispatchers.IO) {
                android.util.Base64InputStream(courseApi.pdf(auth, chapter.id).byteStream(), android.util.Base64.DEFAULT).use { input -> file.outputStream().use { input.copyTo(it) } }
                PdfRenderer(ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY))
            }
            message = ""
        } catch (e: Exception) { message = "Could not open this chapter. It may be locked." }
    }
    Surface(Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.safeDrawingPadding()) {
            val screen = maxWidth
            Column {
                Row {
                    TextButton(onBack) { Text("← Back") }
                    TextButton({ zoom = !zoom }) { Text(if (zoom) "Zoom out" else "Zoom in") }
                }
                if (message.isNotEmpty()) Text(message, Modifier.padding(16.dp))
                pdf?.let { doc ->
                    Box(Modifier.horizontalScroll(rememberScrollState())) {
                        LazyColumn(Modifier.width(if (zoom) screen * 2 else screen), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(doc.pageCount) { n ->
                                val page = remember(n) {
                                    synchronized(doc) {
                                        doc.openPage(n).use { p ->
                                            Bitmap.createBitmap(1400, 1400 * p.height / p.width, Bitmap.Config.ARGB_8888).also {
                                                it.eraseColor(android.graphics.Color.WHITE)
                                                p.render(it, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                            }
                                        }
                                    }
                                }
                                Image(page.asImageBitmap(), "Page ${n + 1}", Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
                            }
                        }
                    }
                }
            }
        }
    }
}
