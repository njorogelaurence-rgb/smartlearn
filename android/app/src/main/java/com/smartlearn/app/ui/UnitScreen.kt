package com.smartlearn.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
fun UnitScreen(auth: String, id: Int, title: String, isDone: Boolean, onBack: () -> Unit) {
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
    var marked by remember { mutableStateOf(isDone) }
    var index by remember { mutableIntStateOf(0) }
    var confirm by remember { mutableStateOf(false) }
    var left by remember { mutableIntStateOf(0) }
    val uri = androidx.compose.ui.platform.LocalUriHandler.current
    fun send() = call { courseApi.submit(auth, id, Answers(answers.toMap())); unit = courseApi.unit(auth, id) }
    LaunchedEffect(unit) {
        val u = unit ?: return@LaunchedEffect
        answers.clear(); answers.putAll(u.saved)
        confirm = false
        index = u.questions.indexOfFirst { it.id !in u.saved }.let { if (it < 0) u.questions.size - 1 else it }
        left = u.seconds
        if (u.seconds > 0) {
            tab = 1
            val end = android.os.SystemClock.elapsedRealtime() + u.seconds * 1000L
            while (left > 0) {
                kotlinx.coroutines.delay(500)
                left = ((end - android.os.SystemClock.elapsedRealtime() + 999) / 1000).toInt().coerceAtLeast(0)
            }
            send()
        }
    }
    LaunchedEffect(id) { call { unit = courseApi.unit(auth, id); chapters = courseApi.chapters(auth, id) } }
    reading?.let { PdfViewer(auth, it) { reading = null }; return }
    BackHandler(onBack = onBack)

    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding()) {
        if (left > 0) Text("⏱️ Time left: %d:%02d".format(left / 60, left % 60), Modifier.fillMaxWidth().background(Color(0xFFC2571A)).padding(12.dp), color = Color.White)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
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
                tab == 0 && u.seconds > 0 -> Text("Notes are hidden during the assessment.")
                tab == 0 -> {
                    if (u.link.isNotEmpty()) Button({ runCatching { uri.openUri(u.link) } }, Modifier.fillMaxWidth()) { Text("🎥 Join online class") }
                    chapters.forEach { c ->
                        val locked = c.locked == 1
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                                .background(Brush.linearGradient(if (locked) listOf(Color(0xFF6B7280), Color(0xFF4B5563)) else listOf(Color(0xFF123B70), Color(0xFF007C91))))
                                .clickable(enabled = !locked) { reading = c }.padding(18.dp),
                            Arrangement.spacedBy(14.dp), Alignment.CenterVertically
                        ) {
                            Text(if (locked) "🔒" else "📖", fontSize = 30.sp)
                            Column {
                                Text(c.title, color = Color.White, style = MaterialTheme.typography.titleMedium)
                                Text(if (locked) "Waiting for your trainer to unlock" else "Tap to read", color = Color.White)
                            }
                        }
                    }
                    Button({ call { profileApi.done(auth, id); marked = true } }, Modifier.fillMaxWidth(), enabled = !marked && !busy) {
                        Text(if (marked) "✅ Marked as done" else "Mark notes as done")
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
                    OutlinedButton({ call { courseApi.retry(auth, id); unit = courseApi.unit(auth, id) } }, Modifier.fillMaxWidth(), enabled = !busy) { Text("Retry assessment") }
                }
                u.count == 0 -> Hero("📝", "No assessment yet", Color(0xFF5E4BB6))
                u.seconds == 0 -> {
                    Hero("⏱️", "${u.count} questions, ${u.minutes} minutes", Color(0xFF5E4BB6))
                    Text("Once you start, the timer does not stop, even if you close the app.")
                    Button({ call { courseApi.start(auth, id); unit = courseApi.unit(auth, id) } }, Modifier.fillMaxWidth(), enabled = !busy) { Text("Start assessment") }
                }
                else -> {
                    val n = index.coerceIn(0, u.questions.lastIndex)
                    val q = u.questions[n]
                    Text("Question ${n + 1} of ${u.questions.size}", style = MaterialTheme.typography.labelLarge)
                    LinearProgressIndicator(progress = { (n + 1f) / u.questions.size }, modifier = Modifier.fillMaxWidth().height(8.dp))
                    Hero("❓", q.text, Color(0xFF5E4BB6))
                    q.options.forEach { o ->
                        val chosen = answers[q.id] == o.i
                        val pick = {
                            answers[q.id] = o.i
                            scope.launch { runCatching { courseApi.save(auth, id, Answers(answers.toMap())) } }
                            Unit
                        }
                        Card(onClick = pick, modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(
                            containerColor = if (chosen) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)) {
                            Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(chosen, pick)
                                Text(o.text)
                            }
                        }
                    }
                    val last = n == u.questions.lastIndex
                    Button({ if (last) confirm = true else index = n + 1 }, Modifier.fillMaxWidth().height(52.dp),
                        enabled = !busy && q.id in answers) { Text(if (last) "Submit" else "Next") }
                    if (confirm) AlertDialog(
                        onDismissRequest = { confirm = false },
                        title = { Text("Submit your work?") },
                        text = { Text("Are you sure? Your answers will be marked now.") },
                        confirmButton = { Button({ confirm = false; send() }) { Text("Yes, submit") } },
                        dismissButton = { TextButton({ confirm = false }) { Text("Not yet") } })
                }
            }
        }
        }
    }
}
