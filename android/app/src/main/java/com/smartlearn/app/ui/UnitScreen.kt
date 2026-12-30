package com.smartlearn.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smartlearn.app.*
import kotlinx.coroutines.launch

@Composable
private fun Hero(icon: String, text: String, end: Color) = Column(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
        .background(Brush.linearGradient(listOf(Color(0xFF123B70), end))).padding(20.dp),
    horizontalAlignment = Alignment.CenterHorizontally
) {
    Text(icon, fontSize = 44.sp)
    Text(text, color = Color.White, style = MaterialTheme.typography.titleLarge)
}

@Composable
fun UnitScreen(auth: String, id: Int, title: String, onBack: () -> Unit) {
    var tab by remember { mutableIntStateOf(0) }
    var unit by remember { mutableStateOf<UnitContent?>(null) }
    var message by remember { mutableStateOf("") }
    var chapters by remember { mutableStateOf<List<Chapter>>(emptyList()) }
    var reading by remember { mutableStateOf<Chapter?>(null) }
    var busy by remember { mutableStateOf(false) }
    val answers = remember { mutableStateMapOf<Int, Int>() }
    val scope = rememberCoroutineScope()
    fun call(block: suspend () -> Unit) {
        scope.launch {
            busy = true; message = ""
            try { block() } catch (e: Exception) { message = "Could not connect. Please try again." }
            busy = false
        }
    }
    LaunchedEffect(id) { call { unit = courseApi.unit(auth, id); chapters = courseApi.chapters(auth, id) } }
    reading?.let { PdfViewer(auth, it) { reading = null }; return }
    BackHandler(onBack = onBack)

    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp),
            Arrangement.spacedBy(12.dp)) {
            TextButton(onBack) { Text("← Back") }
            Hero("📘", title, Color(0xFF1976D2))
            TabRow(tab) {
                listOf("Notes", "Assessment").forEachIndexed { i, t -> Tab(tab == i, { tab = i }, text = { Text(t) }) }
            }
            if (message.isNotEmpty()) Text(message, color = MaterialTheme.colorScheme.error)
            val u = unit
            val result = u?.result
            when {
                u == null -> if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                    else Button({ call { unit = courseApi.unit(auth, id) } }) { Text("Retry") }
                tab == 0 -> {
                    chapters.forEach { c ->
                        Card(onClick = { reading = c }, modifier = Modifier.fillMaxWidth()) {
                            Text("📕  " + c.title + "  ›", Modifier.padding(18.dp))
                        }
                    }
                    if (u.notes.isNotBlank()) SelectionContainer { Text(u.notes) }
                    else if (chapters.isEmpty()) Hero("📚", "Your trainer's notes will appear here", Color(0xFF007C91))
                }
                result != null -> {
                    val percent = result.score * 100 / result.total
                    val (grade, icon, colour) = when {
                        percent >= 80 -> Triple("Mastery", "🏆", Color(0xFF2E7D32))
                        percent >= 65 -> Triple("Proficient", "🌟", Color(0xFF00796B))
                        percent >= 50 -> Triple("Competent", "✅", Color(0xFF1976D2))
                        else -> Triple("Not yet competent", "💪", Color(0xFFC2571A))
                    }
                    Hero(icon, "$grade: $percent%", colour)
                    LinearProgressIndicator(progress = { percent / 100f }, modifier = Modifier.fillMaxWidth().height(10.dp))
                    Text("You scored ${result.score} out of ${result.total}.")
                }
                u.questions.isEmpty() -> Hero("📝", "No assessment yet", Color(0xFF5E4BB6))
                else -> {
                    u.questions.forEachIndexed { n, q ->
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp)) {
                                Text("${n + 1}. ${q.text}", style = MaterialTheme.typography.titleMedium)
                                q.options.forEachIndexed { i, option ->
                                    if (option.isNotEmpty()) Row(verticalAlignment = Alignment.CenterVertically) {
                                        RadioButton(answers[q.id] == i, { answers[q.id] = i })
                                        Text(option)
                                    }
                                }
                            }
                        }
                    }
                    Text("You can submit only once.")
                    Button({
                        call {
                            courseApi.submit(auth, id, Answers(answers.toMap()))
                            unit = courseApi.unit(auth, id)
                        }
                    }, Modifier.fillMaxWidth(), enabled = !busy && u.questions.all { it.id in answers }) { Text("Submit") }
                }
            }
        }
    }
}
