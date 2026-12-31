package com.smartlearn.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.smartlearn.app.ui.SmartLearnNav
import com.smartlearn.app.ui.theme.SmartLearnTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { SmartLearnTheme { SmartLearnNav(); UpdatePrompt() } }
    }
}
