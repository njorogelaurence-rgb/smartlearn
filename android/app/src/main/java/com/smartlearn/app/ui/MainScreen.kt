package com.smartlearn.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import com.smartlearn.app.*
import kotlinx.coroutines.launch

private val tabs = listOf("Home" to "⌂", "Courses" to "▤", "Learning" to "▶", "Alerts" to "●", "Profile" to "☺")

@Composable
fun MainScreen(auth: AuthViewModel) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var open by remember { mutableStateOf<Course?>(null) }
    var courses by remember { mutableStateOf<List<Course>>(emptyList()) }
    var query by rememberSaveable { mutableStateOf("") }
    var level by rememberSaveable { mutableStateOf("All") }
    var lessons by remember { mutableStateOf<List<Lesson>>(emptyList()) }
    var openUnit by rememberSaveable { mutableIntStateOf(0) }
    var alerts by remember { mutableStateOf<List<Alert>>(emptyList()) }
    LaunchedEffect(Unit) {
        while (true) {
            runCatching { alerts = courseApi.alerts(auth.bearer) }
            kotlinx.coroutines.delay(30_000)
        }
    }
    var me by remember { mutableStateOf<Me?>(null) }
    var progress by remember { mutableStateOf<List<Progress>>(emptyList()) }
    var editing by remember { mutableStateOf(false) }
    var view by rememberSaveable { mutableStateOf("") }
    var message by remember { mutableStateOf("Loading...") }
    val scope = rememberCoroutineScope()

    fun call(block: suspend () -> Unit) {
        scope.launch {
            try { block(); message = "" }
            catch (e: Exception) { message = "Could not load. Check your internet and tap a tab to retry." }
        }
    }
    fun refresh() = call { courses = courseApi.all(auth.bearer); lessons = courseApi.lessons(auth.bearer); me = profileApi.me(auth.bearer); progress = profileApi.progress(auth.bearer) }
    LaunchedEffect(Unit) { if (auth.name.isEmpty()) auth.loadProfile(); refresh() }
    BackHandler(open != null) { open = null }

    if (openUnit != 0) {
        val name = lessons.firstOrNull { it.id == openUnit }?.title?.substringAfter(": ") ?: "Unit"
        UnitScreen(auth.bearer, openUnit, name, progress.any { it.id == openUnit && it.done == 1 }) { openUnit = 0; refresh() }
        return
    }
    val mine = me
    if (mine != null && mine.role >= 2 && view != "student") {
        TrainerScreen(auth.bearer, view.ifEmpty { if (mine.role == 3) "admin" else "trainer" }, mine.role, { view = it }) { auth.logout() }
        return
    }
    if (mine != null && (editing || (mine.role == 1 && mine.courseId == 0))) {
        ProfileForm(auth.bearer, mine, courses, { editing = false; refresh() }) { if (mine.courseId == 0) auth.logout() else editing = false }
        return
    }
    Scaffold(bottomBar = {
        NavigationBar {
            tabs.forEachIndexed { i, (label, symbol) ->
                NavigationBarItem(tab == i, { tab = i; open = null; refresh()
                    if (i == 3) call { alerts = courseApi.alerts(auth.bearer); courseApi.readAlerts(auth.bearer) }
                    else scope.launch { runCatching { alerts = courseApi.alerts(auth.bearer) } }
                },
                    icon = {
                        val unread = alerts.count { it.fresh == 1 }
                        BadgedBox(badge = { if (i == 3 && tab != 3 && unread > 0) Badge { Text("$unread") } }) { Text(symbol) }
                    }, label = { Text(label) })
            }
        }
    }) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(vertical = 16.dp)
        ) {
            fun heading(text: String) = item { Text(text, style = MaterialTheme.typography.headlineSmall) }
            fun note(text: String) = item { Text(text) }
            fun cards(list: List<Course>) = items(list, key = { it.id }) { c ->
                Banner(c.title, c.duration + if (c.enrolled == 1) "  ✓ Enrolled" else "") {
                    call { open = courseApi.one(auth.bearer, c.id) }
                }
            }
            fun unitCards(list: List<Lesson>) = list.groupBy { "${it.course} • Module ${it.module}" }.forEach { (group, units) ->
                item { Text(group, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary) }
                items(units) { u -> Banner(u.title.substringAfter(": "), "${progress.firstOrNull { it.id == u.id }?.percent ?: 0}% complete  ›") { openUnit = u.id } }
            }
            if (message.isNotEmpty()) note(message)
            val course = open
            if (course != null) {
                item { Banner(course.title, course.duration) {} }
                note(course.description)
                note("Instructor: ${course.instructor}")
                if (course.modules.isNullOrEmpty()) note("Units will be added soon.")
                course.modules.orEmpty().groupBy { it.substringBefore(":") }.forEach { (module, units) ->
                    val no = module.removePrefix("Module ").toIntOrNull() ?: return@forEach
                    val done = no in course.registered.orEmpty()
                    item { Text(module, style = MaterialTheme.typography.titleMedium) }
                    items(units) { Text("• " + it.substringAfter(": ")) }
                    item {
                        Button({
                            call {
                                courseApi.register(auth.bearer, course.id, no)
                                open = courseApi.one(auth.bearer, course.id)
                                courses = courseApi.all(auth.bearer)
                                lessons = courseApi.lessons(auth.bearer)
                            }
                        }, enabled = !done) { Text(if (done) "Registered" else "Register $module") }
                    }
                }
                item { TextButton({ open = null }) { Text("Back") } }
            } else when (tab) {
                0 -> {
                    item { Banner("Welcome, ${auth.name}", "Learn Smart. Grow Further.") {} }
                    val total = if (progress.isEmpty()) 0 else progress.sumOf { it.percent } / progress.size
                    item { Text("My progress: $total%", style = MaterialTheme.typography.titleMedium) }
                    item { LinearProgressIndicator(progress = { total / 100f }, modifier = Modifier.fillMaxWidth().height(12.dp)) }
                    heading("My units")
                    if (lessons.isEmpty()) note("Register a module under Courses to see your units here.") else unitCards(lessons)
                }
                1 -> {
                    item {
                        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(),
                            label = { Text("Search courses") }, singleLine = true)
                    }
                    item {
                        Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                            listOf("All", "Artisan", "Certificate", "Diploma").forEach {
                                FilterChip(level == it, { level = it }, { Text(it) })
                            }
                        }
                    }
                    cards(courses.filter {
                        it.title.contains(query, ignoreCase = true) && (level == "All" || it.duration == level)
                    })
                }
                2 -> {
                    heading("My learning")
                    if (lessons.isEmpty()) note("Open a course and register a module to see its units here.")
                    unitCards(lessons)
                }
                3 -> {
                    heading("Alerts")
                    if (alerts.isEmpty()) note("No alerts yet.")
                    items(alerts) { x ->
                        Card(onClick = { x.unitId?.let { openUnit = it } }, modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = if (x.fresh == 1) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)) {
                            Column(Modifier.padding(16.dp)) {
                                Text(x.message, style = MaterialTheme.typography.titleSmall)
                                Text(x.time + if (x.fresh == 1) "  • New" else "", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                else -> {
                    item { ProfileHeader(auth.name, me?.course?.ifEmpty { "SmartLearn" } ?: "SmartLearn") }
                    me?.let { p ->
                        item { InfoCard("✉️", "Email", p.email) }
                        item { InfoCard("📱", "Phone", p.phone) }
                        item { InfoCard("🆔", "Admission number", p.regNumber) }
                        item { InfoCard("📅", "Module and intake", "Module ${p.module}, ${p.intake}") }
                        item { InfoCard("👤", "Gender", p.gender) }
                        item { InfoCard("🚑", "Emergency contact", p.emergency) }
                        item { Button({ editing = true }, Modifier.fillMaxWidth()) { Text("Edit my details") } }
                        if (p.role >= 2) item { Button({ view = "trainer" }, Modifier.fillMaxWidth()) { Text("Switch to Trainer") } }
                        if (p.role == 3) item { Button({ view = "admin" }, Modifier.fillMaxWidth()) { Text("Switch to Admin") } }
                    }
                    item { DeleteAccountButton(auth.bearer) { auth.logout() } }
                    item { OutlinedButton({ auth.logout() }) { Text("Logout") } }
                }
            }
        }
    }
}

private val styles = listOf(
    Triple("ICT", "💻", 0xFF1976D2), Triple("Food", "🍽️", 0xFFC2571A), Triple("Automotive", "🚗", 0xFF455A64),
    Triple("Hairdressing", "✂️", 0xFF8E3A80), Triple("Health", "🩺", 0xFF00796B), Triple("Caregiving", "🤝", 0xFFB23A52),
    Triple("Plumbing", "🔧", 0xFF2E6F9E), Triple("Science", "🔬", 0xFF5E4BB6)
)

@Composable
private fun Banner(title: String, subtitle: String, onClick: () -> Unit) {
    val style = styles.firstOrNull { title.startsWith(it.first) }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF123B70), Color(style?.third ?: 0xFF007C91))))
            .clickable(onClick = onClick).padding(20.dp),
        Arrangement.spacedBy(16.dp), Alignment.CenterVertically
    ) {
        Text(style?.second ?: "🎓", fontSize = 36.sp)
        Column {
            Text(title, color = Color.White, style = MaterialTheme.typography.titleLarge)
            Text(subtitle, color = Color.White)
        }
    }
}
