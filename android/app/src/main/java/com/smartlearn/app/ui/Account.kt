package com.smartlearn.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.smartlearn.app.*
import kotlinx.coroutines.launch

fun headerBrush() = Brush.linearGradient(listOf(Color(0xFF123B70), Color(0xFF1976D2), Color(0xFF00BCD4)))

@Composable
fun Combo(label: String, options: List<Pair<String, String>>, selected: String, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton({ open = true }, Modifier.fillMaxWidth().height(52.dp)) {
            Text("$label: ${options.firstOrNull { it.first == selected }?.second ?: ""}  ▼")
        }
        DropdownMenu(open, { open = false }) {
            options.forEach { (key, text) -> DropdownMenuItem({ Text(text) }, { open = false; onPick(key) }) }
        }
    }
}

@Composable
fun ProfileHeader(name: String, subtitle: String) = Column(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(headerBrush()).padding(20.dp),
    horizontalAlignment = Alignment.CenterHorizontally
) {
    Box(Modifier.size(84.dp).clip(CircleShape).background(Color.White), Alignment.Center) {
        Text(name.split(" ").mapNotNull { it.firstOrNull() }.take(2).joinToString("").uppercase(),
            color = Color(0xFF123B70), style = MaterialTheme.typography.headlineMedium)
    }
    Spacer(Modifier.height(8.dp))
    Text(name, color = Color.White, style = MaterialTheme.typography.titleLarge)
    Text(subtitle, color = Color.White)
}

@Composable
fun InfoCard(icon: String, label: String, value: String) = Card(Modifier.fillMaxWidth()) {
    Row(Modifier.padding(14.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        Text(icon, style = MaterialTheme.typography.headlineSmall)
        Column {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text(value.ifEmpty { "-" })
        }
    }
}

@Composable
fun DeleteAccountButton(auth: String, onDeleted: () -> Unit) {
    var ask by remember { mutableStateOf(false) }
    var password by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    TextButton({ ask = true; password = ""; message = "" }) { Text("Delete account", color = MaterialTheme.colorScheme.error) }
    if (ask) AlertDialog(
        onDismissRequest = { ask = false },
        title = { Text("Delete your account?") },
        text = {
            Column {
                Text("This permanently removes your details, progress and marks. Enter your password to confirm.")
                OutlinedTextField(password, { password = it }, visualTransformation = PasswordVisualTransformation(), singleLine = true)
                if (message.isNotEmpty()) Text(message, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            Button({
                scope.launch {
                    try { profileApi.delete(auth, Password(password)); ask = false; onDeleted() }
                    catch (e: Exception) { message = "Not deleted. Check your password. The only administrator cannot be deleted." }
                }
            }) { Text("Delete") }
        },
        dismissButton = { TextButton({ ask = false }) { Text("Cancel") } })
}
