package com.smartlearn.app.ui

import android.annotation.SuppressLint
import android.net.Uri
import android.webkit.*
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.smartlearn.app.BuildConfig

/** The same trainer portal as on the computer, signed in automatically. */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun TrainerScreen(token: String, onStudentView: () -> Unit, onLogout: () -> Unit) {
    var pending by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        pending?.onReceiveValue(if (uri == null) null else arrayOf(uri))
        pending = null
    }
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding()) {
            Row {
                TextButton(onStudentView) { Text("Student view") }
                Spacer(Modifier.weight(1f))
                TextButton(onLogout) { Text("Logout") }
            }
            AndroidView(modifier = Modifier.fillMaxSize(), factory = { context ->
                WebView(context).apply {
                    settings.javaScriptEnabled = true
                    webViewClient = object : WebViewClient() {
                        // stay on our own server
                        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) =
                            !request.url.toString().startsWith(BuildConfig.API_URL)
                    }
                    webChromeClient = object : WebChromeClient() {
                        override fun onShowFileChooser(view: WebView, callback: ValueCallback<Array<Uri>>, params: FileChooserParams): Boolean {
                            pending?.onReceiveValue(null)
                            pending = callback
                            picker.launch("*/*")
                            return true
                        }
                    }
                    loadUrl(BuildConfig.API_URL + "trainer#t=" + token)
                }
            })
        }
    }
}
