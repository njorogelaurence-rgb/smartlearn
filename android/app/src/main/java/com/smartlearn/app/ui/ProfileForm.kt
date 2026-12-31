package com.smartlearn.app.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.smartlearn.app.*
import kotlinx.coroutines.launch

@Composable
fun ProfileForm(auth: String, me: Me, courses: List<Course>, onSaved: () -> Unit, onCancel: () -> Unit) {
    var reg by remember { mutableStateOf(me.regNumber) }
    var course by remember { mutableIntStateOf(me.courseId) }
    var module by remember { mutableIntStateOf(me.module) }
    var intake by remember { mutableStateOf(me.intake) }
    var gender by remember { mutableStateOf(me.gender) }
    var emergency by remember { mutableStateOf(me.emergency) }
    var menu by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp), Arrangement.spacedBy(10.dp)) {
            Text("🎓 My student details", style = MaterialTheme.typography.headlineSmall)
            OutlinedTextField(reg, { reg = it }, Modifier.fillMaxWidth(), label = { Text("Admission number") })
            Box {
                OutlinedButton({ menu = true }, Modifier.fillMaxWidth()) {
                    Text(courses.firstOrNull { it.id == course }?.title ?: "Choose your course")
                }
                DropdownMenu(menu, { menu = false }) {
                    courses.forEach { c -> DropdownMenuItem({ Text(c.title) }, { course = c.id; menu = false }) }
                }
            }
            Text("Current module")
            Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                (1..6).forEach { FilterChip(module == it, { module = it }, { Text("$it") }) }
            }
            OutlinedTextField(intake, { intake = it }, Modifier.fillMaxWidth(), label = { Text("Intake, e.g. January 2027") })
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Female", "Male").forEach { FilterChip(gender == it, { gender = it }, { Text(it) }) }
            }
            OutlinedTextField(emergency, { emergency = it }, Modifier.fillMaxWidth(), label = { Text("Emergency contact phone") })
            if (message.isNotEmpty()) Text(message, color = MaterialTheme.colorScheme.error)
            Button({
                scope.launch {
                    try {
                        profileApi.update(auth, MeUpdate(reg, course, module, intake, gender, emergency))
                        onSaved()
                    } catch (e: Exception) { message = "Not saved. Fill in admission number, course, module and intake." }
                }
            }, Modifier.fillMaxWidth()) { Text("Save") }
            TextButton(onCancel) { Text(if (me.courseId == 0) "Logout" else "Cancel") }
        }
    }
}
