package com.smartlearn.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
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
    var message by remember { mutableStateOf("Loading...") }
    val scope = rememberCoroutineScope()

    fun call(block: suspend () -> Unit) {
        scope.launch {
            try { block(); message = "" }
            catch (e: Exception) { message = "Could not load. Check your internet and tap a tab to retry." }
        }
    }
    fun refresh() = call { courses = courseApi.all(auth.bearer) }
    LaunchedEffect(Unit) { if (auth.name.isEmpty()) auth.loadProfile(); refresh() }
    BackHandler(open != null) { open = null }

    Scaffold(bottomBar = {
        NavigationBar {
            tabs.forEachIndexed { i, (label, symbol) ->
                NavigationBarItem(tab == i, { tab = i; open = null; refresh() },
                    icon = { Text(symbol) }, label = { Text(label) })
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
            fun cards(list: List<Course>) = items(list) { c ->
                Card(onClick = { call { open = courseApi.one(auth.bearer, c.id) } }, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(c.title, style = MaterialTheme.typography.titleMedium)
                        Text(c.duration + if (c.enrolled == 1) " • Enrolled" else "")
                    }
                }
            }
            if (message.isNotEmpty()) note(message)
            val course = open
            if (course != null) {
                heading(course.title)
                note(course.description)
                note("Instructor: ${course.instructor}\nDuration: ${course.duration}")
                note("Modules")
                items(course.modules.orEmpty()) { Text("• $it") }
                item {
                    Button({
                        call {
                            courseApi.enrol(auth.bearer, course.id)
                            open = courseApi.one(auth.bearer, course.id)
                            courses = courseApi.all(auth.bearer)
                        }
                    }, enabled = course.enrolled == 0) { Text(if (course.enrolled == 1) "Enrolled" else "Enrol") }
                }
                item { TextButton({ open = null }) { Text("Back") } }
            } else when (tab) {
                0 -> {
                    heading("Welcome, ${auth.name}")
                    note("My courses")
                    val mine = courses.filter { it.enrolled == 1 }
                    if (mine.isEmpty()) note("Open the Courses tab to enrol.") else cards(mine)
                }
                1 -> {
                    item {
                        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(),
                            label = { Text("Search courses") }, singleLine = true)
                    }
                    cards(courses.filter { it.title.contains(query, ignoreCase = true) })
                }
                2 -> note("Learning materials are coming in the next update.")
                3 -> note("Notifications are not available yet.")
                else -> {
                    heading(auth.name)
                    item { OutlinedButton({ auth.logout() }) { Text("Logout") } }
                }
            }
        }
    }
}
